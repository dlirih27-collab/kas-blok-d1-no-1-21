package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BlokD1Directory
import com.example.data.CashTransaction
import com.example.data.MonthlyTransactionsDoc
import com.example.data.TransactionType
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral100
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900
import com.example.util.CurrencyFormat
import com.example.util.ImageCompressionUtil
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionsTab(
  monthDoc: MonthlyTransactionsDoc,
  selectedYear: Int,
  selectedMonth: Int,
  isBendahara: Boolean,
  isMutating: Boolean,
  addTxTrigger: Int = 0,
  onAddTransaction: (
    type: TransactionType,
    category: String,
    amount: Long,
    note: String,
    dateMillis: Long,
    receiptBase64: String?,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onUpdateTransaction: (
    tx: CashTransaction,
    newReceiptBase64: String?,
    removeReceipt: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onDeleteTransaction: (String) -> Unit,
  onFetchReceipt: (assetId: String, onDone: (Result<String?>) -> Unit) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var filterType by remember { mutableStateOf<TransactionType?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var showAddSheet by remember { mutableStateOf(false) }
  var editingTx by remember { mutableStateOf<CashTransaction?>(null) }
  var previewReceiptTx by remember { mutableStateOf<CashTransaction?>(null) }

  LaunchedEffect(addTxTrigger) {
    if (addTxTrigger > 0 && isBendahara) {
      showAddSheet = true
    }
  }

  val allTransactions = remember(monthDoc) { monthDoc.parsedTransactions() }
  val filtered =
    remember(allTransactions, filterType, searchQuery) {
      val q = searchQuery.trim().lowercase()
      allTransactions.filter { tx ->
        val matchesType = filterType == null || tx.parsedType == filterType
        val matchesQuery =
          q.isEmpty() ||
            tx.category.lowercase().contains(q) ||
            tx.note.lowercase().contains(q) ||
            tx.houseId.lowercase().contains(q) ||
            tx.residentName.lowercase().contains(q)
        matchesType && matchesQuery
      }
    }

  val filteredIncome = remember(filtered) {
    filtered.filter { it.parsedType != TransactionType.EXPENSE }.sumOf { it.amount }
  }
  val filteredExpense = remember(filtered) {
    filtered.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
  }
  val filteredNet = filteredIncome - filteredExpense
  val groupedByDate =
    remember(filtered) {
      val idLocale = Locale.forLanguageTag("id-ID")
      val dateFmt = SimpleDateFormat("dd MMM yyyy", idLocale)
      val todayCal = Calendar.getInstance()
      val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
      val txCal = Calendar.getInstance()

      filtered.groupBy { tx ->
        if (tx.dateMillis <= 0L) {
          "Baru Tercatat"
        } else {
          txCal.timeInMillis = tx.dateMillis
          val sameYear = txCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR)
          val sameDay = sameYear && txCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
          val isYesterday =
            txCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
              txCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
          when {
            sameDay -> "Hari Ini"
            isYesterday -> "Kemarin"
            else -> dateFmt.format(Date(tx.dateMillis))
          }
        }
      }
    }

  Scaffold(
    floatingActionButton = {
      if (isBendahara) {
        ExtendedFloatingActionButton(
          onClick = { showAddSheet = true },
          icon = { Icon(Icons.Default.Add, contentDescription = null) },
          text = { Text("Catat Kas") },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("add_transaction_fab"),
        )
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("transactions_tab"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Splitwise-style Group Cashflow Summary Banner
      item {
        val monthName = BlokD1Directory.monthNamesFull[(selectedMonth - 1).coerceIn(0, 11)]
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = "Riwayat Kas $monthName $selectedYear",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "${filtered.size} aktivitas tercatat",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Surface(
                color = if (filteredNet >= 0L) Emerald100 else Coral100,
                shape = RoundedCornerShape(50),
              ) {
                val netPrefix = if (filteredNet > 0L) "+" else ""
                Text(
                  text = "$netPrefix${CurrencyFormat.formatCompactRupiah(filteredNet)}",
                  style = BankingNumberStyle.copy(fontSize = 12.sp),
                  color = if (filteredNet >= 0L) Emerald900 else Coral600,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                color = Emerald100.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                  Text(
                    text = "Total Masuk",
                    style = MaterialTheme.typography.labelSmall,
                    color = Emerald900.copy(alpha = 0.8f),
                  )
                  Text(
                    text = "+${CurrencyFormat.formatRupiah(filteredIncome)}",
                    style = BankingNumberStyle.copy(fontSize = 13.sp),
                    color = Emerald600,
                  )
                }
              }
              Surface(
                color = Coral100.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                  Text(
                    text = "Total Keluar",
                    style = MaterialTheme.typography.labelSmall,
                    color = Coral600.copy(alpha = 0.9f),
                  )
                  Text(
                    text = "-${CurrencyFormat.formatRupiah(filteredExpense)}",
                    style = BankingNumberStyle.copy(fontSize = 13.sp),
                    color = Coral600,
                  )
                }
              }
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          placeholder = { Text("Cari kategori, catatan, atau no rumah...") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = filterType == null,
            onClick = { filterType = null },
            label = { Text("Semua (${allTransactions.size})") },
          )
          FilterChip(
            selected = filterType == TransactionType.DUES,
            onClick = { filterType = TransactionType.DUES },
            label = { Text("Iuran Warga") },
          )
          FilterChip(
            selected = filterType == TransactionType.OTHER_INCOME,
            onClick = { filterType = TransactionType.OTHER_INCOME },
            label = { Text("Pemasukan Lain") },
          )
          FilterChip(
            selected = filterType == TransactionType.EXPENSE,
            onClick = { filterType = TransactionType.EXPENSE },
            label = { Text("Pengeluaran") },
          )
        }
      }

      if (filtered.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
          ) {
            Column(
              modifier = Modifier.padding(24.dp).fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "Belum ada mutasi kas yang cocok.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (isBendahara) "Ketuk tombol + Catat Kas untuk menambahkan pemasukan atau pengeluaran."
                  else "Catatan pemasukan dan pengeluaran dari Bendahara akan tampil di sini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        groupedByDate.forEach { (dateLabel, txsForDate) ->
          item(key = "header_$dateLabel") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50),
              ) {
                Text(
                  text = "${txsForDate.size} item",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }
          items(txsForDate, key = { it.txId }) { tx ->
            val canBendaharaEdit = isBendahara && tx.parsedType != TransactionType.DUES
            TransactionItemCard(
              tx = tx,
              canEdit = canBendaharaEdit,
              onClick = {
                if (canBendaharaEdit) {
                  editingTx = tx
                } else if (tx.hasReceipt) {
                  previewReceiptTx = tx
                }
              },
            )
          }
        }
      }
    }
  }

  // Receipt image preview dialog (Warga & Bendahara)
  previewReceiptTx?.let { tx ->
    ReceiptPreviewDialog(
      tx = tx,
      onFetchReceipt = onFetchReceipt,
      onDismiss = { previewReceiptTx = null },
    )
  }

  // Add / Edit Transaction Sheet (Bendahara only)
  if (showAddSheet || editingTx != null) {
    val existing = editingTx
    var selectedType by remember(existing) {
      mutableStateOf(
        existing?.parsedType?.takeIf { it != TransactionType.DUES } ?: TransactionType.EXPENSE
      )
    }
    var selectedCategory by remember(existing, selectedType) {
      mutableStateOf(
        existing?.category ?: if (selectedType == TransactionType.EXPENSE) {
          BlokD1Directory.expenseCategories.first()
        } else {
          BlokD1Directory.otherIncomeCategories.first()
        }
      )
    }
    var amountText by remember(existing) {
      mutableStateOf(existing?.amount?.toString() ?: "")
    }
    var noteText by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var newReceiptBase64 by remember(existing) { mutableStateOf<String?>(null) }
    var removeReceipt by remember(existing) { mutableStateOf(false) }
    var isCompressingPhoto by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val receiptPicker =
      rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
          scope.launch {
            isCompressingPhoto = true
            formError = null
            ImageCompressionUtil.compressUriToBase64(context, uri).fold(
              onSuccess = { b64 ->
                newReceiptBase64 = b64
                removeReceipt = false
              },
              onFailure = { err ->
                formError = err.localizedMessage ?: "Gagal memproses foto nota."
              },
            )
            isCompressingPhoto = false
          }
        }
      }

    val previewBitmap = remember(newReceiptBase64) { ImageCompressionUtil.decodeBase64(newReceiptBase64) }
    val hasExistingSavedReceipt = existing?.hasReceipt == true && !removeReceipt && newReceiptBase64 == null

    ModalBottomSheet(
      onDismissRequest = {
        showAddSheet = false
        editingTx = null
      }
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = if (existing == null) "Catat Transaksi Kas" else "Edit Transaksi Kas",
          style = MaterialTheme.typography.headlineSmall,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = selectedType == TransactionType.EXPENSE,
            onClick = {
              selectedType = TransactionType.EXPENSE
              if (selectedCategory !in BlokD1Directory.expenseCategories) {
                selectedCategory = BlokD1Directory.expenseCategories.first()
              }
            },
            label = { Text("Pengeluaran") },
          )
          FilterChip(
            selected = selectedType == TransactionType.OTHER_INCOME,
            onClick = {
              selectedType = TransactionType.OTHER_INCOME
              if (selectedCategory !in BlokD1Directory.otherIncomeCategories) {
                selectedCategory = BlokD1Directory.otherIncomeCategories.first()
              }
            },
            label = { Text("Pemasukan Lain") },
          )
        }

        val categories =
          if (selectedType == TransactionType.EXPENSE) BlokD1Directory.expenseCategories
          else BlokD1Directory.otherIncomeCategories

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Kategori", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            categories.forEach { cat ->
              FilterChip(
                selected = selectedCategory == cat,
                onClick = { selectedCategory = cat },
                label = { Text(cat) },
              )
            }
          }
        }

        OutlinedTextField(
          value = amountText,
          onValueChange = { raw ->
            amountText = raw.filter { it.isDigit() }.take(9)
            formError = null
          },
          label = { Text("Nominal (Rp)") },
          prefix = { Text("Rp ") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
        )

        OutlinedTextField(
          value = noteText,
          onValueChange = {
            noteText = it.take(120)
            formError = null
          },
          label = { Text("Keterangan / Catatan") },
          placeholder = { Text("Contoh: Beli lampu pos ronda") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("tx_note_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Foto Bukti Nota / Struk (Opsional)", style = MaterialTheme.typography.labelLarge)
          if (previewBitmap != null) {
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
            ) {
              Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Pratinjau foto nota",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(140.dp),
              )
            }
          } else if (hasExistingSavedReceipt) {
            OutlinedButton(
              onClick = { previewReceiptTx = existing },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Lihat Foto Nota Tersimpan")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                receiptPicker.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              enabled = !isCompressingPhoto && !isMutating,
              modifier = Modifier.weight(1f).testTag("pick_receipt_photo_button"),
            ) {
              Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(
                if (previewBitmap != null || hasExistingSavedReceipt) "Ganti Foto Nota"
                else "Pilih Foto Nota / Struk"
              )
            }
            if (previewBitmap != null || hasExistingSavedReceipt) {
              IconButton(
                onClick = {
                  newReceiptBase64 = null
                  removeReceipt = true
                }
              ) {
                Icon(Icons.Default.Delete, contentDescription = "Hapus foto nota", tint = MaterialTheme.colorScheme.error)
              }
            }
          }

          if (isCompressingPhoto) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Text("Mengompresi foto nota...", style = MaterialTheme.typography.bodySmall)
            }
          }
        }

        if (formError != null) {
          Text(
            text = formError!!,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (existing != null) {
            OutlinedButton(
              onClick = {
                onDeleteTransaction(existing.txId)
                editingTx = null
              },
              enabled = !isMutating,
              colors =
                ButtonDefaults.outlinedButtonColors(
                  contentColor = MaterialTheme.colorScheme.error
                ),
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Hapus")
            }
          }

          Button(
            onClick = {
              val parsedAmount = amountText.toLongOrNull() ?: 0L
              if (parsedAmount <= 0L) {
                formError = "Masukkan nominal lebih dari Rp 0."
                return@Button
              }
              if (existing == null) {
                onAddTransaction(
                  selectedType,
                  selectedCategory,
                  parsedAmount,
                  noteText,
                  System.currentTimeMillis(),
                  newReceiptBase64,
                ) { res ->
                  res.fold(
                    onSuccess = { showAddSheet = false },
                    onFailure = { formError = it.localizedMessage ?: "Gagal menyimpan transaksi." },
                  )
                }
              } else {
                val updated =
                  existing.copy(
                    type = selectedType.name,
                    category = selectedCategory,
                    amount = parsedAmount,
                    note = noteText.trim(),
                  )
                onUpdateTransaction(updated, newReceiptBase64, removeReceipt) { res ->
                  res.fold(
                    onSuccess = { editingTx = null },
                    onFailure = { formError = it.localizedMessage ?: "Gagal memperbarui transaksi." },
                  )
                }
              }
            },
            enabled = !isMutating && !isCompressingPhoto,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("tx_save_button"),
          ) {
            Text(if (existing == null) "Simpan Transaksi" else "Perbarui Transaksi")
          }
        }

        Spacer(Modifier.height(16.dp))
      }
    }
  }
}
