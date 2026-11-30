package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AppUpdateInfo
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald600

fun openAppUpdateDownload(context: Context, appUpdate: AppUpdateInfo) {
  val url = appUpdate.downloadUrl.trim()
  if (url.isBlank()) {
    Toast.makeText(
      context,
      "Tautan unduhan belum diisi Bendahara. Unduh APK versi ${appUpdate.latestVersionName} dari grup WhatsApp Blok D1.",
      Toast.LENGTH_LONG,
    ).show()
    return
  }
  if (!url.startsWith("https://")) {
    Toast.makeText(context, "Tautan unduhan tidak valid.", Toast.LENGTH_SHORT).show()
    return
  }
  try {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
  } catch (_: Exception) {
    Toast.makeText(context, "Tidak dapat membuka tautan browser.", Toast.LENGTH_SHORT).show()
  }
}

@Composable
fun AppUpdateBannerCard(
  appUpdate: AppUpdateInfo,
  visible: Boolean,
  onDismissForSession: () -> Unit,
) {
  val context = LocalContext.current
  val hasUpdate = appUpdate.isUpdateAvailable(BuildConfig.VERSION_CODE)

  AnimatedVisibility(visible = visible && hasUpdate) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(18.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .border(1.5.dp, Amber600, RoundedCornerShape(18.dp))
          .testTag("home_app_update_banner"),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            color = Amber600.copy(alpha = 0.16f),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.Default.SystemUpdate,
              contentDescription = null,
              tint = Amber600,
              modifier = Modifier.padding(8.dp).size(24.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Surface(
                color = Amber600,
                shape = RoundedCornerShape(50),
              ) {
                Text(
                  text = "UPDATE BARU",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
              Text(
                text = "v${BuildConfig.VERSION_NAME} → v${appUpdate.latestVersionName}",
                style = MaterialTheme.typography.labelMedium,
                color = Amber600,
                fontWeight = FontWeight.SemiBold,
              )
            }
            Text(
              text = "Tersedia Versi Baru Kas Blok D1",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          IconButton(
            onClick = onDismissForSession,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("dismiss_update_banner_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Tutup pengingat update",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (appUpdate.releaseNotes.isNotBlank()) {
          Text(
            text = appUpdate.releaseNotes,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Button(
          onClick = { openAppUpdateDownload(context, appUpdate) },
          colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_download_update_button"),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            if (appUpdate.downloadUrl.isNotBlank()) "Unduh Update v${appUpdate.latestVersionName}"
            else "Cek Info Unduh v${appUpdate.latestVersionName}",
          )
        }
      }
    }
  }
}

@Composable
fun AppVersionCard(
  appUpdate: AppUpdateInfo,
  isBendahara: Boolean,
  onEditUpdateInfoClick: () -> Unit,
) {
  val context = LocalContext.current
  val hasUpdate = appUpdate.isUpdateAvailable(BuildConfig.VERSION_CODE)

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(20.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        .testTag("app_version_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Versi Aplikasi",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Kas Blok D1 · v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Surface(
          color =
            if (hasUpdate) Amber600.copy(alpha = 0.16f)
            else MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(50),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (hasUpdate) Icons.Default.SystemUpdate else Icons.Default.CheckCircle,
              contentDescription = null,
              tint = if (hasUpdate) Amber600 else Emerald600,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (hasUpdate) "Tersedia v${appUpdate.latestVersionName}" else "Sudah Terbaru",
              style = MaterialTheme.typography.labelSmall,
              color = if (hasUpdate) Amber600 else Emerald600,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      if (hasUpdate && appUpdate.releaseNotes.isNotBlank()) {
        Text(
          text = "Catatan v${appUpdate.latestVersionName}: ${appUpdate.releaseNotes}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            if (hasUpdate) {
              Toast.makeText(
                context,
                "Tersedia versi baru v${appUpdate.latestVersionName}. Ketuk Unduh untuk memperbarui.",
                Toast.LENGTH_SHORT,
              ).show()
            } else {
              Toast.makeText(
                context,
                "Aplikasi Kas Blok D1 sudah versi terbaru (v${BuildConfig.VERSION_NAME}).",
                Toast.LENGTH_SHORT,
              ).show()
            }
          },
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 12.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("check_app_update_button"),
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Cek Update")
        }

        if (hasUpdate) {
          Button(
            onClick = { openAppUpdateDownload(context, appUpdate) },
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("account_download_update_button"),
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Unduh v${appUpdate.latestVersionName}")
          }
        }
      }

      if (isBendahara) {
        OutlinedButton(
          onClick = onEditUpdateInfoClick,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_app_update_info_button"),
        ) {
          Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Atur Link Google Drive & Info Update")
        }
      }
    }
  }
}

@Composable
fun EditAppUpdateDialog(
  initialInfo: AppUpdateInfo,
  isMutating: Boolean,
  onSave: (AppUpdateInfo, onDone: (Result<Unit>) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val defaultCode = maxOf(initialInfo.latestVersionCode, BuildConfig.VERSION_CODE.toLong())
  val defaultName =
    if (initialInfo.latestVersionCode >= BuildConfig.VERSION_CODE.toLong() &&
      initialInfo.latestVersionName.isNotBlank()
    ) {
      initialInfo.latestVersionName
    } else {
      BuildConfig.VERSION_NAME
    }

  var versionName by remember { mutableStateOf(defaultName) }
  var versionCodeStr by remember { mutableStateOf(defaultCode.toString()) }
  var downloadUrl by remember { mutableStateOf(initialInfo.downloadUrl) }
  var releaseNotes by remember { mutableStateOf(initialInfo.releaseNotes) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Link & Info Update APK") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Setiap Bendahara memasang versi baru, aplikasi otomatis memperbarui versi cloud. Tempel link Google Drive APK di sini agar warga bisa mengunduh langsung.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = versionName,
            onValueChange = {
              versionName = it.take(24)
              errorText = null
            },
            label = { Text("Versi (mis. 1.1)") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("update_version_name_input"),
          )
          OutlinedTextField(
            value = versionCodeStr,
            onValueChange = {
              versionCodeStr = it.filter { ch -> ch.isDigit() }.take(5)
              errorText = null
            },
            label = { Text("Kode Build") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("update_version_code_input"),
          )
        }

        OutlinedTextField(
          value = downloadUrl,
          onValueChange = {
            downloadUrl = it.take(300)
            errorText = null
          },
          label = { Text("Link Google Drive (https://...)") },
          placeholder = { Text("https://drive.google.com/...") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          modifier = Modifier.fillMaxWidth().testTag("update_download_url_input"),
        )

        OutlinedTextField(
          value = releaseNotes,
          onValueChange = {
            releaseNotes = it.take(300)
            errorText = null
          },
          label = { Text("Catatan Pembaruan (opsional)") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("update_release_notes_input"),
        )

        if (errorText != null) {
          Text(
            text = errorText!!,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val parsedCode = versionCodeStr.toLongOrNull() ?: 0L
          val cleanUrl = downloadUrl.trim()
          if (versionName.trim().isEmpty()) {
            errorText = "Nama versi wajib diisi."
            return@Button
          }
          if (parsedCode < 1L) {
            errorText = "Kode build minimal 1."
            return@Button
          }
          if (cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://")) {
            errorText = "Link unduhan wajib diawali https:// (contoh link Google Drive)."
            return@Button
          }
          onSave(
            AppUpdateInfo(
              latestVersionCode = parsedCode,
              latestVersionName = versionName.trim(),
              downloadUrl = cleanUrl,
              releaseNotes = releaseNotes.trim(),
            ),
          ) { res ->
            res.fold(
              onSuccess = { onDismiss() },
              onFailure = { errorText = it.localizedMessage ?: "Gagal menyimpan info update." },
            )
          }
        },
        enabled = !isMutating,
        modifier = Modifier.testTag("save_app_update_info_button"),
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}
