package com.example.data.firebase

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

object FirestoreProvider {
  @Volatile
  private var configured = false

  fun getInstance(context: Context): FirebaseFirestore {
    val appContext = context.applicationContext
    val databaseId = appContext.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(databaseId)
    if (!configured) {
      synchronized(this) {
        if (!configured) {
          try {
            db.firestoreSettings = firestoreSettings {
              setLocalCacheSettings(
                persistentCacheSettings {
                  // Unlimited local disk cache ensures reliable offline access & sync queue
                  setSizeBytes(com.google.firebase.firestore.FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                }
              )
            }
          } catch (_: IllegalStateException) {
            // Settings already applied on an earlier call
          }
          configured = true
        }
      }
    }
    return db
  }
}
