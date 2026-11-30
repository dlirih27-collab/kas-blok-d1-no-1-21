package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BlockAnnouncement
import com.example.data.BlokD1Directory
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald900

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnnouncementsSection(
  announcements: List<BlockAnnouncement>,
  isBendahara: Boolean,
  isMutating: Boolean,
  treasurerName: String,
  onSaveAnnouncement: (
    id: String?,
    title: String,
    body: String,
    category: String,
    pinned: Boolean,
    authorName: String,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onDeleteAnnouncement: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingAnnouncement by remember { mutableStateOf<BlockAnnouncement?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }

  if (announcements.isEmpty() && !isBendahara) return

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
        .testTag("announcements_section"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = Amber100,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(34.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Campaign,
              contentDescription = null,
              tint = Amber600,
              modifier = Modifier.padding(7.dp),
            )
          }
          Column {
            Text(
              text = "Papan Pengumuman Blok D1",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${announcements.size} info terbaru untuk warga",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (isBendahara) {
          OutlinedButton(
            onClick = { showCreateDialog = true },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("add_announcement_button"),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Buat", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      if (announcements.isEmpty()) {
        Text(
          text = "Belum ada pengumuman. Buat info jadwal kerja bakti, rapat, atau keamanan blok untuk warga.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        announcements.take(4).forEach { ann ->
          val (chipBg, chipFg) =
            when (ann.category) {
              "Keamanan", "Iuran" -> Amber100 to Amber600
              "Kegiatan" -> Emerald100 to Emerald900
              else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
            }
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(12.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = isBendahara) { editingAnnouncement = ann },
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (ann.pinned) {
                    Icon(
                      imageVector = Icons.Default.PushPin,
                      contentDescription = "Disematkan",
                      tint = Amber600,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                  Surface(color = chipBg, shape = RoundedCornerShape(50)) {
                    Text(
                      text = ann.category,
                      style = MaterialTheme.typography.labelSmall,
                      color = chipFg,
                      fontWeight = FontWeight.SemiBold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                  }
                }
                Text(
                  text = ann.authorName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = ann.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = ann.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }

  if (showCreateDialog || editingAnnouncement != null) {
    val existing = editingAnnouncement
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "Info") }
    var pinned by remember(existing) { mutableStateOf(existing?.pinned ?: true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = {
        showCreateDialog = false
        editingAnnouncement = null
      },
      title = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(if (existing == null) "Buat Pengumuman" else "Edit Pengumuman")
          if (existing != null) {
            IconButton(
              onClick = {
                onDeleteAnnouncement(existing.effectiveId)
                editingAnnouncement = null
              },
              enabled = !isMutating,
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            BlokD1Directory.announcementCategories.forEach { cat ->
              FilterChip(
                selected = category == cat,
                onClick = { category = cat },
                label = { Text(cat) },
              )
            }
          }
          OutlinedTextField(
            value = title,
            onValueChange = {
              title = it.take(80)
              err = null
            },
            label = { Text("Judul Pengumuman") },
            placeholder = { Text("Mis. Kerja Bakti Blok D1") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("announcement_title_input"),
          )
          OutlinedTextField(
            value = body,
            onValueChange = {
              body = it.take(500)
              err = null
            },
            label = { Text("Isi Pengumuman") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth().testTag("announcement_body_input"),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { pinned = !pinned },
          ) {
            Checkbox(checked = pinned, onCheckedChange = { pinned = it })
            Text("Sematkan di paling atas Beranda", style = MaterialTheme.typography.bodyMedium)
          }
          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveAnnouncement(
              existing?.effectiveId,
              title,
              body,
              category,
              pinned,
              treasurerName.ifBlank { "Bendahara D1" },
            ) { res ->
              res.fold(
                onSuccess = {
                  showCreateDialog = false
                  editingAnnouncement = null
                },
                onFailure = { err = it.localizedMessage ?: "Gagal menyimpan pengumuman." },
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier.testTag("save_announcement_button"),
        ) { Text("Publikasikan") }
      },
      dismissButton = {
        TextButton(
          onClick = {
            showCreateDialog = false
            editingAnnouncement = null
          }
        ) { Text("Batal") }
      },
    )
  }
}
