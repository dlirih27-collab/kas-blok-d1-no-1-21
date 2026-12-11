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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.GithubReleaseChecker
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald600

fun resolveUpdateDownloadUrl(appUpdate: AppUpdateInfo): String {
  val normalized = GithubReleaseChecker.normalizeDirectUrl(appUpdate.downloadUrl)
  if (GithubReleaseChecker.isDirectApkUrl(normalized)) {
    return normalized
  }
  val repo = GithubReleaseChecker.resolveEffectiveRepo(appUpdate, BuildConfig.GITHUB_REPO)
  if (repo.isNotBlank()) {
    return GithubReleaseChecker.buildLatestDownloadFallback(repo, appUpdate.latestVersionName)
  }
  return ""
}

fun openAppUpdateDownload(context: Context, url: String) {
  val clean = GithubReleaseChecker.normalizeDirectUrl(url)
  if (!clean.startsWith("https://")) {
    Toast.makeText(
      context,
      "Link unduhan APK belum diatur. Hubungi Bendahara atau bagikan file APK lewat WhatsApp.",
      Toast.LENGTH_LONG,
    ).show()
    return
  }
  runCatching {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
  }.onFailure {
    Toast.makeText(context, "Tidak dapat membuka tautan unduhan.", Toast.LENGTH_SHORT).show()
  }
}

fun shareAppUpdateViaWhatsApp(context: Context, appUpdate: AppUpdateInfo) {
  val versionLabel = appUpdate.latestVersionName.ifBlank { BuildConfig.VERSION_NAME }
  val resolvedUrl = resolveUpdateDownloadUrl(appUpdate)
  val linkLine =
    if (resolvedUrl.startsWith("https://")) {
      "\n\nLink unduh gratis APK terbaru:\n$resolvedUrl"
    } else {
      "\n\nFile APK akan dibagikan langsung di grup WhatsApp."
    }
  val notesLine =
    if (appUpdate.releaseNotes.isNotBlank()) "\nCatatan: ${appUpdate.releaseNotes}" else ""
  val text =
    "Update Aplikasi Kas Blok D1 No. 1-21 (v$versionLabel)$notesLine$linkLine\n\nKetuk link lalu pilih Tetap Download → Buka → Install/Update (gratis & tidak menghapus data kas/akun Google)."
  val sendIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "Update Aplikasi Kas Blok D1 v$versionLabel")
      putExtra(Intent.EXTRA_TEXT, text)
    }
  context.startActivity(Intent.createChooser(sendIntent, "Bagikan Update Aplikasi"))
}

@Composable
fun AppUpdateBannerCard(
  appUpdate: AppUpdateInfo,
  remoteCiBuildNumber: Int = 0,
  visible: Boolean,
  onDismissForSession: () -> Unit,
) {
  val context = LocalContext.current
  val hasUpdate =
    appUpdate.isUpdateAvailable(
      installedVersionCode = BuildConfig.VERSION_CODE,
      installedVersionName = BuildConfig.VERSION_NAME,
      installedCiBuildNumber = BuildConfig.CI_BUILD_NUMBER,
      remoteCiBuildNumber = remoteCiBuildNumber,
    )
  val downloadUrl = remember(appUpdate) { resolveUpdateDownloadUrl(appUpdate) }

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
                  text = "UPDATE GRATIS",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
              val versionBadge =
                if (appUpdate.latestVersionName.isNotBlank()) {
                  "v${BuildConfig.VERSION_NAME} → v${appUpdate.latestVersionName}"
                } else {
                  "Build ${BuildConfig.VERSION_CODE} → ${appUpdate.latestVersionCode}"
                }
              Text(
                text = versionBadge,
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
          onClick = { openAppUpdateDownload(context, downloadUrl) },
          enabled = downloadUrl.startsWith("https://"),
          colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_download_update_button"),
        ) {
          Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            if (GithubReleaseChecker.isDirectApkUrl(downloadUrl)) {
              "Unduh Langsung APK (v${appUpdate.latestVersionName.ifBlank { BuildConfig.VERSION_NAME }})"
            } else if (downloadUrl.startsWith("https://")) {
              "Unduh Pembaruan (v${appUpdate.latestVersionName})"
            } else {
              "Menunggu Link APK dari Bendahara"
            }
          )
        }
      }
    }
  }
}

