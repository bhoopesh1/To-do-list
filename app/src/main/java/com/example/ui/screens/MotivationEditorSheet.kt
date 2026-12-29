package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.MotivationItem
import com.example.ui.components.MotivationImageHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotivationEditorSheet(
  editingItem: MotivationItem?,
  defaultSlotOrder: Int,
  sectionLabel: String,
  onDismiss: () -> Unit,
  onSave: (
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ) -> Unit,
  onDelete: ((MotivationItem) -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var title by remember(editingItem?.id) { mutableStateOf(editingItem?.title.orEmpty()) }
  var body by remember(editingItem?.id) { mutableStateOf(editingItem?.body.orEmpty()) }
  var imageDataUrl by remember(editingItem?.id) { mutableStateOf(editingItem?.imageDataUrl) }
  var imageUrlInput by remember(editingItem?.id) { mutableStateOf(editingItem?.imageUrl.orEmpty()) }
  var slotOrder by remember(editingItem?.id, defaultSlotOrder) {
    mutableIntStateOf((editingItem?.slotOrder ?: defaultSlotOrder).coerceIn(0, MotivationItem.MAX_ITEMS - 1))
  }
  var isCompressing by remember { mutableStateOf(false) }
  var imageError by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    isCompressing = true
    imageError = null
    scope.launch {
      MotivationImageHelper.compressUriToDataUrl(context, uri)
        .onSuccess { encoded ->
          imageDataUrl = encoded
          imageUrlInput = ""
        }
        .onFailure { err ->
          imageError = err.localizedMessage ?: "Unable to process image."
        }
      isCompressing = false
    }
  }

  val previewBitmap: Bitmap? = remember(imageDataUrl) {
    MotivationImageHelper.decodeDataUrlToBitmap(imageDataUrl)
  }
  val cleanRemoteUrl = remember(imageUrlInput) {
    MotivationItem.sanitizeImageUrl(imageUrlInput)
  }
  val urlInvalid = imageUrlInput.isNotBlank() && cleanRemoteUrl == null
  val canSave = title.trim().isNotEmpty() && !isCompressing && !urlInvalid

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)
        .padding(bottom = 28.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = if (editingItem == null) "Add $sectionLabel" else "Edit $sectionLabel",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (editingItem != null && onDelete != null) {
          IconButton(
            onClick = {
              onDelete(editingItem)
              onDismiss()
            },
            modifier = Modifier.testTag("motivation_editor_delete_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete item",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it.take(MotivationItem.MAX_TITLE_LENGTH) },
        label = { Text("Title *") },
        placeholder = { Text("What keeps you going?") },
        singleLine = true,
        supportingText = { Text("${title.length}/${MotivationItem.MAX_TITLE_LENGTH}") },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("motivation_title_input"),
      )

      OutlinedTextField(
        value = body,
        onValueChange = { body = it.take(MotivationItem.MAX_BODY_LENGTH) },
        label = { Text("Note or reminder") },
        placeholder = { Text("Write a short message to your future self...") },
        minLines = 3,
        maxLines = 6,
        supportingText = { Text("${body.length}/${MotivationItem.MAX_BODY_LENGTH}") },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("motivation_body_input"),
      )

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Display slot",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          for (slot in 0 until MotivationItem.MAX_ITEMS) {
            FilterChip(
              selected = slotOrder == slot,
              onClick = { slotOrder = slot },
              label = { Text("Slot ${slot + 1}") },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("motivation_slot_chip_$slot"),
            )
          }
        }
      }

      // Image Preview & Picker (zero-permission Android Photo Picker)
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Image (optional)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
            if (imageDataUrl != null || imageUrlInput.isNotBlank()) {
              TextButton(
                onClick = {
                  imageDataUrl = null
                  imageUrlInput = ""
                  imageError = null
                },
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Text("Remove")
              }
            }
          }

          if (isCompressing) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            ) {
              CircularProgressIndicator()
            }
          } else if (previewBitmap != null) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = "Selected motivation photo",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(10.dp)),
            )
          } else if (cleanRemoteUrl != null) {
            AsyncImage(
              model = cleanRemoteUrl,
              contentDescription = "Motivation image URL preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(10.dp)),
            )
          }

          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
            enabled = !isCompressing,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("motivation_pick_photo_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.PhotoLibrary,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (imageDataUrl != null) "Replace photo" else "Choose photo from device")
          }

          OutlinedTextField(
            value = imageUrlInput,
            onValueChange = { raw ->
              imageUrlInput = raw.take(MotivationItem.MAX_IMAGE_URL_LENGTH)
              if (raw.isNotBlank()) imageDataUrl = null
            },
            label = { Text("Or paste image URL (https://)") },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
            singleLine = true,
            isError = urlInvalid,
            supportingText = if (urlInvalid) {
              { Text("Enter a valid http:// or https:// URL") }
            } else null,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("motivation_image_url_input"),
          )

          imageError?.let { msg ->
            Text(
              text = msg,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        ) {
          Text("Cancel")
        }
        Button(
          onClick = {
            if (canSave) {
              onSave(
                title.trim(),
                body.trim(),
                imageDataUrl,
                if (imageDataUrl == null) cleanRemoteUrl else null,
                slotOrder,
              )
            }
          },
          enabled = canSave,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("motivation_save_button"),
        ) {
          Text(if (editingItem == null) "Save" else "Update")
        }
      }
    }
  }
}
