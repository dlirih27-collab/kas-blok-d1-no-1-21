package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.Composable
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
import com.example.data.BlokD1Directory
import com.example.data.HouseRegistration
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900

@Composable
fun AccessRequestScreen(
  userEmail: String?,
  userDisplayName: String?,
  blockedRegistration: HouseRegistration? = null,
  isMutating: Boolean,
  onRegisterHouse: (houseId: String, residentName: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onRefreshAccess: () -> Unit,
  onSignOutGoogle: () -> Unit,
) {
  var selectedHouseId by remember { mutableStateOf("") }
  var residentName by remember(userDisplayName) {
    mutableStateOf(userDisplayName?.takeIf { it.isNotBlank() } ?: "")
  }
  var formError by remember { mutableStateOf<String?>(null) }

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
              text =
                if (blockedRegistration != null) "Akses Akun Dibatasi"
                else "Pilih Rumah Blok D1",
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

      if (blockedRegistration != null) {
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
                .border(1.5.dp, Coral600.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                .testTag("blocked_registration_card"),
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
                  color = Coral600.copy(alpha = 0.14f),
                  shape = CircleShape,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = Coral600,
                    modifier = Modifier.padding(12.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Akses Dinonaktifkan oleh Bendahara",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Hubungi Bendahara Blok D1 apabila akun Anda perlu diaktifkan kembali.",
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
                    text = "Rumah Tercatat: ${blockedRegistration.houseId}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Nama: ${blockedRegistration.residentName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "Email Google: ${blockedRegistration.email}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (blockedRegistration.note.isNotBlank()) {
                    Text(
                      text = "Catatan Bendahara: ${blockedRegistration.note}",
                      style = MaterialTheme.typography.bodySmall,
                      color = Coral600,
                    )
                  }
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
                Text("Periksa Status Akses")
              }

              OutlinedButton(
                onClick = onSignOutGoogle,
                enabled = !isMutating,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Keluar Akun Google")
              }
            }
          }
        }
      } else {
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
              text = "Pilih nomor rumah Anda sekali saja untuk langsung masuk melihat rincian Kas Blok D1. Satu nomor rumah boleh didaftarkan lebih dari 1 email Google keluarga.",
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
            onRegisterHouse(selectedHouseId, cleanName) { res ->
              res.onFailure {
                formError = it.localizedMessage ?: "Gagal menyimpan nomor rumah."
              }
            }
          },
          enabled = !isMutating,
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("submit_house_registration_button"),
        ) {
          if (isMutating) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text("Menyimpan...")
          } else {
            Text("Simpan Rumah & Masuk Kas")
          }
        }
      }
    }
  }
}