@Composable
fun AppVersionCard(
  appUpdate: AppUpdateInfo,
  remoteCiBuildNumber: Int = 0,
  isBendahara: Boolean,
  isCheckingUpdate: Boolean = false,
  updateCheckStatus: String? = null,
  onCheckUpdateClick: () -> Unit = {},
  onEditUpdateInfoClick: () -> Unit,
) {
  val context = LocalContext.current
  val hasUpdate =
    appUpdate.isUpdateAvailable(
      installedVersionCode = BuildConfig.VERSION_CODE,
      installedVersionName = BuildConfig.VERSION_NAME,
      installedCiBuildNumber = BuildConfig.CI_BUILD_NUMBER,
      remoteCiBuildNumber = remoteCiBuildNumber,
    )
  val downloadUrl = remember(appUpdate) { resolveUpdateDownloadUrl(appUpdate) }
  val hasLink = downloadUrl.startsWith("https://")
  val activeRepo =
    GithubReleaseChecker.resolveEffectiveRepo(appUpdate, BuildConfig.GITHUB_REPO)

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
            text = "Versi & Update Otomatis",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          val buildSuffix =
            if (BuildConfig.CI_BUILD_NUMBER > 0) " · Rilis #${BuildConfig.CI_BUILD_NUMBER}" else ""
          Text(
            text = "Kas Blok D1 No. 1-21 · v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}$buildSuffix)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (activeRepo.isNotBlank()) {
            Text(
              text = "Sumber gratis: github.com/$activeRepo",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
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
              text =
                if (hasUpdate) {
                  "Tersedia v${appUpdate.latestVersionName.ifBlank { appUpdate.latestVersionCode.toString() }}"
                } else {
                  "Sudah Terbaru"
                },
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

      if (!updateCheckStatus.isNullOrBlank()) {
        Text(
          text = updateCheckStatus,
          style = MaterialTheme.typography.bodySmall,
          color = if (hasUpdate) Amber600 else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onCheckUpdateClick,
          enabled = !isCheckingUpdate,
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 12.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("check_app_update_button"),
        ) {
          if (isCheckingUpdate) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(6.dp))
            Text("Memeriksa...")
          } else {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Cek Update")
          }
        }

        if (hasLink) {
          Button(
            onClick = { openAppUpdateDownload(context, downloadUrl) },
            colors =
              if (hasUpdate) ButtonDefaults.buttonColors(containerColor = Emerald600)
              else ButtonDefaults.buttonColors(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("account_download_update_button"),
          ) {
            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (hasUpdate) "Unduh APK" else "Link APK")
          }
        }
      }

      if (isBendahara) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onEditUpdateInfoClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("edit_app_update_info_button"),
          ) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Atur Update")
          }
          OutlinedButton(
            onClick = { shareAppUpdateViaWhatsApp(context, appUpdate) },
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("share_app_update_button"),
          ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Bagikan Link")
          }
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
  val defaultRepo =
    GithubReleaseChecker.resolveEffectiveRepo(initialInfo, BuildConfig.GITHUB_REPO)
  val initialNonPlayUrl =
    initialInfo.downloadUrl.takeUnless {
      it.startsWith("https://play.google.com/", ignoreCase = true) ||
        GithubReleaseChecker.isGithubReleasePageUrl(it)
    }.orEmpty()

  var versionName by remember { mutableStateOf(defaultName) }
  var versionCodeStr by remember { mutableStateOf(defaultCode.toString()) }
  var githubRepo by remember { mutableStateOf(defaultRepo) }
  var downloadUrl by remember { mutableStateOf(initialNonPlayUrl) }
  var releaseNotes by remember { mutableStateOf(initialInfo.releaseNotes) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Pengaturan Update APK Gratis") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Isi Repo GitHub publik lalu kosongkan kolom Link Langsung APK agar aplikasi & website otomatis mengunduh file .apk terbaru dalam 1 klik (bukan membuka halaman rilis). Atau tempel langsung link file .apk / Google Drive.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = githubRepo,
          onValueChange = {
            githubRepo = it.take(100)
            errorText = null
          },
          label = { Text("Repo GitHub Publik (otomatis cek rilis APK)") },
          placeholder = { Text("contoh: namauser/kas-blok-d1") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("update_github_repo_input"),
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
            label = { Text("Versi Baru") },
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
          label = { Text("Link Langsung File APK (Opsional)") },
          placeholder = { Text("https://.../Kas-Blok-D1.apk atau Google Drive") },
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
          val cleanRepo = GithubReleaseChecker.normalizeRepo(githubRepo)
          if (githubRepo.isNotBlank() && cleanRepo.isEmpty()) {
            errorText = "Format repo GitHub tidak valid. Gunakan: pemilik/nama-repo"
            return@Button
          }
          val rawUrl = downloadUrl.trim()
          if (versionName.trim().isEmpty()) {
            errorText = "Nama versi wajib diisi."
            return@Button
          }
          if (parsedCode < 1L) {
            errorText = "Kode build minimal 1."
            return@Button
          }
          if (rawUrl.isNotEmpty() && !rawUrl.startsWith("https://")) {
            errorText = "Link unduhan wajib diawali https://."
            return@Button
          }
          val extractedRepo =
            cleanRepo.ifBlank { GithubReleaseChecker.normalizeRepo(rawUrl) }
          val normalizedUrl = GithubReleaseChecker.normalizeDirectUrl(rawUrl)
          val effectiveUrl =
            if (GithubReleaseChecker.isGithubReleasePageUrl(normalizedUrl)) "" else normalizedUrl
          onSave(
            AppUpdateInfo(
              latestVersionCode = parsedCode,
              latestVersionName = versionName.trim(),
              downloadUrl = effectiveUrl,
              releaseNotes = releaseNotes.trim(),
              githubRepo = extractedRepo,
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
