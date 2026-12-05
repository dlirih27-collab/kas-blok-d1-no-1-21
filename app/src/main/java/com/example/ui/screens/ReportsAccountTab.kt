package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.AccessRequest
import com.example.data.AppUpdateInfo
import com.example.data.BlokD1Directory
import com.example.data.LedgerConfig
import com.example.data.MonthlyTransactionsDoc
import com.example.data.PaymentInfo
import com.example.data.SessionRole
import com.example.data.YearlyLedgerSummary
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SettingsBrightness
import com.example.ui.components.AccessRequestsManagementDialog
import com.example.ui.components.AppVersionCard
import com.example.ui.components.DeleteAccountConfirmDialog
import com.example.ui.components.EditAppUpdateDialog
import com.example.ui.components.EditPaymentInfoDialog
import com.example.ui.components.MonthlyCashflowBarChart
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.TreasuryDonutChartCard
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald600
import com.example.ui.theme.ThemeMode
import com.example.util.CurrencyFormat
import com.example.util.DuesReminderScheduler

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsAccountTab(
  ledgerConfig: LedgerConfig,
  yearSummary: YearlyLedgerSummary,
  monthDoc: MonthlyTransactionsDoc,
  pendingAccessRequests: List<AccessRequest>,
  qrisBase64: String?,
  selectedYear: Int,
  selectedMonth: Int,
  sessionRole: SessionRole,
  canSwitchRole: Boolean,
  userEmail: String?,
  isMutating: Boolean,
  onShareTextReport: () -> Unit,
  onSharePdfReport: () -> Unit,
  onSwitchRoleOrHouse: () -> Unit,
  onChangePin: (currentPin: String, newPin: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onFetchPreviousYearBalance: (onDone: (Result<Long?>) -> Unit) -> Unit,
  onUpdateOpeningBalance: (amount: Long, onDone: (Result<Unit>) -> Unit) -> Unit,
  onUpdateMonthlyFee: (newFee: Long, onDone: (Result<Unit>) -> Unit) -> Unit,
  onSavePaymentInfo: (PaymentInfo, newQrisBase64: String?, removeQris: Boolean, onDone: (Result<Unit>) -> Unit) -> Unit,
  onUpdateTreasurerManagement: (
    treasurerName: String,
    backupEmails: List<String>,
    claimPrimaryForSelf: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onSaveAppUpdateInfo: (AppUpdateInfo, onDone: (Result<Unit>) -> Unit) -> Unit,
  onApproveAccessRequest: (
    request: AccessRequest,
    targetHouseId: String,
    useRequesterName: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onRejectAccessRequest: (request: AccessRequest, reason: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onOpenSpreadsheetMigration: () -> Unit,
  onSignOutGoogle: () -> Unit,
  effectiveAppUpdate: AppUpdateInfo = ledgerConfig.parsedAppUpdate(),
  remoteCiBuildNumber: Int = 0,
  isCheckingUpdate: Boolean = false,
  updateCheckStatus: String? = null,
  onCheckUpdateClick: () -> Unit = {},
  activeSubTab: Int = 0, // 0 = Laporan Kas, 1 = Akun & Pengaturan
  onSubTabChange: (Int) -> Unit = {},
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  onThemeModeChange: (ThemeMode) -> Unit = {},
  onMonthSelect: (Int) -> Unit = {},
  onDeleteAccount: (onDone: (Result<Unit>) -> Unit) -> Unit = { it(Result.success(Unit)) },
) {
  val context = LocalContext.current
  val isBendahara = sessionRole is SessionRole.Bendahara
  val houseLabel =
    when (sessionRole) {
      is SessionRole.Warga -> "${sessionRole.houseId} (${sessionRole.residentName})"
      is SessionRole.Bendahara -> "Kas Blok D1"
      SessionRole.Unselected -> ""
    }

  var showPinDialog by remember { mutableStateOf(false) }
  var showOpeningBalanceDialog by remember { mutableStateOf(false) }
  var showMonthlyFeeDialog by remember { mutableStateOf(false) }
  var showPaymentInfoDialog by remember { mutableStateOf(false) }
  var showTreasurerMgmtDialog by remember { mutableStateOf(false) }
  var showAppUpdateDialog by remember { mutableStateOf(false) }
  var showAccessApprovalDialog by remember { mutableStateOf(false) }
  var showPrivacyDialog by remember { mutableStateOf(false) }
  var showDeleteAccountDialog by remember { mutableStateOf(false) }

  var reminderSettings by remember { mutableStateOf(DuesReminderScheduler.loadSettings(context)) }

  val notificationPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        reminderSettings =
          DuesReminderScheduler.saveAndApply(
            context = context,
            enabled = true,
            dayOfMonth = reminderSettings.dayOfMonth,
            houseLabel = houseLabel,
          )
        Toast.makeText(
          context,
          "Pengingat iuran aktif setiap tanggal ${reminderSettings.dayOfMonth}.",
          Toast.LENGTH_SHORT,
        ).show()
      } else {
        Toast.makeText(
          context,
          "Izin notifikasi ditolak. Aktifkan di Pengaturan HP jika ingin pengingat.",
          Toast.LENGTH_LONG,
        ).show()
      }
    }

  val enableReminderFlow: (Boolean, Int) -> Unit = { wantEnabled, targetDay ->
    if (!wantEnabled) {
      reminderSettings =
        DuesReminderScheduler.saveAndApply(context, false, targetDay, houseLabel)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      reminderSettings = reminderSettings.copy(dayOfMonth = targetDay)
      notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      reminderSettings =
        DuesReminderScheduler.saveAndApply(context, true, targetDay, houseLabel)
      Toast.makeText(
        context,
        "Pengingat aktif setiap tanggal $targetDay pukul 09.00.",
        Toast.LENGTH_SHORT,
      ).show()
    }
  }

  val monthName = BlokD1Directory.monthNamesFull[selectedMonth - 1]
  val paidCount = yearSummary.paidHousesCountForMonth(selectedMonth)
  val monthIncome = yearSummary.monthlyIncome[selectedMonth.toString()] ?: 0L
  val monthExpense = yearSummary.monthlyExpense[selectedMonth.toString()] ?: 0L

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("reports_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Segmented switcher: Laporan Kas vs Akun & Pengaturan
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = activeSubTab == 0,
          onClick = { onSubTabChange(0) },
          label = { Text("Laporan Kas") },
          modifier = Modifier.weight(1f).testTag("subtab_laporan_chip"),
        )
        FilterChip(
          selected = activeSubTab == 1,
          onClick = { onSubTabChange(1) },
          label = { Text("Akun & Pengaturan") },
          modifier = Modifier.weight(1f).testTag("subtab_pengaturan_chip"),
        )
      }
    }

    if (activeSubTab == 0) {
      // Summary statement card
      item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Ringkasan Laporan Kas",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Periode $monthName $selectedYear · ${monthDoc.parsedTransactions().size} mutasi tercatat",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          ReportMetricRow("Saldo Awal ($selectedYear)", yearSummary.openingBalance)
          ReportMetricRow("Total Iuran Wajib ($selectedYear)", yearSummary.totalDuesIncome, Emerald600)
          ReportMetricRow("Total Pemasukan Lain ($selectedYear)", yearSummary.totalOtherIncome, Emerald600)
          ReportMetricRow("Total Pengeluaran ($selectedYear)", yearSummary.totalExpense, Coral600)
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          ReportMetricRow("Saldo Kas Terkini", yearSummary.currentBalance, MaterialTheme.colorScheme.primary)
          ReportMetricRow("Pemasukan ($monthName)", monthIncome)
          ReportMetricRow("Pengeluaran ($monthName)", monthExpense)
          ReportMetricRow("Rumah Lunas ($monthName)", paidCount.toLong(), suffix = " / 21 Rumah", formatAsMoney = false)
        }
      }
    }

    // Export / Share buttons
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Bagikan Ringkasan Laporan",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Kirim rekap ke WhatsApp atau ekspor PDF resmi bertabel lengkap dengan logo & tanda tangan Bendahara.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onShareTextReport,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("share_text_report_button"),
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Bagikan Teks")
            }
            OutlinedButton(
              onClick = onSharePdfReport,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("share_pdf_report_button"),
            ) {
              Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Ekspor PDF")
            }
          }
        }
      }
    }

      // Grafik Bulanan & Komposisi Dana Lengkap di tab Laporan
      item {
        MonthlyCashflowBarChart(
          monthlyIncome = yearSummary.monthlyIncome,
          monthlyExpense = yearSummary.monthlyExpense,
          selectedMonth = selectedMonth,
          onMonthTapped = onMonthSelect,
        )
      }

      item {
        TreasuryDonutChartCard(
          totalDuesIncome = yearSummary.totalDuesIncome,
          totalOtherIncome = yearSummary.totalOtherIncome,
          categoryExpenses = yearSummary.categoryExpenses,
        )
      }
    } else {
      // Pengaturan Tema Tampilan (Ikuti Sistem / Terang / Gelap)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(20.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Tema Tampilan",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Pilih tampilan terang, gelap elegan, atau ikuti pengaturan HP Anda.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ThemeMode.entries.forEach { mode ->
                val icon =
                  when (mode) {
                    ThemeMode.SYSTEM -> Icons.Default.SettingsBrightness
                    ThemeMode.LIGHT -> Icons.Default.LightMode
                    ThemeMode.DARK -> Icons.Default.DarkMode
                  }
                FilterChip(
                  selected = themeMode == mode,
                  onClick = { onThemeModeChange(mode) },
                  leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                  label = { Text(mode.label) },
                  modifier = Modifier.weight(1f).testTag("theme_mode_${mode.name.lowercase()}"),
                )
              }
            }
          }
        }
      }

    // Pengingat Jatuh Tempo Iuran Bulanan (Tersedia untuk Warga & Bendahara)
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .testTag("reminder_settings_card"),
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
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = Emerald600,
              )
              Column {
                Text(
                  text = "Pengingat Iuran Bulanan",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (reminderSettings.enabled) "Aktif setiap tanggal ${reminderSettings.dayOfMonth} pukul 09.00"
                    else "Aktifkan pengingat otomatis tiap bulan",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = reminderSettings.enabled,
              onCheckedChange = { checked -> enableReminderFlow(checked, reminderSettings.dayOfMonth) },
              modifier = Modifier.testTag("reminder_toggle_switch"),
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf(1, 5, 10, 15).forEach { dayOption ->
              FilterChip(
                selected = reminderSettings.dayOfMonth == dayOption,
                onClick = {
                  if (reminderSettings.enabled) {
                    enableReminderFlow(true, dayOption)
                  } else {
                    reminderSettings = reminderSettings.copy(dayOfMonth = dayOption)
                  }
                },
                label = { Text("Tgl $dayOption") },
              )
            }
          }

          if (reminderSettings.enabled) {
            TextButton(
              onClick = {
                DuesReminderScheduler.showReminderNotification(context, houseLabel)
                Toast.makeText(context, "Notifikasi uji coba dikirim.", Toast.LENGTH_SHORT).show()
              },
              contentPadding = PaddingValues(0.dp),
            ) {
              Text("Uji Notifikasi Pengingat Sekarang")
            }
          }
        }
      }
    }

    // Role & Bendahara controls
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Akun & Peran Akses",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )

          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              val roleLabel =
                when (sessionRole) {
                  is SessionRole.Bendahara -> "Bendahara (Akses Edit & Tambah)"
                  is SessionRole.Warga -> "Warga ${sessionRole.houseId} · ${sessionRole.residentName} (Terverifikasi)"
                  SessionRole.Unselected -> "Belum Dipilih"
                }
              Text(
                text = roleLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (userEmail != null) {
                Text(
                  text = "Verifikasi Google: $userEmail",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (canSwitchRole) {
            OutlinedButton(
              onClick = onSwitchRoleOrHouse,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("switch_house_or_role_button"),
            ) {
              Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Ganti Mode / Pratinjau Warga")
            }
          } else if (sessionRole is SessionRole.Warga) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Rumah ${sessionRole.houseId} terverifikasi dan terkunci ke email Google ini. Hubungi Bendahara jika pindah rumah atau ganti email.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }

          if (isBendahara) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
              text = "Pengaturan Bendahara",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )

            OutlinedButton(
              onClick = { showAccessApprovalDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("manage_access_requests_button"),
            ) {
              Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Persetujuan Akses Warga (${pendingAccessRequests.size})")
            }

            OutlinedButton(
              onClick = onOpenSpreadsheetMigration,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("spreadsheet_import_button"),
            ) {
              Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Migrasi Data dari Spreadsheet")
            }

            OutlinedButton(
              onClick = { showPaymentInfoDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("manage_payment_info_button"),
            ) {
              Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Atur Rekening & QRIS Iuran")
            }

            OutlinedButton(
              onClick = { showMonthlyFeeDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_monthly_fee_button"),
            ) {
              Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Ubah Tarif Iuran (${CurrencyFormat.formatCompactRupiah(ledgerConfig.monthlyFee)}/bln)")
            }

            OutlinedButton(
              onClick = { showOpeningBalanceDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_opening_balance_button"),
            ) {
              Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Saldo Awal $selectedYear / Tarik Tahun Lalu")
            }

            OutlinedButton(
              onClick = { showTreasurerMgmtDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("manage_treasurer_button"),
            ) {
              Icon(Icons.Default.SupervisorAccount, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Bendahara Cadangan & Nama TTD PDF")
            }

            OutlinedButton(
              onClick = { showPinDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("change_pin_button"),
            ) {
              Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Ubah PIN Bendahara")
            }
          }

          OutlinedButton(
            onClick = { showPrivacyDialog = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("privacy_policy_button"),
          ) {
            Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kebijakan Privasi & Keamanan Data")
          }

          OutlinedButton(
            onClick = onSignOutGoogle,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_google_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Keluar Akun Google")
          }

          OutlinedButton(
            onClick = { showDeleteAccountDialog = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_account_button"),
          ) {
            Icon(
              Icons.Default.DeleteForever,
              contentDescription = null,
              tint = Coral600,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Hapus Akun & Data Pribadi", color = Coral600)
          }
        }
      }
    }

      item {
        AppVersionCard(
          appUpdate = effectiveAppUpdate,
          remoteCiBuildNumber = remoteCiBuildNumber,
          isBendahara = isBendahara,
          isCheckingUpdate = isCheckingUpdate,
          updateCheckStatus = updateCheckStatus,
          onCheckUpdateClick = onCheckUpdateClick,
          onEditUpdateInfoClick = { showAppUpdateDialog = true },
        )
      }
    }
  }

  // Dialog Ubah PIN
  if (showPinDialog) {
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showPinDialog = false },
      title = { Text("Ubah PIN Bendahara") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (ledgerConfig.pinConfigured) {
            OutlinedTextField(
              value = oldPin,
              onValueChange = {
                oldPin = it.filter { ch -> ch.isDigit() }.take(6)
                err = null
              },
              label = { Text("PIN Lama (6 digit)") },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
            )
          }
          OutlinedTextField(
            value = newPin,
            onValueChange = {
              newPin = it.filter { ch -> ch.isDigit() }.take(6)
              err = null
            },
            label = { Text("PIN Baru (6 digit)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
          )
          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onChangePin(oldPin, newPin) { res ->
              res.fold(
                onSuccess = { showPinDialog = false },
                onFailure = { err = it.localizedMessage ?: "Gagal mengubah PIN." },
              )
            }
          },
          enabled = !isMutating,
        ) { Text("Simpan") }
      },
      dismissButton = {
        TextButton(onClick = { showPinDialog = false }) { Text("Batal") }
      },
    )
  }

  // Dialog Saldo Awal + Tarik Saldo Akhir Tahun Sebelumnya
  if (showOpeningBalanceDialog) {
    var balanceStr by remember { mutableStateOf(yearSummary.openingBalance.toString()) }
    var infoMsg by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showOpeningBalanceDialog = false },
      title = { Text("Saldo Awal Tahun $selectedYear") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = {
              infoMsg = null
              err = null
              onFetchPreviousYearBalance { res ->
                res.fold(
                  onSuccess = { prevBal ->
                    if (prevBal == null) {
                      infoMsg = "Belum ada catatan kas tahun ${selectedYear - 1}."
                    } else {
                      balanceStr = prevBal.coerceAtLeast(0L).toString()
                      infoMsg = "Saldo akhir ${selectedYear - 1}: ${CurrencyFormat.formatRupiah(prevBal)}"
                    }
                  },
                  onFailure = { err = it.localizedMessage ?: "Gagal mengambil data tahun lalu." },
                )
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("pull_prev_year_balance_button"),
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tarik Saldo Akhir Tahun ${selectedYear - 1}")
          }

          if (infoMsg != null) {
            Text(infoMsg!!, color = Emerald600, style = MaterialTheme.typography.bodySmall)
          }

          OutlinedTextField(
            value = balanceStr,
            onValueChange = {
              balanceStr = it.filter { ch -> ch.isDigit() }.take(10)
              err = null
            },
            label = { Text("Nominal Saldo Awal (Rp)") },
            prefix = { Text("Rp ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val amount = balanceStr.toLongOrNull()
            if (amount == null || amount < 0L) {
              err = "Nominal tidak valid."
              return@Button
            }
            onUpdateOpeningBalance(amount) { res ->
              res.fold(
                onSuccess = { showOpeningBalanceDialog = false },
                onFailure = { err = it.localizedMessage ?: "Gagal memperbarui saldo awal." },
              )
            }
          },
          enabled = !isMutating,
        ) { Text("Simpan") }
      },
      dismissButton = {
        TextButton(onClick = { showOpeningBalanceDialog = false }) { Text("Batal") }
      },
    )
  }

  // Dialog Ubah Tarif Iuran Bulanan
  if (showMonthlyFeeDialog) {
    var feeStr by remember { mutableStateOf(ledgerConfig.monthlyFee.toString()) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showMonthlyFeeDialog = false },
      title = { Text("Ubah Nominal Iuran Bulanan") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Tarif baru akan berlaku untuk pencatatan iuran berikutnya dan tampilan informasi warga.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = feeStr,
            onValueChange = {
              feeStr = it.filter { ch -> ch.isDigit() }.take(8)
              err = null
            },
            label = { Text("Iuran per Bulan (Rp)") },
            prefix = { Text("Rp ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("monthly_fee_input"),
          )
          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val parsed = feeStr.toLongOrNull() ?: 0L
            if (parsed < 1_000L) {
              err = "Nominal minimal Rp 1.000."
              return@Button
            }
            onUpdateMonthlyFee(parsed) { res ->
              res.fold(
                onSuccess = { showMonthlyFeeDialog = false },
                onFailure = { err = it.localizedMessage ?: "Gagal memperbarui tarif." },
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier.testTag("save_monthly_fee_button"),
        ) { Text("Simpan") }
      },
      dismissButton = {
        TextButton(onClick = { showMonthlyFeeDialog = false }) { Text("Batal") }
      },
    )
  }

  // Dialog Atur Rekening & QRIS
  if (showPaymentInfoDialog) {
    EditPaymentInfoDialog(
      initialInfo = ledgerConfig.parsedPaymentInfo(),
      currentQrisBase64 = qrisBase64,
      isMutating = isMutating,
      onSave = onSavePaymentInfo,
      onDismiss = { showPaymentInfoDialog = false },
    )
  }

  // Dialog Kelola Bendahara Cadangan, Nama TTD PDF & Serah Terima
  if (showTreasurerMgmtDialog) {
    var signerName by remember { mutableStateOf(ledgerConfig.treasurerName) }
    var backupEmails by remember { mutableStateOf(ledgerConfig.backupTreasurerEmails) }
    var newBackupEmail by remember { mutableStateOf("") }
    var claimPrimary by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { showTreasurerMgmtDialog = false },
      title = { Text("Pengurus Bendahara & TTD") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = signerName,
            onValueChange = {
              signerName = it.take(60)
              err = null
            },
            label = { Text("Nama Bendahara (di TTD PDF)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("treasurer_signer_name_input"),
          )

          Text(
            text = "Akun Google Bendahara Cadangan (Maks 5)",
            style = MaterialTheme.typography.labelLarge,
          )
          Text(
            text = "Email terdaftar di bawah ini dapat masuk ke mode Bendahara menggunakan PIN yang sama.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = newBackupEmail,
              onValueChange = {
                newBackupEmail = it
                err = null
              },
              label = { Text("Email Google cadangan") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              modifier = Modifier.weight(1f).testTag("backup_treasurer_email_input"),
            )
            OutlinedButton(
              onClick = {
                val clean = newBackupEmail.trim().lowercase()
                if (!clean.contains("@") || !clean.contains(".")) {
                  err = "Format email tidak valid."
                } else if (backupEmails.size >= 5) {
                  err = "Maksimal 5 akun cadangan."
                } else if (clean !in backupEmails) {
                  backupEmails = backupEmails + clean
                  newBackupEmail = ""
                }
              },
              contentPadding = PaddingValues(horizontal = 10.dp),
              modifier = Modifier.testTag("add_backup_treasurer_button"),
            ) {
              Icon(Icons.Default.Add, contentDescription = "Tambah", modifier = Modifier.size(18.dp))
            }
          }

          if (backupEmails.isNotEmpty()) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              backupEmails.forEach { mail ->
                InputChip(
                  selected = false,
                  onClick = { backupEmails = backupEmails - mail },
                  label = { Text(mail, style = MaterialTheme.typography.labelSmall) },
                  trailingIcon = {
                    Icon(Icons.Default.Close, contentDescription = "Hapus $mail", modifier = Modifier.size(14.dp))
                  },
                )
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { claimPrimary = !claimPrimary },
          ) {
            Checkbox(checked = claimPrimary, onCheckedChange = { claimPrimary = it })
            Text(
              text = "Jadikan akun Google saat ini sebagai Bendahara Utama",
              style = MaterialTheme.typography.bodySmall,
            )
          }

          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateTreasurerManagement(signerName, backupEmails, claimPrimary) { res ->
              res.fold(
                onSuccess = { showTreasurerMgmtDialog = false },
                onFailure = { err = it.localizedMessage ?: "Gagal menyimpan pengaturan." },
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier.testTag("save_treasurer_mgmt_button"),
        ) { Text("Simpan") }
      },
      dismissButton = {
        TextButton(onClick = { showTreasurerMgmtDialog = false }) { Text("Batal") }
      },
    )
  }

  if (showAppUpdateDialog && isBendahara) {
    EditAppUpdateDialog(
      initialInfo = effectiveAppUpdate,
      isMutating = isMutating,
      onSave = onSaveAppUpdateInfo,
      onDismiss = { showAppUpdateDialog = false },
    )
  }

  if (showAccessApprovalDialog && isBendahara) {
    AccessRequestsManagementDialog(
      pendingRequests = pendingAccessRequests,
      ledgerConfig = ledgerConfig,
      isMutating = isMutating,
      onApprove = onApproveAccessRequest,
      onReject = onRejectAccessRequest,
      onDismiss = { showAccessApprovalDialog = false },
    )
  }

  if (showPrivacyDialog) {
    PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
  }

  if (showDeleteAccountDialog) {
    DeleteAccountConfirmDialog(
      userEmail = userEmail,
      isMutating = isMutating,
      onConfirmDelete = { onDone ->
        onDeleteAccount { res ->
          if (res.isSuccess) showDeleteAccountDialog = false
          onDone(res)
        }
      },
      onDismiss = { showDeleteAccountDialog = false },
    )
  }
}

@Composable
private fun ReportMetricRow(
  label: String,
  value: Long,
  valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
  suffix: String = "",
  formatAsMoney: Boolean = true,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = if (formatAsMoney) CurrencyFormat.formatRupiah(value) else "$value$suffix",
      style = BankingNumberStyle.copy(fontSize = 14.sp),
      color = valueColor,
    )
  }
}
