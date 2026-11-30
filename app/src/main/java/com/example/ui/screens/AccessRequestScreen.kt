package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccessRequest
import com.example.data.BlokD1Directory
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900

@Composable
fun AccessRequestScreen(
  userEmail: String?,
  userDisplayName: String?,
  myRequest: AccessRequest?,
  isMutating: Boolean,
  onSubmitRequest: (houseId: String, residentName: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onCancelRequest: (onDone: (Result<Unit>) -> Unit) -> Unit,
  onRefreshAccess: () -> Unit,
  onSignOutGoogle: () -> Unit,
) {
  var isEditing by remember { mutableStateOf(false) }
  var selectedHouseId by remember(myRequest?.requestedHouseId) {
    mutableStateOf(myRequest?.requestedHouseId?.takeIf { it in BlokD1Directory.houseIds } ?: "")
  }
  var residentName by remember(myRequest?.requesterName, userDisplayName) {
    mutableStateOf(
      myRequest?.requesterName?.takeIf { it.isNotBlank() }
        ?: userDisplayName?.takeIf { it.isNotBlank() }
        ?: ""
    )
  }
  var formError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(myRequest?.status) {
    if (myRequest?.isApproved == true) {
      onRefreshAccess()
    }
  }

  val showPendingCard = myRequest != null && myRequest.isPending && !isEditing

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .widthIn(max = 680.dp)
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            color = Color.White,
            shape = CircleShape,
            shadowElevation = 2.dp,
            modifier = Modifier.size(48.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.logo_blok_d1),
              contentDescription = "Logo Blok D1",
              contentScale = ContentScale.Crop,
              modifier = Modifier.padding(2.dp).clip(CircleShape),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Verifikasi Warga Blok D1",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = userEmail ?: "Akun Google terverifikasi",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(
          onClick = onSignOutGoogle,
          modifier = Modifier.testTag("access_request_signout_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = "Keluar akun Google",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (showPendingCard && myRequest != null) {
        Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(1.5.dp, Amber600.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                .testTag("pending_approval_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  color = Amber100,
                  shape = CircleShape,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.HourglassTop,
                    contentDescription = null,
                    tint = Amber600,
                    modifier = Modifier.padding(12.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Menunggu Persetujuan Bendahara",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Permintaan akses rumah Anda sedang ditinjau.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "Rumah Diajukan: ${myRequest.requestedHouseId}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Nama Penghuni: ${myRequest.requesterName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "Email Google: ${myRequest.requesterEmail}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Surface(
                color = Emerald100.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Emerald900,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Demi keamanan privasi warga, laporan kas dan daftar nomor HP baru terbuka otomatis setelah Bendahara menyetujui pengajuan Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Emerald900,
                  )
                }
              }

              Button(
                onClick = onRefreshAccess,
                enabled = !isMutating,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("refresh_access_button"),
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Periksa Status Sekarang")
              }

              OutlinedButton(
                onClick = { isEditing = true },
                enabled = !isMutating,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_pending_request_button"),
              ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ubah Nomor Rumah / Nama")
              }

              TextButton(
                onClick = {
                  onCancelRequest { res ->
                    res.onFailure { formError = it.localizedMessage }
                  }
                },
                enabled = !isMutating,
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("cancel_access_request_button"),
              ) {
                Text("Batalkan Pengajuan", color = Coral600)
              }
            }
          }
        }
      } else {
        AnimatedVisibility(visible = myRequest?.isRejected == true) {
          Surface(
            color = Coral600.copy(alpha = 0.12f),
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(1.dp, Coral600.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Default.Warning, contentDescription = null, tint = Coral600)
              Column {
                Text(
                  text = "Pengajuan Sebelumnya Ditolak / Dicabut",
                  style = MaterialTheme.typography.labelLarge,
                  color = Coral600,
                )
                val note =
                  myRequest?.reviewNote?.takeIf { it.isNotBlank() }
                    ?: "Silakan pastikan nomor rumah sudah benar lalu ajukan kembali."
                Text(
                  text = note,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Default.VerifiedUser,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Pilih nomor rumah Anda di Blok D1 dan tunggu persetujuan Bendahara. Setelah disetujui, rumah akan terkunci ke email Google Anda.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        OutlinedTextField(
          value = residentName,
          onValueChange = {
            residentName = it.take(40)
            formError = null
          },
          label = { Text("Nama Penghuni / Panggilan Anda") },
          placeholder = { Text("Contoh: Pak Budi / Ibu Sari") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("access_request_name_input"),
        )

        Text(
          text = "Pilih Nomor Rumah Anda (D1-01 s/d D1-21)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )

        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 104.dp),
          contentPadding = PaddingValues(bottom = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          items(BlokD1Directory.houseIds, key = { it }) { houseId ->
            val selected = selectedHouseId == houseId
            val houseNum = houseId.removePrefix("D1-").toIntOrNull() ?: 0
            Card(
              colors =
                CardDefaults.cardColors(
                  containerColor =
                    if (selected) Emerald100 else MaterialTheme.colorScheme.surface,
                ),
              shape = RoundedCornerShape(14.dp),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) Emerald600 else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(14.dp),
                  )
                  .clip(RoundedCornerShape(14.dp))
                  .clickable {
                    selectedHouseId = houseId
                    formError = null
                  }
                  .testTag("request_house_$houseId"),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.Home,
                    contentDescription = null,
                    tint = if (selected) Emerald900 else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = houseId,
                    style = BankingNumberStyle.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Emerald900 else MaterialTheme.colorScheme.onSurface,
                  )
                }
                Text(
                  text = "No. $houseNum",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) Emerald900 else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (formError != null) {
          Text(
            text = formError!!,
            style = MaterialTheme.typography.bodySmall,
            color = Coral600,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (isEditing) {
            OutlinedButton(
              onClick = { isEditing = false },
              enabled = !isMutating,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(0.4f).height(52.dp),
            ) {
              Text("Batal")
            }
          }
          Button(
            onClick = {
              val cleanName = residentName.trim()
              if (cleanName.length < 2) {
                formError = "Masukkan nama penghuni minimal 2 karakter."
                return@Button
              }
              if (selectedHouseId !in BlokD1Directory.houseIds) {
                formError = "Ketuk salah satu nomor rumah (D1-01 s/d D1-21)."
                return@Button
              }
              onSubmitRequest(selectedHouseId, cleanName) { res ->
                res.fold(
                  onSuccess = { isEditing = false },
                  onFailure = { formError = it.localizedMessage ?: "Gagal mengirim pengajuan." },
                )
              }
            },
            enabled = !isMutating,
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier
                .weight(if (isEditing) 0.6f else 1f)
                .height(52.dp)
                .testTag("submit_access_request_button"),
          ) {
            if (isMutating) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
              Spacer(Modifier.width(8.dp))
              Text("Mengirim...")
            } else {
              Text("Ajukan Akses ke Bendahara")
            }
          }
        }
      }
    }
  }
}
