package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.MotivationItem
import com.example.data.model.UiState
import com.example.ui.components.MotivationImageHelper

@Composable
fun MotivationScreen(
  sectionLabel: String,
  motivationsState: UiState<List<MotivationItem>>,
  onAddNew: () -> Unit,
  onEdit: (MotivationItem) -> Unit,
  onDelete: (MotivationItem) -> Unit,
  onMoveSlot: (MotivationItem, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val items = (motivationsState as? UiState.Success)?.data.orEmpty()
  val canAddMore = items.size < MotivationItem.MAX_ITEMS

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = modifier
      .fillMaxSize()
      .testTag("motivation_screen"),
  ) {
    item(key = "motivation_header") {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "DRIVING FORCES · ${items.size}/${MotivationItem.MAX_ITEMS}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = sectionLabel,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (canAddMore) {
          Button(
            onClick = onAddNew,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("motivation_add_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add")
          }
        }
      }
    }

    when (motivationsState) {
      is UiState.Loading -> {
        item(key = "loading") {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .fillMaxWidth()
              .height(220.dp),
          ) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item(key = "error") {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = motivationsState.message,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      }
      is UiState.Success -> {
        if (items.isEmpty()) {
          item(key = "empty") {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(24.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.AutoAwesome,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(32.dp),
                )
                Text(
                  text = "Pin up to ${MotivationItem.MAX_ITEMS} reminders of why you start",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Add a photo, personal motto, or goal anchor. You can rename this section in Settings.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                  onClick = onAddNew,
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("motivation_empty_add_button"),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Create first card")
                }
              }
            }
          }
        } else {
          itemsIndexed(
            items = items,
            key = { _, item -> item.id },
          ) { index, item ->
            MotivationCard(
              item = item,
              slotIndex = index,
              canMoveUp = index > 0,
              canMoveDown = index < items.lastIndex,
              onMoveUp = { onMoveSlot(item, -1) },
              onMoveDown = { onMoveSlot(item, 1) },
              onEdit = { onEdit(item) },
              onDelete = { onDelete(item) },
            )
          }
        }
      }
    }

    item(key = "bottom_spacer") {
      Spacer(modifier = Modifier.height(80.dp))
    }
  }
}

@Composable
private fun MotivationCard(
  item: MotivationItem,
  slotIndex: Int,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onEdit)
      .testTag("motivation_card_${item.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      MotivationArtwork(
        imageDataUrl = item.imageDataUrl,
        imageUrl = item.imageUrl,
        contentDescription = item.title,
        modifier = Modifier
          .fillMaxWidth()
          .height(172.dp),
      )
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(16.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = "SLOT ${slotIndex + 1}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onMoveUp,
              enabled = canMoveUp,
              modifier = Modifier.testTag("motivation_move_up_${item.id}"),
            ) {
              Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
            }
            IconButton(
              onClick = onMoveDown,
              enabled = canMoveDown,
              modifier = Modifier.testTag("motivation_move_down_${item.id}"),
            ) {
              Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
            }
            IconButton(
              onClick = onEdit,
              modifier = Modifier.testTag("motivation_edit_${item.id}"),
            ) {
              Icon(Icons.Outlined.Edit, contentDescription = "Edit")
            }
            IconButton(
              onClick = onDelete,
              modifier = Modifier.testTag("motivation_delete_${item.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (item.body.isNotBlank()) {
          Text(
            text = item.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun MotivationArtwork(
  imageDataUrl: String?,
  imageUrl: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  val bitmap = remember(imageDataUrl) {
    MotivationImageHelper.decodeDataUrlToBitmap(imageDataUrl)
  }
  when {
    bitmap != null -> {
      Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
    !imageUrl.isNullOrBlank() -> {
      AsyncImage(
        model = imageUrl,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
  }
}

@Composable
fun MotivationDashboardStrip(
  sectionLabel: String,
  items: List<MotivationItem>,
  onOpenAll: () -> Unit,
  onSelectItem: (MotivationItem) -> Unit,
  onAddFirst: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("motivation_dashboard_strip"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = sectionLabel.uppercase(),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      TextButton(
        onClick = if (items.isEmpty()) onAddFirst else onOpenAll,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("motivation_strip_action_button"),
      ) {
        Text(if (items.isEmpty()) "Add" else "Manage (${items.size}/${MotivationItem.MAX_ITEMS})")
      }
    }

    if (items.isEmpty()) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onAddFirst),
      ) {
        Text(
          text = "Keep up to ${MotivationItem.MAX_ITEMS} reminders of why you start right on Home.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
      }
    } else {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        items.forEach { item ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .width(220.dp)
              .clickable { onSelectItem(item) }
              .testTag("motivation_strip_card_${item.id}"),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              if (!item.imageDataUrl.isNullOrBlank() || !item.imageUrl.isNullOrBlank()) {
                MotivationArtwork(
                  imageDataUrl = item.imageDataUrl,
                  imageUrl = item.imageUrl,
                  contentDescription = item.title,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                )
              }
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(12.dp),
              ) {
                Text(
                  text = item.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (item.body.isNotBlank()) {
                  Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
