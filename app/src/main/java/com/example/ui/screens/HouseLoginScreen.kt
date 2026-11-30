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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LedgerConfig
import com.example.ui.theme.BankingNumberStyle

@Composable
fun HouseLoginScreen(
  ledgerConfig: LedgerConfig,
  isMutating: Boolean,
  currentUserId: String,
  userEmail: String?,
  onSelectWargaHouse: (houseId: String, residentName: String) -> Unit,
  onSubmitBendaharaPin: (pin: String, onError: (String) -> Unit) -> Unit,
  onResetPinByAuthorizedAccount: (newPin: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onSignOutGoogle: () -> Unit,
) {
  val isAuthorizedTreasurer =
    ledgerConfig.isUserAuthorizedTreasurer(currentUserId, userEmail)
  val ownedHouseId = ledgerConfig.ownedHouseIdFor(currentUserId)

  var selectedTab by remember(isAuthorizedTreasurer) {
    mutableIntStateOf(if (isAuthorizedTreasurer) 1 else 0)
  } // 0 = Pratinjau Warga, 1 = Bendahara
  var searchQuery by remember { mutableStateOf("") }

  var pinInput by remember { mutableStateOf("") }
  var confirmPinInput by remember { mutableStateOf("") }
  var pinError by remember { mutableStateOf<String?>(null) }
  var showForgotPinDialog by remember { mutableStateOf(false) }

  val canResetPinHere = ledgerConfig.pinConfigured && isAuthorizedTreasurer

  val residents = remember(ledgerConfig, searchQuery, isAuthorizedTreasurer, ownedHouseId) {
    val q = searchQuery.trim().lowercase()
    val base =
      if (isAuthorizedTreasurer) {
        ledgerConfig.orderedResidents()
      } else {
        ledgerConfig.orderedResidents().filter { it.first == ownedHouseId }
      }
    base.filter { (houseId, name) ->
      q.isEmpty() || houseId.lowercase().contains(q) || name.lowercase().contains(q)
    }
  }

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
      // Top header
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
              text = "Masuk Kas Blok D1",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                if (userEmail != null) "Terhubung: $userEmail"
                else "Akun Google Terverifikasi",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(
          onClick = onSignOutGoogle,
          modifier = Modifier.testTag("house_login_signout_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = "Keluar akun Google",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (isAuthorizedTreasurer) {
        // Role selector tabs (Bendahara / Pratinjau Warga)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
          TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            Tab(
              selected = selectedTab == 0,
              onClick = {
                selectedTab = 0
                pinError = null
              },
              text = { Text("Pratinjau Warga") },
              icon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
              modifier = Modifier.testTag("tab_login_warga"),
            )
            Tab(
              selected = selectedTab == 1,
              onClick = {
                selectedTab = 1
                pinError = null
              },
              text = { Text("Bendahara (PIN)") },
              icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp)) },
              modifier = Modifier.testTag("tab_login_bendahara"),
            )
          }
        }
      }

      if (selectedTab == 0) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Visibility,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text =
                if (isAuthorizedTreasurer) "Mode Pratinjau Warga: ketuk salah satu rumah untuk melihat tampilan aplikasi sebagai warga."
                else "Rumah Anda sudah terverifikasi dan dikunci khusus ke akun Google ini.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          placeholder = { Text("Cari nomor rumah atau nama warga...") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("house_search_input"),
        )

        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 148.dp),
          contentPadding = PaddingValues(bottom = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(residents, key = { it.first }) { (houseId, name) ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { onSelectWargaHouse(houseId, name) }
                  .testTag("house_card_$houseId"),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = houseId,
                    style = BankingNumberStyle.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                Text(
                  text = name,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "Lihat Saja",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      } else {
        Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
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
                  color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                  shape = CircleShape,
                  modifier = Modifier.size(44.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(10.dp),
                  )
                }
                Column {
                  Text(
                    text =
                      if (ledgerConfig.pinConfigured) "Masuk Mode Bendahara"
                      else "Atur PIN Bendahara Baru",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text =
                      if (ledgerConfig.pinConfigured) {
                        "Masukkan 6 digit PIN untuk mengedit iuran dan mutasi kas."
                      } else {
                        "Bendahara belum diatur. Buat PIN 6 digit untuk mengaktifkan akun Bendahara Blok D1."
                      },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              OutlinedTextField(
                value = pinInput,
                onValueChange = { raw ->
                  val filtered = raw.filter { it.isDigit() }.take(6)
                  pinInput = filtered
                  pinError = null
                },
                label = { Text(if (ledgerConfig.pinConfigured) "PIN Bendahara (6 digit)" else "Buat PIN Baru (6 digit)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("bendahara_pin_input"),
              )

              if (!ledgerConfig.pinConfigured) {
                OutlinedTextField(
                  value = confirmPinInput,
                  onValueChange = { raw ->
                    confirmPinInput = raw.filter { it.isDigit() }.take(6)
                    pinError = null
                  },
                  label = { Text("Ulangi PIN Bendahara") },
                  visualTransformation = PasswordVisualTransformation(),
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("bendahara_pin_confirm_input"),
                )
              }

              if (pinError != null) {
                Surface(
                  color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = pinError!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(10.dp),
                  )
                }
              }

              Button(
                onClick = {
                  if (pinInput.length != 6) {
                    pinError = "PIN harus terdiri dari 6 angka."
                    return@Button
                  }
                  if (!ledgerConfig.pinConfigured && pinInput != confirmPinInput) {
                    pinError = "Konfirmasi PIN tidak sama."
                    return@Button
                  }
                  onSubmitBendaharaPin(pinInput) { msg -> pinError = msg }
                },
                enabled = !isMutating,
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("bendahara_login_submit_button"),
              ) {
                if (isMutating) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                  )
                  Spacer(Modifier.width(8.dp))
                  Text("Memverifikasi...")
                } else {
                  Text(
                    text =
                      if (ledgerConfig.pinConfigured) "Buka Akses Bendahara"
                      else "Simpan PIN & Masuk Bendahara",
                    style = MaterialTheme.typography.titleMedium,
                  )
                }
              }

              if (canResetPinHere) {
                TextButton(
                  onClick = { showForgotPinDialog = true },
                  enabled = !isMutating,
                  modifier = Modifier.align(Alignment.CenterHorizontally).testTag("forgot_pin_button"),
                ) {
                  Text("Lupa PIN? Buat PIN Baru")
                }
              }
            }
          }
        }
      }
    }
  }

  if (showForgotPinDialog) {
    var newPin by remember { mutableStateOf("") }
    var confirmNewPin by remember { mutableStateOf("") }
    var resetErr by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showForgotPinDialog = false },
      title = { Text("Reset PIN Bendahara") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Akun Google Anda ($userEmail) terverifikasi sebagai pengurus Bendahara Blok D1. Masukkan 6 digit PIN baru:",
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedTextField(
            value = newPin,
            onValueChange = {
              newPin = it.filter { ch -> ch.isDigit() }.take(6)
              resetErr = null
            },
            label = { Text("PIN Baru (6 digit)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = confirmNewPin,
            onValueChange = {
              confirmNewPin = it.filter { ch -> ch.isDigit() }.take(6)
              resetErr = null
            },
            label = { Text("Ulangi PIN Baru") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (resetErr != null) {
            Text(resetErr!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (newPin.length != 6) {
              resetErr = "PIN harus 6 digit angka."
              return@Button
            }
            if (newPin != confirmNewPin) {
              resetErr = "Konfirmasi PIN tidak sama."
              return@Button
            }
            onResetPinByAuthorizedAccount(newPin) { res ->
              res.fold(
                onSuccess = { showForgotPinDialog = false },
                onFailure = { resetErr = it.localizedMessage ?: "Gagal mereset PIN." },
              )
            }
          },
          enabled = !isMutating,
        ) { Text("Reset & Masuk") }
      },
      dismissButton = {
        TextButton(onClick = { showForgotPinDialog = false }) { Text("Batal") }
      },
    )
  }
}
