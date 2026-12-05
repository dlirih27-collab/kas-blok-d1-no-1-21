package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CashTransaction
import com.example.data.PaymentInfo
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900
import com.example.util.CurrencyFormat
import com.example.util.ImageCompressionUtil
import kotlinx.coroutines.launch

@Composable
fun PaymentInfoCard(
  paymentInfo: PaymentInfo,
  monthlyFee: Long,
  isBendahara: Boolean,
  onShowQrisClick: () -> Unit,
  onEditPaymentInfoClick: () -> Unit,
  onConfirmPaymentClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  if (!paymentInfo.isConfigured && !isBendahara) return

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
        .testTag("payment_info_card"),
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
            color = Emerald100,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(34.dp),
          ) {
            Icon(
              imageVector = Icons.Default.AccountBalance,
              contentDescription = null,
              tint = Emerald900,
              modifier = Modifier.padding(7.dp),
            )
          }
          Column {
            Text(
              text = "Tujuan Transfer & QRIS Iuran",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Tarif wajib ${CurrencyFormat.formatRupiah(monthlyFee)}/bulan",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (isBendahara) {
          IconButton(
            onClick = onEditPaymentInfoClick,
            modifier = Modifier.testTag("edit_payment_info_button"),
          ) {
            Icon(Icons.Default.Edit, contentDescription = "Atur Rekening & QRIS")
          }
        }
      }

      if (!paymentInfo.isConfigured) {
        Text(
          text = "Belum ada rekening/QRIS terdaftar. Ketuk ikon edit untuk menambahkan info pembayaran iuran warga.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        if (paymentInfo.bankName.isNotBlank() || paymentInfo.accountNumber.isNotBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = paymentInfo.bankName.ifBlank { "Rekening Kas" },
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (paymentInfo.accountNumber.isNotBlank()) {
                  Text(
                    text = paymentInfo.accountNumber,
                    style = BankingNumberStyle.copy(fontSize = 15.sp),
                    color = Emerald900,
                  )
                }
                if (paymentInfo.accountHolder.isNotBlank()) {
                  Text(
                    text = "a.n. ${paymentInfo.accountHolder}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (paymentInfo.accountNumber.isNotBlank()) {
                OutlinedButton(
                  onClick = {
                    val clipboard =
                      context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(
                      ClipData.newPlainText("No Rekening Kas Blok D1", paymentInfo.accountNumber)
                    )
                    Toast.makeText(context, "Nomor rekening disalin", Toast.LENGTH_SHORT).show()
                  },
                  contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Salin", style = MaterialTheme.typography.labelMedium)
                }
              }
            }
          }
        }

        if (paymentInfo.ewalletNote.isNotBlank()) {
          Text(
            text = "E-Wallet / Catatan: ${paymentInfo.ewalletNote}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (paymentInfo.hasQris) {
          Button(
            onClick = onShowQrisClick,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("show_qris_button"),
          ) {
            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Tampilkan Kode QRIS Blok D1")
          }
        }

        if (onConfirmPaymentClick != null) {
          OutlinedButton(
            onClick = onConfirmPaymentClick,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_payment_wa_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Konfirmasi Sudah Bayar via WA")
          }
        }
      }
    }
  }
}

@Composable
fun QrisPreviewDialog(
  paymentInfo: PaymentInfo,
  qrisBase64: String?,
  monthlyFee: Long,
  onConfirmPaymentClick: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val bitmap = remember(qrisBase64) { ImageCompressionUtil.decodeBase64(qrisBase64) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("QRIS & Rekening Kas Blok D1") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (bitmap != null) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              bitmap = bitmap.asImageBitmap(),
              contentDescription = "Kode QRIS Kas Blok D1",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
            )
          }
        } else {
          Text(
            text = "Memuat gambar QRIS...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Text(
          text = "Iuran wajib ${CurrencyFormat.formatRupiah(monthlyFee)}/bulan",
          style = MaterialTheme.typography.titleSmall,
          color = Emerald600,
          fontWeight = FontWeight.Bold,
        )

        if (paymentInfo.accountNumber.isNotBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(paymentInfo.bankName.ifBlank { "Rekening" }, style = MaterialTheme.typography.labelMedium)
                Text(paymentInfo.accountNumber, style = BankingNumberStyle.copy(fontSize = 14.sp))
                if (paymentInfo.accountHolder.isNotBlank()) {
                  Text("a.n. ${paymentInfo.accountHolder}", style = MaterialTheme.typography.bodySmall)
                }
              }
              IconButton(
                onClick = {
                  val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                  clipboard.setPrimaryClip(
                    ClipData.newPlainText("No Rekening", paymentInfo.accountNumber)
                  )
                  Toast.makeText(context, "Nomor rekening disalin", Toast.LENGTH_SHORT).show()
                }
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Salin nomor rekening")
              }
            }
          }
        }
        if (onConfirmPaymentClick != null) {
          OutlinedButton(
            onClick = onConfirmPaymentClick,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("qris_confirm_wa_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Konfirmasi Transfer via WA")
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) { Text("Tutup") }
    },
  )
}

