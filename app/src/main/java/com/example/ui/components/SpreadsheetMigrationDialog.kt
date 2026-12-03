package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppsScriptSyncClient
import com.example.data.MigrationUiState
import com.example.data.RelationalCsvTable
import com.example.data.SpreadsheetMigrationBundle
import com.example.data.SpreadsheetYearImport
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.util.CurrencyFormat

@Composable
fun BundledMigrationBannerCard(
  onOpenBundledMigration: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = Emerald100.copy(alpha = 0.65f)),
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, Emerald600.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        .testTag("bundled_migration_banner_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Inventory2,
          contentDescription = null,
          tint = Emerald600,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = "Data Okt–Nov 2026 Siap Dimasukkan ke Cloud",
          style = MaterialTheme.typography.titleMedium,
          color = Emerald600,
        )
      }
      Text(
        text = "41 iuran lunas (Rp 410.000), 21 nama gabungan warga, & 21 kontak HP siap disalin ke Firestore cloud dan bebas diedit kapan saja.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Button(
        onClick = onOpenBundledMigration,
        colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_bundled_migration_button"),
      ) {
        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Pratinjau & Masukkan ke Cloud")
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SpreadsheetMigrationDialog(
  initialYear: Int,
  migrationState: MigrationUiState,
  stagedRelationalTables: Map<RelationalCsvTable, String>,
  hasBundledMigration: Boolean,
  isMutating: Boolean,
  onFetchAppsScript: (url: String, fallbackYear: Int) -> Unit,
  onParseTextOrCsv: (rawText: String, sourceLabel: String, fallbackYear: Int) -> Unit,
  onPickFiles: (files: List<Pair<String, String>>, fallbackYear: Int) -> Unit,
  onProcessRelationalCsv: (fallbackYear: Int) -> Unit,
  onClearRelationalCsv: () -> Unit,
  onLoadBundledAsset: (fallbackYear: Int) -> Unit,
  onConfirmApply: (bundle: SpreadsheetMigrationBundle, onDone: () -> Unit) -> Unit,
  onResetToInput: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var selectedSourceTab by remember { mutableIntStateOf(0) }
  var urlInput by remember { mutableStateOf(AppsScriptSyncClient.loadSavedUrl(context)) }
  var pastedText by remember { mutableStateOf("") }
  var fallbackYear by remember { mutableIntStateOf(initialYear.coerceIn(2020, 2100)) }
  var showSnippetGuide by remember { mutableStateOf(false) }
  var selectedPreviewYearIdx by remember { mutableIntStateOf(0) }

  LaunchedEffect(migrationState) {
    if (migrationState is MigrationUiState.Error && migrationState.showSnippetHint) {
      showSnippetGuide = true
    }
    if (migrationState is MigrationUiState.PreviewReady) {
      selectedPreviewYearIdx = (migrationState.bundle.years.size - 1).coerceAtLeast(0)
    }
  }

  val filePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
      if (uris.isEmpty()) return@rememberLauncherForActivityResult
      try {
        val loadedFiles = mutableListOf<Pair<String, String>>()
        for (uri in uris.take(12)) {
          val fileName = resolveDisplayName(context, uri)
          val text =
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
              val content = reader.readText()
              if (content.length > 4_000_000) {
                throw IllegalArgumentException("Ukuran file $fileName melebihi batas 4 MB.")
              }
              content
            } ?: throw IllegalStateException("File $fileName tidak dapat dibuka.")
          loadedFiles.add(fileName to text)
        }
        onPickFiles(loadedFiles, fallbackYear)
      } catch (e: Exception) {
        Toast.makeText(
          context,
          e.localizedMessage ?: "Gagal membaca file CSV/JSON.",
          Toast.LENGTH_LONG,
        ).show()
      }
    }

  val isBusy =
    isMutating ||
      migrationState is MigrationUiState.Fetching ||
      migrationState is MigrationUiState.Applying

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = {
      Text(
        text =
          when (migrationState) {
            is MigrationUiState.PreviewReady ->
              if (migrationState.bundle.contactsOnly) {
                "Pratinjau Direktori Kontak Warga"
              } else {
                "Pratinjau Migrasi (${migrationState.bundle.years.size} Tahun)"
              }
            is MigrationUiState.Applying -> "Menyimpan..."
            else -> "Migrasi Data dari Spreadsheet"
          }
      )
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 480.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when (migrationState) {
          is MigrationUiState.PreviewReady -> {
            val bundle = migrationState.bundle
            MigrationPreviewContent(
              bundle = bundle,
              selectedYearIndex = selectedPreviewYearIdx.coerceIn(0, (bundle.years.size - 1).coerceAtLeast(0)),
              onSelectYearIndex = { selectedPreviewYearIdx = it },
            )
          }

          is MigrationUiState.Applying -> {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator()
              Text(
                text = migrationState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          else -> {
            if (hasBundledMigration) {
              OutlinedButton(
                onClick = { onLoadBundledAsset(fallbackYear) },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("load_bundled_migration_button"),
              ) {
                Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Masukkan Data Okt–Nov 2026 ke Cloud")
              }
            }

            SecondaryTabRow(selectedTabIndex = selectedSourceTab) {
              Tab(
                selected = selectedSourceTab == 0,
                onClick = { selectedSourceTab = 0 },
                text = { Text("Link Apps Script", maxLines = 1) },
                modifier = Modifier.testTag("migration_tab_link"),
              )
              Tab(
                selected = selectedSourceTab == 1,
                onClick = { selectedSourceTab = 1 },
                text = { Text("File CSV / Tempel", maxLines = 1) },
                modifier = Modifier.testTag("migration_tab_file"),
              )
            }

            if (selectedSourceTab == 0) {
              Text(
                text = "Link Web App Anda sudah terpasang di bawah. Aplikasi otomatis memanggil parameter ?kasblokd1=1 agar HTML web Anda tetap berjalan normal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it.take(500) },
                label = { Text("Link Web App Apps Script (https://...)") },
                placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("apps_script_url_input"),
              )

              FallbackYearRow(
                year = fallbackYear,
                onYearChange = { fallbackYear = it },
              )

              SnippetGuideAccordion(
                expanded = showSnippetGuide,
                onToggle = { showSnippetGuide = !showSnippetGuide },
                onCopySnippet = {
                  val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                  clipboard.setPrimaryClip(
                    ClipData.newPlainText(
                      "Kas Blok D1 Apps Script",
                      AppsScriptSyncClient.APPS_SCRIPT_DOGET_SNIPPET,
                    )
                  )
                  Toast.makeText(
                    context,
                    "Kode ?kasblokd1=1 disalin ke clipboard.",
                    Toast.LENGTH_SHORT,
                  ).show()
                },
              )
            } else {
              Text(
                text = "Pilih banyak file .csv sekaligus (houses, house_contacts, payments, expenses, fee_settings) atau 1 file rekap CSV/JSON.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              OutlinedButton(
                onClick = {
                  filePickerLauncher.launch(arrayOf("text/*", "application/json", "*/*"))
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_migration_file_button"),
              ) {
                Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pilih File CSV / JSON (Bisa Banyak)")
              }

              if (stagedRelationalTables.isNotEmpty()) {
                RelationalCsvStagingCard(
                  stagedTables = stagedRelationalTables,
                  isBusy = isBusy,
                  onProcessClick = { onProcessRelationalCsv(fallbackYear) },
                  onClearClick = onClearRelationalCsv,
                )
              }

              FallbackYearRow(
                year = fallbackYear,
                onYearChange = { fallbackYear = it },
              )

              OutlinedTextField(
                value = pastedText,
                onValueChange = { pastedText = it },
                label = { Text("Atau tempel teks CSV / JSON di sini") },
                placeholder = { Text("Rumah,Nama,HP,Jan,Feb,... atau {\"years\":[...]}") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("paste_migration_input"),
              )
            }

            if (migrationState is MigrationUiState.Fetching) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                  text = migrationState.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            if (migrationState is MigrationUiState.Error) {
              Surface(
                color = Coral600.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = migrationState.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = Coral600,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      when (migrationState) {
        is MigrationUiState.PreviewReady -> {
          val bundle = migrationState.bundle
          Button(
            onClick = {
              onConfirmApply(bundle) { onDismiss() }
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
            modifier = Modifier.testTag("confirm_migration_overwrite_button"),
          ) {
            Text(
              when {
                bundle.contactsOnly -> "Simpan Direktori Kontak"
                bundle.years.size == 1 -> "Timpa Tahun ${bundle.years.first().year}"
                else -> "Timpa & Simpan ${bundle.years.size} Tahun"
              }
            )
          }
        }

        is MigrationUiState.Applying -> Unit

        else -> {
          if (selectedSourceTab == 0) {
            Button(
              onClick = { onFetchAppsScript(urlInput, fallbackYear) },
              enabled = !isBusy,
              modifier = Modifier.testTag("fetch_migration_button"),
            ) {
              Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Tarik & Pratinjau")
            }
          } else {
            Button(
              onClick = { onParseTextOrCsv(pastedText, "Teks Tempelan", fallbackYear) },
              enabled = !isBusy && pastedText.isNotBlank(),
              modifier = Modifier.testTag("parse_pasted_migration_button"),
            ) {
              Text("Proses Teks")
            }
          }
        }
      }
    },
    dismissButton = {
      when (migrationState) {
        is MigrationUiState.PreviewReady -> {
          TextButton(
            onClick = onResetToInput,
            enabled = !isBusy,
          ) { Text("Kembali") }
        }

        is MigrationUiState.Applying -> Unit

        else -> {
          TextButton(
            onClick = onDismiss,
            enabled = !isBusy,
          ) { Text("Batal") }
        }
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MigrationPreviewContent(
  bundle: SpreadsheetMigrationBundle,
  selectedYearIndex: Int,
  onSelectYearIndex: (Int) -> Unit,
) {
  if (bundle.contactsOnly) {
    Surface(
      color = Emerald100.copy(alpha = 0.7f),
      shape = RoundedCornerShape(12.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .border(1.dp, Emerald600.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
    ) {
      Row(
        modifier = Modifier.padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = null,
          tint = Emerald600,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "Mode Sinkronisasi Kontak Saja: Hanya memperbarui nama & nomor WhatsApp warga (D1-01 s.d. D1-21). Data iuran, mutasi kas, saldo, PIN, & ikatan akun tetap aman.",
          style = MaterialTheme.typography.bodySmall,
          color = Emerald600,
        )
      }
    }
  } else {
    val yearLabels = bundle.years.joinToString(", ") { it.year.toString() }
    Surface(
      color = Amber100,
      shape = RoundedCornerShape(12.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .border(1.dp, Amber600.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
    ) {
      Row(
        modifier = Modifier.padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          imageVector = Icons.Default.Warning,
          contentDescription = null,
          tint = Amber600,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "Mode Timpa Penuh ke Cloud: Data iuran, mutasi 12 bulan, dan saldo awal tahun ($yearLabels) akan disimpan ke cloud Firestore agar dapat dikelola langsung dari aplikasi. Ikatan email warga, PIN, Bendahara, & QRIS tetap aman.",
          style = MaterialTheme.typography.bodySmall,
          color = Amber600,
        )
      }
    }
  }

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
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      MigrationMetricRow("Sumber Data", bundle.sourceLabel)
      if (!bundle.contactsOnly) {
        MigrationMetricRow("Tarif Iuran Default", "${CurrencyFormat.formatCompactRupiah(bundle.monthlyFee)}/bln")
      }
      MigrationMetricRow(
        "Direktori Warga",
        "${bundle.residents.size} rumah · ${bundle.residentPhones.size} no. HP",
      )
      MigrationMetricRow(
        "Pembaruan Kontak",
        "${bundle.updatedNamesCount} nama · ${bundle.updatedPhonesCount} no. HP baru",
        Emerald600,
      )
      if (!bundle.contactsOnly) {
        MigrationMetricRow("Jumlah Tahun Dimigrasi", "${bundle.years.size} tahun")
      }
    }
  }

  if (bundle.years.isNotEmpty()) {
    if (bundle.years.size > 1) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        bundle.years.forEachIndexed { idx, yr ->
          FilterChip(
            selected = idx == selectedYearIndex,
            onClick = { onSelectYearIndex(idx) },
            label = { Text("Tahun ${yr.year}") },
          )
        }
      }
    }

    val yearImport: SpreadsheetYearImport = bundle.years[selectedYearIndex.coerceIn(0, bundle.years.lastIndex)]
    val effectiveFee = (yearImport.explicitMonthlyFee ?: bundle.monthlyFee).coerceIn(1_000L, 10_000_000L)

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(14.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "Rincian Tahun ${yearImport.year}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MigrationMetricRow("Saldo Awal", CurrencyFormat.formatRupiah(yearImport.openingBalance))
        MigrationMetricRow(
          "Iuran Warga",
          "${yearImport.totalDuesCount} bln · ${CurrencyFormat.formatRupiah(yearImport.duesTotal(effectiveFee))}",
          Emerald600,
        )
        MigrationMetricRow(
          "Pemasukan Lain",
          "${yearImport.otherIncomeCount} item · ${CurrencyFormat.formatRupiah(yearImport.otherIncomeTotal)}",
          Emerald600,
        )
        MigrationMetricRow(
          "Pengeluaran Kas",
          "${yearImport.expenseCount} item · ${CurrencyFormat.formatRupiah(yearImport.expenseTotal)}",
          Coral600,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MigrationMetricRow(
          "Estimasi Saldo Akhir",
          CurrencyFormat.formatRupiah(yearImport.projectedEndingBalance(effectiveFee)),
          MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RelationalCsvStagingCard(
  stagedTables: Map<RelationalCsvTable, String>,
  isBusy: Boolean,
  onProcessClick: () -> Unit,
  onClearClick: () -> Unit,
) {
  val missingHouses =
    (RelationalCsvTable.PAYMENTS in stagedTables || RelationalCsvTable.HOUSE_CONTACTS in stagedTables) &&
      RelationalCsvTable.HOUSES !in stagedTables
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    shape = RoundedCornerShape(12.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
        .testTag("relational_csv_staging_card"),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Tabel CSV Terdeteksi (${stagedTables.size}/5)",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(
          onClick = onClearClick,
          enabled = !isBusy,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          modifier = Modifier.testTag("clear_relational_csv_button"),
        ) {
          Text("Reset")
        }
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        RelationalCsvTable.entries.forEach { table ->
          val loaded = table in stagedTables
          Surface(
            color = if (loaded) Emerald100 else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(8.dp),
            modifier =
              Modifier.border(
                1.dp,
                if (loaded) Emerald600.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(8.dp),
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (loaded) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = Emerald600,
                  modifier = Modifier.size(14.dp),
                )
              }
              Text(
                text = table.tableName,
                style = MaterialTheme.typography.labelSmall,
                color = if (loaded) Emerald600 else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (loaded) FontWeight.SemiBold else FontWeight.Normal,
              )
            }
          }
        }
      }
      if (missingHouses) {
        Text(
          text = "Tambahkan juga file houses.csv agar ID rumah pada payments/contacts dapat dicocokkan.",
          style = MaterialTheme.typography.bodySmall,
          color = Amber600,
        )
      }
      Button(
        onClick = onProcessClick,
        enabled = !isBusy && !missingHouses,
        colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("process_relational_csv_button"),
      ) {
        Text("Proses Tabel CSV (${stagedTables.size})")
      }
    }
  }
}

@Composable
private fun FallbackYearRow(
  year: Int,
  onYearChange: (Int) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = "Tahun default (jika belum tertulis):",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      OutlinedButton(
        onClick = { if (year > 2020) onYearChange(year - 1) },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
      ) { Text("-") }
      Text(
        text = year.toString(),
        style = BankingNumberStyle.copy(fontSize = 14.sp),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      OutlinedButton(
        onClick = { if (year < 2100) onYearChange(year + 1) },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
      ) { Text("+") }
    }
  }
}

@Composable
private fun SnippetGuideAccordion(
  expanded: Boolean,
  onToggle: () -> Unit,
  onCopySnippet: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    shape = RoundedCornerShape(12.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.Code,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Panduan & Salin Kode ?kasblokd1=1",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Tempelkan di bagian atas fungsi doGet(e) pada Google Apps Script Anda, lalu Deploy → Manage Deployments → Edit → New version (Who has access: Anyone):",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = AppsScriptSyncClient.APPS_SCRIPT_DOGET_SNIPPET,
              style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.sp,
              ),
              modifier = Modifier.padding(8.dp),
            )
          }
          OutlinedButton(
            onClick = onCopySnippet,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("copy_apps_script_snippet_button"),
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Salin Kode Apps Script")
          }
        }
      }
    }
  }
}

@Composable
private fun MigrationMetricRow(
  label: String,
  value: String,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = BankingNumberStyle.copy(fontSize = 13.sp),
      color = valueColor,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
  context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
    if (cursor.moveToFirst()) {
      val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (nameIdx >= 0) {
        val name = cursor.getString(nameIdx)
        if (!name.isNullOrBlank()) return name
      }
    }
  }
  return uri.lastPathSegment?.substringAfterLast('/') ?: "CSV/JSON"
}
