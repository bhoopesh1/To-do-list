package com.example.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

class WifiHotspotMonitor(context: Context) {
  private val appContext = context.applicationContext
  private val connectivityManager =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
  private val nsdManager =
    appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
  private val wifiManager =
    appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

  private val _wifiState = MutableStateFlow(WifiHotspotState())
  val wifiState: StateFlow<WifiHotspotState> = _wifiState.asStateFlow()

  private val _discoveredPeers = MutableStateFlow<List<DiscoveredDesktopPeer>>(emptyList())
  val discoveredPeers: StateFlow<List<DiscoveredDesktopPeer>> = _discoveredPeers.asStateFlow()

  private var started = false
  private var registeredServiceName: String? = null
  private var registrationListener: NsdManager.RegistrationListener? = null
  private var discoveryListener: NsdManager.DiscoveryListener? = null
  private var multicastLock: WifiManager.MulticastLock? = null
  @Volatile private var activeWifiNetwork: Network? = null

  private val wifiNetworkCallback = object : ConnectivityManager.NetworkCallback() {
    override fun onAvailable(network: Network) {
      activeWifiNetwork = network
      refreshWifiState(network)
    }

    override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
      activeWifiNetwork = network
      refreshWifiState(network, linkProperties)
    }

    override fun onLost(network: Network) {
      if (activeWifiNetwork == network) {
        activeWifiNetwork = null
      }
      refreshActiveWifiFallback()
    }
  }

  fun start() {
    if (started) return
    started = true
    refreshActiveWifiFallback()
    try {
      val request = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .build()
      connectivityManager.registerNetworkCallback(request, wifiNetworkCallback)
    } catch (e: Exception) {
      Log.w(TAG, "Unable to register Wi-Fi network callback", e)
    }
  }

  fun stop() {
    if (!started) return
    started = false
    try {
      connectivityManager.unregisterNetworkCallback(wifiNetworkCallback)
    } catch (_: Exception) {
    }
    stopMdns()
  }

  fun refreshWifiStateNow() {
    refreshActiveWifiFallback()
  }

  fun currentWifiNetwork(): Network? = activeWifiNetwork

  fun startMdns(port: Int) {
    val manager = nsdManager ?: return
    stopMdns()

    try {
      val lock = wifiManager?.createMulticastLock("cadence_nsd_lock")
      lock?.setReferenceCounted(false)
      lock?.acquire()
      multicastLock = lock
    } catch (e: Exception) {
      Log.w(TAG, "Unable to acquire Wi-Fi multicast lock", e)
    }

    val regListener = object : NsdManager.RegistrationListener {
      override fun onServiceRegistered(info: NsdServiceInfo) {
        registeredServiceName = info.serviceName
      }

      override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
        Log.w(TAG, "NSD registration failed: $errorCode")
      }

      override fun onServiceUnregistered(arg0: NsdServiceInfo) {
        registeredServiceName = null
      }

      override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
        Log.w(TAG, "NSD unregistration failed: $errorCode")
      }
    }
    registrationListener = regListener

    try {
      val serviceInfo = NsdServiceInfo().apply {
        serviceName = LOCAL_SERVICE_NAME
        serviceType = SERVICE_TYPE
        setPort(port)
      }
      manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, regListener)
    } catch (e: Exception) {
      Log.w(TAG, "Error registering NSD service", e)
      registrationListener = null
    }

    val discListener = object : NsdManager.DiscoveryListener {
      override fun onDiscoveryStarted(regType: String) = Unit

      override fun onServiceFound(service: NsdServiceInfo) {
        val localName = registeredServiceName ?: LOCAL_SERVICE_NAME
        if (service.serviceName == localName) return
        if (!service.serviceType.contains("_cadence-sync")) return

        val resolveListener = object : NsdManager.ResolveListener {
          override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
            Log.w(TAG, "NSD resolve failed: $errorCode")
          }

          override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
            val hostAddr = extractHostAddress(serviceInfo) as? Inet4Address ?: return
            val host = hostAddr.hostAddress ?: return
            if (!SyncProtocolCodec.isPrivateLanAddress(hostAddr)) return
            if (host == _wifiState.value.androidIpAddress) return
            val resolvedPort = serviceInfo.port
            if (resolvedPort !in 1024..65535) return
            val peer = DiscoveredDesktopPeer(
              serviceName = serviceInfo.serviceName.ifBlank { "Cadence Desktop" },
              host = host,
              port = resolvedPort,
            )
            _discoveredPeers.value = (_discoveredPeers.value.filterNot {
              it.host == peer.host && it.port == peer.port
            } + peer).take(8)
          }
        }
        try {
          @Suppress("DEPRECATION")
          manager.resolveService(service, resolveListener)
        } catch (e: Exception) {
          Log.w(TAG, "Error resolving NSD service", e)
        }
      }

      override fun onServiceLost(service: NsdServiceInfo) {
        _discoveredPeers.value = _discoveredPeers.value.filterNot {
          it.serviceName == service.serviceName
        }
      }

      override fun onDiscoveryStopped(serviceType: String) = Unit

      override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
        Log.w(TAG, "NSD discovery start failed: $errorCode")
      }

      override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
        Log.w(TAG, "NSD discovery stop failed: $errorCode")
      }
    }
    discoveryListener = discListener

    try {
      manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discListener)
    } catch (e: Exception) {
      Log.w(TAG, "Error starting NSD discovery", e)
      discoveryListener = null
    }
  }

  fun stopMdns() {
    val manager = nsdManager
    registrationListener?.let { listener ->
      try {
        manager?.unregisterService(listener)
      } catch (_: Exception) {
      }
    }
    registrationListener = null
    registeredServiceName = null

    discoveryListener?.let { listener ->
      try {
        manager?.stopServiceDiscovery(listener)
      } catch (_: Exception) {
      }
    }
    discoveryListener = null

    try {
      if (multicastLock?.isHeld == true) {
        multicastLock?.release()
      }
    } catch (_: Exception) {
    }
    multicastLock = null
    _discoveredPeers.value = emptyList()
  }

  @Suppress("DEPRECATION")
  private fun extractHostAddress(serviceInfo: NsdServiceInfo): java.net.InetAddress? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      serviceInfo.hostAddresses.firstOrNull { it is Inet4Address } ?: serviceInfo.hostAddresses.firstOrNull()
    } else {
      serviceInfo.host
    }
  }

  private fun refreshActiveWifiFallback() {
    @Suppress("DEPRECATION")
    val allNetworks = try {
      connectivityManager.allNetworks
    } catch (_: Exception) {
      emptyArray()
    }

    val wifiNetwork = allNetworks.firstOrNull { net ->
      val caps = try {
        connectivityManager.getNetworkCapabilities(net)
      } catch (_: Exception) {
        null
      }
      caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    activeWifiNetwork = wifiNetwork
    if (wifiNetwork != null) {
      refreshWifiState(wifiNetwork)
    } else {
      val fallbackIp = findWifiInterfaceIpv4()
      _wifiState.value = buildWifiState(
        isWifiConnected = fallbackIp != null,
        androidIp = fallbackIp,
        gatewayIp = if (fallbackIp?.startsWith("192.168.137.") == true) "192.168.137.1" else null,
      )
    }
  }

  private fun refreshWifiState(
    network: Network,
    knownProps: LinkProperties? = null,
  ) {
    val props = knownProps ?: try {
      connectivityManager.getLinkProperties(network)
    } catch (_: Exception) {
      null
    }
    val localIpv4 = props?.linkAddresses
      ?.mapNotNull { it.address as? Inet4Address }
      ?.firstOrNull { !it.isLoopbackAddress && SyncProtocolCodec.isPrivateLanAddress(it) }
      ?.hostAddress
      ?: findWifiInterfaceIpv4()

    val gatewayIpv4 = props?.routes
      ?.mapNotNull { route ->
        val gw = route.gateway as? Inet4Address
        if (gw != null && !gw.isAnyLocalAddress && SyncProtocolCodec.isPrivateLanAddress(gw)) {
          gw.hostAddress
        } else null
      }
      ?.firstOrNull()
      ?: if (localIpv4?.startsWith("192.168.137.") == true) "192.168.137.1" else null

    _wifiState.value = buildWifiState(
      isWifiConnected = true,
      androidIp = localIpv4,
      gatewayIp = gatewayIpv4,
    )
  }

  private fun findWifiInterfaceIpv4(): String? {
    return try {
      val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
      interfaces
        .filter { iface ->
          val name = iface.name.lowercase()
          iface.isUp && !iface.isLoopback && (name.startsWith("wlan") || name.startsWith("wifi") || name.startsWith("ap"))
        }
        .flatMap { Collections.list(it.inetAddresses) }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { !it.isLoopbackAddress && SyncProtocolCodec.isPrivateLanAddress(it) }
        ?.hostAddress
    } catch (_: Exception) {
      null
    }
  }

  companion object {
    private const val TAG = "WifiHotspotMonitor"
    const val SERVICE_TYPE = "_cadence-sync._tcp."
    const val LOCAL_SERVICE_NAME = "CadenceAndroid"

    fun buildWifiState(
      isWifiConnected: Boolean,
      androidIp: String?,
      gatewayIp: String?,
    ): WifiHotspotState {
      val isWinHotspot = (gatewayIp?.startsWith("192.168.137.") == true) ||
        (androidIp?.startsWith("192.168.137.") == true)
      return WifiHotspotState(
        isWifiConnected = isWifiConnected,
        androidIpAddress = androidIp,
        gatewayIpAddress = gatewayIp,
        isWindowsHotspot = isWinHotspot,
      )
    }
  }
}
