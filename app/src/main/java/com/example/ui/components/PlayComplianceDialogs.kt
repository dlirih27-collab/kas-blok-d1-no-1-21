package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyPolicyDialog(
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Kebijakan Privasi — Kas Blok D1") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "1. Data yang Dikumpulkan",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Aplikasi menyimpan nama dan alamat email akun Google Anda untuk autentikasi warga Blok D1 No. 1–21, nomor rumah yang ditempati, nomor telepon warga (opsional untuk kontak RT/paguyuban), serta catatan iuran dan mutasi kas bersama.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
          text = "2. Penggunaan & Keamanan Data",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Seluruh data disimpan secara terenkripsi menggunakan Google Firebase Authentication dan Cloud Firestore. Hanya Bendahara dan warga Blok D1 yang disetujui Bendahara yang dapat mengakses buku kas. Data tidak digunakan untuk iklan dan tidak dijual kepada pihak ketiga.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
          text = "3. Izin Perangkat",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Aplikasi hanya menggunakan akses internet untuk sinkronisasi kas serta izin notifikasi (opsional) untuk pengingat jatuh tempo iuran bulanan. Pemilihan gambar bukti transfer atau QRIS memakai Pemilih Foto bawaan Android tanpa izin penyimpanan luas.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
          text = "4. Penghapusan Akun & Data",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Anda dapat menghapus profil akun, pengajuan akses, dan kredensial login Anda kapan saja langsung melalui menu Akun → Hapus Akun & Data Pribadi.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        modifier = Modifier.testTag("close_privacy_policy_button"),
      ) {
        Text("Mengerti")
      }
    },
  )
}

@Composable
fun DeleteAccountConfirmDialog(
  userEmail: String?,
  isMutating: Boolean,
  onConfirmDelete: (onDone: (Result<Unit>) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Hapus Akun & Data Pribadi?") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Tindakan ini akan menghapus akun login Google (${userEmail ?: "akun aktif"}), profil sesi pribadi, dan data pengajuan akses Anda secara permanen dari aplikasi.",
          style = MaterialTheme.typography.bodyMedium,
        )
        Text(
          text = "Catatan pembukuan kas bersama RT/Blok D1 tetap tersimpan demi transparansi keuangan lingkungan. Bila Anda pindah rumah atau berhenti menggunakan aplikasi, hubungi Bendahara untuk memperbarui daftar penghuni rumah.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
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
          errorText = null
          onConfirmDelete { res ->
            res.onFailure { err ->
              errorText = err.localizedMessage ?: "Gagal menghapus akun."
            }
          }
        },
        enabled = !isMutating,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.testTag("confirm_delete_account_button"),
      ) {
        Text("Hapus Akun Permanen")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isMutating) { Text("Batal") }
    },
  )
}
