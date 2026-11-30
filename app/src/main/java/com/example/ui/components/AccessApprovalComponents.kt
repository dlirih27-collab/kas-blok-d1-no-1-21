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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.unit.dp
import com.example.data.AccessRequest
import com.example.data.BlokD1Directory
import com.example.data.LedgerConfig
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald600

@Composable
fun PendingAccessRequestsBannerCard(
  pendingRequests: List<AccessRequest>,
  onOpenApprovalDialog: () -> Unit,
) {
  if (pendingRequests.isEmpty()) return
  val first = pendingRequests.first()
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.5.dp, Amber600.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
        .testTag("pending_access_banner"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = Amber100,
          shape = CircleShape,
          modifier = Modifier.size(40.dp),
        ) {
          Icon(
            imageVector = Icons.Default.PersonAdd,
            contentDescription = null,
            tint = Amber600,
            modifier = Modifier.padding(9.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${pendingRequests.size} Permintaan Akses Warga Baru",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "${first.requesterName} (${first.requesterEmail}) → ${first.requestedHouseId}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Button(
        onClick = onOpenApprovalDialog,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("open_access_approvals_button"),
      ) {
        Text("Tinjau & Setujui Akses")
      }
    }
  }
}

@Composable
fun AccessRequestsManagementDialog(
  pendingRequests: List<AccessRequest>,
  ledgerConfig: LedgerConfig,
  isMutating: Boolean,
  onApprove: (
    request: AccessRequest,
    targetHouseId: String,
    useRequesterName: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onReject: (request: AccessRequest, reason: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  var rejectingRequest by remember { mutableStateOf<AccessRequest?>(null) }
  var dialogError by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Persetujuan Akses Warga (${pendingRequests.size})") },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 440.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (pendingRequests.isEmpty()) {
          Text(
            text = "Tidak ada permintaan akses warga yang menunggu persetujuan saat ini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          pendingRequests.forEach { req ->
            PendingRequestReviewCard(
              request = req,
              ledgerConfig = ledgerConfig,
              isMutating = isMutating,
              onApprove = { targetHouseId, useName ->
                dialogError = null
                onApprove(req, targetHouseId, useName) { res ->
                  res.onFailure { dialogError = it.localizedMessage ?: "Gagal menyetujui pengajuan." }
                }
              },
              onStartReject = {
                dialogError = null
                rejectingRequest = req
              },
            )
          }
        }
        if (dialogError != null) {
          Text(
            text = dialogError!!,
            color = Coral600,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Tutup") }
    },
  )

  rejectingRequest?.let { req ->
    var reason by remember { mutableStateOf("") }
    var rejectErr by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { rejectingRequest = null },
      title = { Text("Tolak Akses ${req.requesterName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Email: ${req.requesterEmail} (${req.requestedHouseId})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it.take(160) },
            label = { Text("Alasan penolakan (opsional)") },
            placeholder = { Text("Misal: Bukan penghuni D1-07") },
            modifier = Modifier.fillMaxWidth(),
          )
          if (rejectErr != null) {
            Text(rejectErr!!, color = Coral600, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onReject(req, reason) { res ->
              res.fold(
                onSuccess = { rejectingRequest = null },
                onFailure = { rejectErr = it.localizedMessage ?: "Gagal menolak pengajuan." },
              )
            }
          },
          enabled = !isMutating,
          colors = ButtonDefaults.buttonColors(containerColor = Coral600),
        ) { Text("Tolak") }
      },
      dismissButton = {
        TextButton(onClick = { rejectingRequest = null }) { Text("Batal") }
      },
    )
  }
}

@Composable
private fun PendingRequestReviewCard(
  request: AccessRequest,
  ledgerConfig: LedgerConfig,
  isMutating: Boolean,
  onApprove: (targetHouseId: String, useRequesterName: Boolean) -> Unit,
  onStartReject: () -> Unit,
) {
  var targetHouseId by remember(request.id, request.requestedHouseId) {
    mutableStateOf(
      request.requestedHouseId.takeIf { it in BlokD1Directory.houseIds } ?: BlokD1Directory.houseIds.first()
    )
  }
  var useRequesterName by remember { mutableStateOf(false) }

  val recordedResident = ledgerConfig.residents[targetHouseId] ?: targetHouseId
  val existingEmail = ledgerConfig.ownerEmailFor(targetHouseId)
  val existingUid = ledgerConfig.ownerUidFor(targetHouseId)

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = request.requesterName,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = request.requesterEmail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "Rumah tujuan ($recordedResident):",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        BlokD1Directory.houseIds.forEach { houseId ->
          FilterChip(
            selected = targetHouseId == houseId,
            onClick = { targetHouseId = houseId },
            label = { Text(houseId) },
          )
        }
      }

      if (existingUid.isNotBlank() && existingUid != request.userId) {
        Surface(
          color = Amber100,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = Amber600, modifier = Modifier.size(16.dp))
            Text(
              text =
                if (existingEmail.isNotBlank()) {
                  "Rumah $targetHouseId saat ini terikat ke $existingEmail. Menyetujui akan menggantinya."
                } else {
                  "Rumah $targetHouseId sudah terikat ke akun lain. Menyetujui akan menggantinya."
                },
              style = MaterialTheme.typography.bodySmall,
              color = Amber600,
            )
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable { useRequesterName = !useRequesterName },
      ) {
        Checkbox(checked = useRequesterName, onCheckedChange = { useRequesterName = it })
        Text(
          text = "Perbarui nama warga menjadi \"${request.requesterName}\"",
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onStartReject,
          enabled = !isMutating,
          contentPadding = PaddingValues(horizontal = 12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = Coral600)
          Spacer(Modifier.width(4.dp))
          Text("Tolak", color = Coral600)
        }
        Button(
          onClick = { onApprove(targetHouseId, useRequesterName) },
          enabled = !isMutating,
          colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
          contentPadding = PaddingValues(horizontal = 12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Setujui")
        }
      }
    }
  }
}
