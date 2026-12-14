package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BlokD1Directory
import com.example.data.HouseRegistration
import com.example.data.LedgerConfig
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900
import com.example.ui.theme.JagoGoldDark
import com.example.ui.theme.JagoGoldSoft

@Composable
fun HouseRegistrationsDirectoryDialog(
  registrations: List<HouseRegistration>,
  ledgerConfig: LedgerConfig,
  isMutating: Boolean,
  onSaveRegistration: (
    docId: String?,
    email: String,
    houseId: String,
    residentName: String,
    status: String,
    note: String,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onDeleteRegistration: (HouseRegistration, onDone: (Result<Unit>) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var statusFilter by remember { mutableStateOf("ALL") } // ALL, ACTIVE, BLOCKED
  var editingItem by remember { mutableStateOf<HouseRegistration?>(null) }
  var isCreatingNew by remember { mutableStateOf(false) }
  var deletingItem by remember { mutableStateOf<HouseRegistration?>(null) }
  var dialogError by remember { mutableStateOf<String?>(null) }

  // Combine houseRegistrations docs + any legacy houseOwnerUids/houseOwnerEmails not yet in registrations
  val combinedEntries =
    remember(registrations, ledgerConfig) {
      val existingUids = registrations.map { it.userId.ifBlank { it.docId } }.toSet()
      val legacyExtras =
        ledgerConfig.houseOwnerUids.entries.mapNotNull { (houseId, ownerUid) ->
          if (ownerUid.isBlank() || ownerUid in existingUids) null
          else {
            HouseRegistration(
              docId = ownerUid,
              userId = ownerUid,
              email = ledgerConfig.ownerEmailFor(houseId).ifBlank { "uid:$ownerUid" },
              residentName = ledgerConfig.residents[houseId] ?: houseId,
              houseId = houseId,
              status = "active",
              note = "Terikat dari sistem lama",
            )
          }
        }
      (registrations + legacyExtras).sortedWith(
        compareBy<HouseRegistration> { it.houseId }
          .thenBy { it.status != "active" }
          .thenBy { it.residentName.lowercase() }
          .thenBy { it.email.lowercase() }
      )
    }

  val activeCount = combinedEntries.count { it.isActive }
  val blockedCount = combinedEntries.count { it.isBlocked }
  val registeredHouseCount = combinedEntries.filter { it.isActive }.map { it.houseId }.distinct().size

  val filteredEntries =
    remember(combinedEntries, searchQuery, statusFilter) {
      val q = searchQuery.trim().lowercase()
      combinedEntries.filter { item ->
        val statusMatch =
          when (statusFilter) {
            "ACTIVE" -> item.isActive
            "BLOCKED" -> item.isBlocked
            else -> true
          }
        val queryMatch =
          q.isEmpty() ||
            item.email.lowercase().contains(q) ||
            item.residentName.lowercase().contains(q) ||
            item.houseId.lowercase().contains(q) ||
            item.note.lowercase().contains(q)
        statusMatch && queryMatch
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Daftar Email & Rumah Terdaftar")
          Text(
            text = "${combinedEntries.size} akun · $registeredHouseCount/21 rumah terwakili",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 470.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            dialogError = null
            isCreatingNew = true
            editingItem =
              HouseRegistration(
                docId = "",
                userId = "",
                email = "",
                residentName = "",
                houseId = BlokD1Directory.houseIds.first(),
                status = "active",
                note = "",
              )
          },
          enabled = !isMutating,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("add_registered_email_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Tambah Email Warga Baru")
        }

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          placeholder = { Text("Cari email, nama warga, atau D1-XX...") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("search_registered_emails_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = statusFilter == "ALL",
            onClick = { statusFilter = "ALL" },
            label = { Text("Semua (${combinedEntries.size})") },
          )
          FilterChip(
            selected = statusFilter == "ACTIVE",
            onClick = { statusFilter = "ACTIVE" },
            label = { Text("Aktif ($activeCount)") },
          )
          FilterChip(
            selected = statusFilter == "BLOCKED",
            onClick = { statusFilter = "BLOCKED" },
            label = { Text("Diblokir ($blockedCount)") },
          )
        }

        if (dialogError != null) {
          Text(dialogError!!, color = Coral600, style = MaterialTheme.typography.bodySmall)
        }

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (filteredEntries.isEmpty()) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  if (combinedEntries.isEmpty()) "Belum ada warga yang mendaftarkan email Google."
                  else "Tidak ada data email yang cocok dengan filter.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
              )
            }
          } else {
            filteredEntries.forEach { entry ->
              val isBlocked = entry.isBlocked
              Card(
                colors =
                  CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                  ),
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .border(
                      width = 1.dp,
                      color =
                        if (isBlocked) Coral600.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant,
                      shape = RoundedCornerShape(14.dp),
                    )
                    .testTag("registered_entry_${entry.effectiveId}"),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Surface(
                        color = if (isBlocked) Coral600.copy(alpha = 0.14f) else Emerald100,
                        shape = RoundedCornerShape(8.dp),
                      ) {
                        Text(
                          text = entry.houseId,
                          style = BankingNumberStyle.copy(fontSize = 12.sp),
                          color = if (isBlocked) Coral600 else Emerald900,
                          fontWeight = FontWeight.Bold,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                      }
                      Text(
                        text = entry.residentName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Surface(
                      color = if (isBlocked) Coral600.copy(alpha = 0.14f) else Emerald100,
                      shape = RoundedCornerShape(50),
                    ) {
                      Text(
                        text = if (isBlocked) "Diblokir" else "Aktif",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isBlocked) Coral600 else Emerald900,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.Person,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text = entry.email,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  val recordedHouseOwner = ledgerConfig.residents[entry.houseId].orEmpty()
                  if (recordedHouseOwner.isNotBlank()) {
                    Text(
                      text = "Data rumah ${entry.houseId}: $recordedHouseOwner",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (entry.note.isNotBlank()) {
                    Text(
                      text = "Catatan: ${entry.note}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    OutlinedButton(
                      onClick = {
                        isCreatingNew = false
                        editingItem = entry
                      },
                      enabled = !isMutating,
                      contentPadding = PaddingValues(horizontal = 10.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(Modifier.width(4.dp))
                      Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                      onClick = {
                        dialogError = null
                        val nextStatus = if (isBlocked) "active" else "blocked"
                        onSaveRegistration(
                          entry.effectiveId.takeIf { it.isNotBlank() },
                          entry.email,
                          entry.houseId,
                          entry.residentName,
                          nextStatus,
                          entry.note,
                        ) { res ->
                          res.onFailure { dialogError = it.localizedMessage ?: "Gagal memperbarui status." }
                        }
                      },
                      enabled = !isMutating,
                      contentPadding = PaddingValues(horizontal = 10.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(
                        imageVector = if (isBlocked) Icons.Default.CheckCircle else Icons.Default.Block,
                        contentDescription = null,
                        tint = if (isBlocked) Emerald600 else JagoGoldDark,
                        modifier = Modifier.size(14.dp),
                      )
                      Spacer(Modifier.width(4.dp))
                      Text(
                        text = if (isBlocked) "Aktifkan" else "Blokir",
                        color = if (isBlocked) Emerald600 else JagoGoldDark,
                        style = MaterialTheme.typography.labelMedium,
                      )
                    }
                    OutlinedButton(
                      onClick = { deletingItem = entry },
                      enabled = !isMutating,
                      contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                      Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Hapus ${entry.email}",
                        tint = Coral600,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Tutup") }
    },
  )

  editingItem?.let { target ->
    var email by remember(target) { mutableStateOf(target.email) }
    var houseId by remember(target) {
      mutableStateOf(target.houseId.takeIf { it in BlokD1Directory.houseIds } ?: BlokD1Directory.houseIds.first())
    }
    var residentName by remember(target) { mutableStateOf(target.residentName) }
    var status by remember(target) { mutableStateOf(if (target.isBlocked) "blocked" else "active") }
    var note by remember(target) { mutableStateOf(target.note) }
    var editErr by remember(target) { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { editingItem = null },
      title = {
        Text(if (isCreatingNew) "Tambah Email Warga" else "Edit Email & Rumah Terdaftar")
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = email,
            onValueChange = {
              email = it.take(160)
              editErr = null
            },
            label = { Text("Email Google Warga") },
            placeholder = { Text("contoh@gmail.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth().testTag("edit_reg_email_input"),
          )

          OutlinedTextField(
            value = residentName,
            onValueChange = {
              residentName = it.take(40)
              editErr = null
            },
            label = { Text("Nama Penghuni") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_reg_name_input"),
          )

          Text(
            text = "Nomor Rumah (${ledgerConfig.residents[houseId] ?: houseId}):",
            style = MaterialTheme.typography.labelLarge,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            BlokD1Directory.houseIds.forEach { h ->
              FilterChip(
                selected = houseId == h,
                onClick = { houseId = h },
                label = { Text(h) },
              )
            }
          }

          Text(text = "Status Akses:", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = status == "active",
              onClick = { status = "active" },
              label = { Text("Aktif (Bisa Masuk)") },
            )
            FilterChip(
              selected = status == "blocked",
              onClick = { status = "blocked" },
              label = { Text("Diblokir") },
            )
          }

          OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(200) },
            label = { Text("Catatan Bendahara (opsional)") },
            placeholder = { Text("Misal: Anggota keluarga, pindah rumah, dll.") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("edit_reg_note_input"),
          )

          if (editErr != null) {
            Text(editErr!!, color = Coral600, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          enabled = !isMutating,
          onClick = {
            val cleanEmail = email.trim().lowercase()
            if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
              editErr = "Masukkan email Google yang valid."
              return@Button
            }
            val cleanName = residentName.trim()
            if (cleanName.length < 2) {
              editErr = "Nama penghuni minimal 2 karakter."
              return@Button
            }
            onSaveRegistration(
              if (isCreatingNew) null else target.effectiveId.takeIf { it.isNotBlank() },
              cleanEmail,
              houseId,
              cleanName,
              status,
              note.trim(),
            ) { res ->
              res.fold(
                onSuccess = { editingItem = null },
                onFailure = { editErr = it.localizedMessage ?: "Gagal menyimpan perubahan." },
              )
            }
          },
          modifier = Modifier.testTag("save_reg_edit_button"),
        ) { Text("Simpan") }
      },
      dismissButton = {
        TextButton(onClick = { editingItem = null }) { Text("Batal") }
      },
    )
  }

  deletingItem?.let { target ->
    var delErr by remember(target) { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { deletingItem = null },
      title = { Text("Hapus Pendaftaran Email?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Hapus ${target.email} (${target.houseId} · ${target.residentName}) dari daftar? Akun ini perlu memilih rumah ulang bila login lagi.",
            style = MaterialTheme.typography.bodyMedium,
          )
          if (delErr != null) {
            Text(delErr!!, color = Coral600, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          enabled = !isMutating,
          colors = ButtonDefaults.buttonColors(containerColor = Coral600),
          onClick = {
            onDeleteRegistration(target) { res ->
              res.fold(
                onSuccess = { deletingItem = null },
                onFailure = { delErr = it.localizedMessage ?: "Gagal menghapus data." },
              )
            }
          },
        ) { Text("Hapus") }
      },
      dismissButton = {
        TextButton(onClick = { deletingItem = null }) { Text("Batal") }
      },
    )
  }
}