@Composable
fun EditPaymentInfoDialog(
  initialInfo: PaymentInfo,
  currentQrisBase64: String?,
  isMutating: Boolean,
  onSave: (PaymentInfo, newQrisBase64: String?, removeQris: Boolean, onDone: (Result<Unit>) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var bankName by remember { mutableStateOf(initialInfo.bankName) }
  var accountNumber by remember { mutableStateOf(initialInfo.accountNumber) }
  var accountHolder by remember { mutableStateOf(initialInfo.accountHolder) }
  var ewalletNote by remember { mutableStateOf(initialInfo.ewalletNote) }
  var newQrisBase64 by remember { mutableStateOf<String?>(null) }
  var removeQris by remember { mutableStateOf(false) }
  var isCompressing by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          isCompressing = true
          errorText = null
          ImageCompressionUtil.compressUriToBase64(context, uri).fold(
            onSuccess = { b64 ->
              newQrisBase64 = b64
              removeQris = false
            },
            onFailure = { err ->
              errorText = err.localizedMessage ?: "Gagal memproses gambar QRIS."
            },
          )
          isCompressing = false
        }
      }
    }

  val previewBase64 =
    when {
      removeQris -> null
      newQrisBase64 != null -> newQrisBase64
      else -> currentQrisBase64
    }
  val previewBitmap = remember(previewBase64) { ImageCompressionUtil.decodeBase64(previewBase64) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Atur Rekening & QRIS Iuran") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = bankName,
          onValueChange = { bankName = it.take(40) },
          label = { Text("Nama Bank (mis. BCA / BRI / Mandiri)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("payment_bank_input"),
        )
        OutlinedTextField(
          value = accountNumber,
          onValueChange = { accountNumber = it.filter { ch -> ch.isDigit() || ch == '-' }.take(30) },
          label = { Text("Nomor Rekening") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("payment_account_input"),
        )
        OutlinedTextField(
          value = accountHolder,
          onValueChange = { accountHolder = it.take(50) },
          label = { Text("Atas Nama Rekening") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = ewalletNote,
          onValueChange = { ewalletNote = it.take(100) },
          label = { Text("E-Wallet / Catatan (mis. DANA/GoPay)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        if (previewBitmap != null) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = "Pratinjau QRIS",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(150.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              picker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            enabled = !isCompressing && !isMutating,
            modifier = Modifier.weight(1f).testTag("pick_qris_button"),
          ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (previewBitmap == null) "Unggah QRIS" else "Ganti QRIS")
          }
          if (previewBitmap != null) {
            IconButton(
              onClick = {
                newQrisBase64 = null
                removeQris = true
              }
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Hapus QRIS", tint = MaterialTheme.colorScheme.error)
            }
          }
        }

        if (isCompressing) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("Mengompresi gambar...", style = MaterialTheme.typography.bodySmall)
          }
        }

        if (errorText != null) {
          Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val info =
            PaymentInfo(
              bankName = bankName,
              accountNumber = accountNumber,
              accountHolder = accountHolder,
              ewalletNote = ewalletNote,
              hasQris = previewBitmap != null,
            )
          onSave(info, newQrisBase64, removeQris) { res ->
            res.fold(
              onSuccess = { onDismiss() },
              onFailure = { errorText = it.localizedMessage ?: "Gagal menyimpan info pembayaran." },
            )
          }
        },
        enabled = !isMutating && !isCompressing,
        modifier = Modifier.testTag("save_payment_info_button"),
      ) { Text("Simpan") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}

@Composable
fun ReceiptPreviewDialog(
  tx: CashTransaction,
  onFetchReceipt: (assetId: String, onDone: (Result<String?>) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  var isLoading by remember(tx.txId) { mutableStateOf(true) }
  var base64 by remember(tx.txId) { mutableStateOf<String?>(null) }
  var errMsg by remember(tx.txId) { mutableStateOf<String?>(null) }

  LaunchedEffect(tx.txId) {
    isLoading = true
    onFetchReceipt(tx.txId) { res ->
      isLoading = false
      res.fold(
        onSuccess = { base64 = it },
        onFailure = { errMsg = it.localizedMessage ?: "Gagal memuat foto nota." },
      )
    }
  }

  val bitmap = remember(base64) { ImageCompressionUtil.decodeBase64(base64) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Default.Receipt, contentDescription = null, tint = Emerald600)
        Text("Bukti Nota / Struk")
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "${tx.category} · ${CurrencyFormat.formatRupiah(tx.amount)}",
          style = MaterialTheme.typography.titleMedium,
        )
        if (tx.note.isNotBlank()) {
          Text(
            text = tx.note,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 160.dp, max = 360.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant),
          contentAlignment = Alignment.Center,
        ) {
          when {
            isLoading -> CircularProgressIndicator()
            errMsg != null -> Text(errMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            bitmap != null ->
              Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Foto bukti nota transaksi",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
              )
            else -> Text("Foto bukti tidak ditemukan.", modifier = Modifier.padding(16.dp))
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) { Text("Tutup") }
    },
  )
}
