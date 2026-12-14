package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.AccessRequest
import com.example.data.AppUpdateInfo
import com.example.data.BlokD1Directory
import com.example.data.HouseRegistration
import com.example.data.LedgerConfig
import com.example.data.MonthlyTransactionsDoc
import com.example.data.NotificationSettings
import com.example.data.PaymentInfo
import com.example.data.SessionRole
import com.example.data.YearlyLedgerSummary
import com.example.ui.components.AccessRequestsManagementDialog
import com.example.ui.components.AppVersionCard
import com.example.ui.components.DeleteAccountConfirmDialog
import com.example.ui.components.EditAppUpdateDialog
import com.example.ui.components.EditPaymentInfoDialog
import com.example.ui.components.HouseRegistrationsDirectoryDialog
import com.example.ui.components.MonthlyCashflowBarChart
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.TreasuryDonutChartCard
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900
import com.example.ui.theme.JagoGoldDark
import com.example.ui.theme.JagoGoldSoft
import com.example.ui.theme.JagoPurple
import com.example.ui.theme.JagoPurpleSoft
import com.example.ui.theme.JagoSky
import com.example.ui.theme.JagoSkySoft
import com.example.ui.theme.ThemeMode
import com.example.util.AccessRequestNotifier
import com.example.util.ContactLauncher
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
  notificationSettings: NotificationSettings = NotificationSettings(),
  openApprovalsTrigger: Int = 0,
  onSaveNotificationSettings: (enabled: Boolean, topic: String, onDone: (Result<Unit>) -> Unit) -> Unit = { _, _, cb -> cb(Result.success(Unit)) },
  onTestNtfyNotification: (topic: String, onDone: (Result<Unit>) -> Unit) -> Unit = { _, cb -> cb(Result.success(Unit)) },
  onDeleteAccount: (onDone: (Result<Unit>) -> Unit) -> Unit = { it(Result.success(Unit)) },
  allRegistrations: List<HouseRegistration> = emptyList(),
  onSaveHouseRegistration: (
    docId: String?,
    email: String,
    houseId: String,
    residentName: String,
    status: String,
    note: String,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit = { _, _, _, _, _, _, cb -> cb(Result.success(Unit)) },
  onDeleteHouseRegistration: (HouseRegistration, onDone: (Result<Unit>) -> Unit) -> Unit = { _, cb -> cb(Result.success(Unit)) },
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
  var showRegistrationsDialog by remember { mutableStateOf(false) }
  var showAccessNotifDialog by remember { mutableStateOf(false) }
  var showPrivacyDialog by remember { mutableStateOf(false) }
  var showDeleteAccountDialog by remember { mutableStateOf(false) }
  var bgCheckEnabled by remember { mutableStateOf(AccessRequestNotifier.isBgCheckEnabled(context)) }

  LaunchedEffect(openApprovalsTrigger, isBendahara) {
    if (openApprovalsTrigger > 0 && isBendahara) {
      showAccessApprovalDialog = true
    }
  }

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
  val paymentInfo = remember(ledgerConfig) { ledgerConfig.parsedPaymentInfo() }
  val totalRegisteredAccounts =
    remember(allRegistrations, ledgerConfig) {
      val existingUids = allRegistrations.map { it.userId.ifBlank { it.docId } }.toSet()
      val legacyExtras =
        ledgerConfig.houseOwnerUids.values.count { uid -> uid.isNotBlank() && uid !in existingUids }
      allRegistrations.size + legacyExtras
    }
  val activeRegisteredAccounts =
    remember(allRegistrations, ledgerConfig) {
      val existingUids = allRegistrations.map { it.userId.ifBlank { it.docId } }.toSet()
      val legacyExtras =
        ledgerConfig.houseOwnerUids.values.count { uid -> uid.isNotBlank() && uid !in existingUids }
      allRegistrations.count { it.isActive } + legacyExtras
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("reports_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Segmented switcher: Laporan Kas vs Panel & Pengaturan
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
          label = { Text(if (isBendahara) "Panel & Pengaturan" else "Akun & Pengaturan") },
          modifier = Modifier.weight(1f).testTag("subtab_pengaturan_chip"),
        )
      }
    }

    if (activeSubTab == 0) {
      // Xero-inspired Financial Statement Card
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
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = "Laporan Posisi Kas",
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Periode $monthName $selectedYear · ${monthDoc.parsedTransactions().size} mutasi",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Surface(color = Emerald100, shape = RoundedCornerShape(50)) {
                Text(
                  text = "Tersinkron",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = Emerald900,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
              text = "REKONSILIASI TAHUNAN ($selectedYear)",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReportMetricRow("Saldo Awal Tahun ($selectedYear)", yearSummary.openingBalance)
            ReportMetricRow("(+) Total Iuran Wajib", yearSummary.totalDuesIncome, Emerald600)
            ReportMetricRow("(+) Total Pemasukan Lain", yearSummary.totalOtherIncome, Emerald600)
            ReportMetricRow("(-) Total Pengeluaran", yearSummary.totalExpense, Coral600)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ReportMetricRow("Saldo Kas Terkini", yearSummary.currentBalance, MaterialTheme.colorScheme.primary)

            Spacer(Modifier.height(2.dp))
            Text(
              text = "RINGKASAN BULAN ${monthName.uppercase()}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReportMetricRow("Pemasukan ($monthName)", monthIncome, Emerald600)
            ReportMetricRow("Pengeluaran ($monthName)", monthExpense, Coral600)
            val monthNet = monthIncome - monthExpense
            ReportMetricRow(
              "Arus Kas Bersih ($monthName)",
              monthNet,
              if (monthNet >= 0L) Emerald600 else Coral600,
            )
            ReportMetricRow(
              "Kepatuhan Iuran ($monthName)",
              paidCount.toLong(),
              suffix = " / 21 Rumah",
              formatAsMoney = false,
            )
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
              text = "Distribusi & Ekspor Laporan",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Kirim rekap ke WhatsApp warga atau unduh dokumen PDF resmi lengkap dengan tanda tangan Bendahara.",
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
      // Xero-inspired Treasurer Administration Console (shown prominently to Bendahara)
      if (isBendahara) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                .testTag("xero_treasurer_console"),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Surface(
                    color = JagoSkySoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.AdminPanelSettings,
                      contentDescription = null,
                      tint = JagoSky,
                      modifier = Modifier.padding(8.dp),
                    )
                  }
                  Column {
                    Text(
                      text = "Panel Administrasi Bendahara",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = "Kontrol buku kas, akses warga & rekening",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              // Xero "Hal yang Perlu Ditinjau" Action Queue Strip
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                XeroQueueTile(
                  title = "Email Warga",
                  value = "$activeRegisteredAccounts Aktif",
                  highlightBg = JagoGoldSoft,
                  highlightFg = JagoGoldDark,
                  onClick = { showRegistrationsDialog = true },
                  modifier = Modifier.weight(1f),
                )
                XeroQueueTile(
                  title = "Tagihan $monthName",
                  value = "${21 - paidCount} Belum",
                  highlightBg = if (paidCount < 21) Coral600.copy(alpha = 0.12f) else Emerald100,
                  highlightFg = if (paidCount < 21) Coral600 else Emerald900,
                  onClick = {
                    ContactLauncher.shareUnpaidSummaryToWhatsApp(
                      context = context,
                      ledger = ledgerConfig,
                      summary = yearSummary,
                      month = selectedMonth,
                    )
                  },
                  modifier = Modifier.weight(1f),
                )
                XeroQueueTile(
                  title = "QRIS & Bank",
                  value = if (paymentInfo.isConfigured) "Aktif" else "Atur",
                  highlightBg = if (paymentInfo.isConfigured) Emerald100 else JagoGoldSoft,
                  highlightFg = if (paymentInfo.isConfigured) Emerald900 else JagoGoldDark,
                  onClick = { showPaymentInfoDialog = true },
                  modifier = Modifier.weight(1f),
                )
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              // Group 1: Operasional & Warga
              Text(
                text = "OPERASIONAL & WARGA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                XeroAdminRowTile(
                  icon = Icons.Default.VerifiedUser,
                  iconBg = JagoGoldSoft,
                  iconTint = JagoGoldDark,
                  title = "Daftar Email & Rumah Terdaftar",
                  subtitle =
                    if (totalRegisteredAccounts == 0) "Belum ada warga terdaftar · ketuk untuk tambah/kelola"
                    else "$activeRegisteredAccounts aktif dari $totalRegisteredAccounts email · edit rumah, blokir, atau hapus",
                  badgeText = if (totalRegisteredAccounts > 0) "$totalRegisteredAccounts" else null,
                  onClick = { showRegistrationsDialog = true },
                  testTag = "manage_registered_emails_button",
                )
                if (pendingAccessRequests.isNotEmpty()) {
                  XeroAdminRowTile(
                    icon = Icons.Default.VerifiedUser,
                    iconBg = JagoGoldSoft,
                    iconTint = JagoGoldDark,
                    title = "Antrian Pengajuan Lama",
                    subtitle = "${pendingAccessRequests.size} pengajuan lama menunggu diproses",
                    badgeText = "${pendingAccessRequests.size}",
                    onClick = { showAccessApprovalDialog = true },
                    testTag = "manage_access_requests_button",
                  )
                }
                XeroAdminRowTile(
                  icon = Icons.Default.NotificationsActive,
                  iconBg = Emerald100,
                  iconTint = Emerald900,
                  title = "Notifikasi Warga Masuk (ntfy & HP)",
                  subtitle =
                    buildString {
                      append(
                        if (notificationSettings.ntfyEnabled && notificationSettings.ntfyTopic.isNotBlank()) {
                          "ntfy instan aktif"
                        } else {
                          "ntfy instan belum aktif"
                        }
                      )
                      append(" · ")
                      append(if (bgCheckEnabled) "Cek HP aktif" else "Cek HP nonaktif")
                    },
                  onClick = { showAccessNotifDialog = true },
                  testTag = "manage_access_notif_button",
                )
                XeroAdminRowTile(
                  icon = Icons.Default.AccountBalance,
                  iconBg = Emerald100,
                  iconTint = Emerald900,
                  title = "Atur Rekening & QRIS Iuran",
                  subtitle =
                    if (paymentInfo.bankName.isNotBlank()) "${paymentInfo.bankName} · ${paymentInfo.accountNumber}"
                    else if (paymentInfo.hasQris) "QRIS Blok D1 aktif"
                    else "Tambahkan rekening bank / gambar QRIS",
                  onClick = { showPaymentInfoDialog = true },
                  testTag = "manage_payment_info_button",
                )
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              // Group 2: Buku Besar & Tarif
              Text(
                text = "BUKU BESAR & TARIF",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                XeroAdminRowTile(
                  icon = Icons.Default.Payments,
                  iconBg = JagoSkySoft,
                  iconTint = JagoSky,
                  title = "Tarif Iuran Bulanan",
                  subtitle = "Saat ini ${CurrencyFormat.formatRupiah(ledgerConfig.monthlyFee)}/bulan per rumah",
                  onClick = { showMonthlyFeeDialog = true },
                  testTag = "edit_monthly_fee_button",
                )
                XeroAdminRowTile(
                  icon = Icons.Default.AccountBalanceWallet,
                  iconBg = Emerald100,
                  iconTint = Emerald900,
                  title = "Saldo Awal $selectedYear & Tarik Tahun Lalu",
                  subtitle = "Saldo awal: ${CurrencyFormat.formatRupiah(yearSummary.openingBalance)}",
                  onClick = { showOpeningBalanceDialog = true },
                  testTag = "edit_opening_balance_button",
                )
                XeroAdminRowTile(
                  icon = Icons.Default.CloudDownload,
                  iconBg = JagoPurpleSoft,
                  iconTint = JagoPurple,
                  title = "Migrasi Data dari Spreadsheet",
                  subtitle = "Impor rekap CSV, Excel, atau Apps Script",
                  onClick = onOpenSpreadsheetMigration,
                  testTag = "spreadsheet_import_button",
                )
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              // Group 3: Tata Kelola & Keamanan
              Text(
                text = "TATA KELOLA & KEAMANAN",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                XeroAdminRowTile(
                  icon = Icons.Default.SupervisorAccount,
                  iconBg = JagoPurpleSoft,
                  iconTint = JagoPurple,
                  title = "Bendahara Cadangan & Nama TTD PDF",
                  subtitle = "TTD: ${ledgerConfig.treasurerName} · ${ledgerConfig.backupTreasurerEmails.size} email cadangan",
                  onClick = { showTreasurerMgmtDialog = true },
                  testTag = "manage_treasurer_button",
                )
                XeroAdminRowTile(
                  icon = Icons.Default.Key,
                  iconBg = MaterialTheme.colorScheme.surfaceVariant,
                  iconTint = MaterialTheme.colorScheme.onSurface,
                  title = "Ubah PIN Bendahara",
                  subtitle = if (ledgerConfig.pinConfigured) "PIN 6 digit aktif" else "Atur PIN 6 digit baru",
                  onClick = { showPinDialog = true },
                  testTag = "change_pin_button",
                )
              }
            }
          }
        }
      }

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

      // Pengingat Jatuh Tempo Iuran Bulanan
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

      // Akun & Privasi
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
                    text = "Rumah ${sessionRole.houseId} terdaftar dengan akun Google ini. Hubungi Bendahara jika pindah rumah atau ganti akses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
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

  if (showRegistrationsDialog && isBendahara) {
    HouseRegistrationsDirectoryDialog(
      registrations = allRegistrations,
      ledgerConfig = ledgerConfig,
      isMutating = isMutating,
      onSaveRegistration = onSaveHouseRegistration,
      onDeleteRegistration = onDeleteHouseRegistration,
      onDismiss = { showRegistrationsDialog = false },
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

  if (showAccessNotifDialog && isBendahara) {
    AccessNotificationSettingsDialog(
      initialBgCheckEnabled = bgCheckEnabled,
      initialSettings = notificationSettings,
      isMutating = isMutating,
      onBgCheckChanged = { enabled -> bgCheckEnabled = enabled },
      onSaveNtfy = { enabled, topic, onDone ->
        onSaveNotificationSettings(enabled, topic) { res ->
          if (res.isSuccess) showAccessNotifDialog = false
          onDone(res)
        }
      },
      onTestNtfy = onTestNtfyNotification,
      onDismiss = { showAccessNotifDialog = false },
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
private fun XeroQueueTile(
  title: String,
  value: String,
  highlightBg: Color,
  highlightFg: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = highlightBg,
    shape = RoundedCornerShape(14.dp),
    modifier = modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = highlightFg.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = value,
        style = BankingNumberStyle.copy(fontSize = 13.sp),
        color = highlightFg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun XeroAdminRowTile(
  icon: ImageVector,
  iconBg: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  badgeText: String? = null,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = iconBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.size(36.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(19.dp),
          )
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (badgeText != null) {
        Surface(color = JagoGoldSoft, shape = RoundedCornerShape(50)) {
          Text(
            text = badgeText,
            style = BankingNumberStyle.copy(fontSize = 11.sp),
            color = JagoGoldDark,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun ReportMetricRow(
  label: String,
  value: Long,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessNotificationSettingsDialog(
  initialBgCheckEnabled: Boolean,
  initialSettings: NotificationSettings,
  isMutating: Boolean,
  onBgCheckChanged: (Boolean) -> Unit,
  onSaveNtfy: (enabled: Boolean, topic: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onTestNtfy: (topic: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var bgEnabled by remember { mutableStateOf(initialBgCheckEnabled) }
  var ntfyEnabled by remember { mutableStateOf(initialSettings.ntfyEnabled) }
  var ntfyTopic by remember {
    mutableStateOf(
      initialSettings.ntfyTopic.ifBlank { AccessRequestNotifier.generateDefaultTopic() }
    )
  }
  var err by remember { mutableStateOf<String?>(null) }

  val notifPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        AccessRequestNotifier.setBgCheckEnabled(context, true)
        bgEnabled = true
        onBgCheckChanged(true)
        Toast.makeText(
          context,
          "Notifikasi otomatis HP aktif (tiap ~15 menit).",
          Toast.LENGTH_SHORT,
        ).show()
      } else {
        bgEnabled = false
        AccessRequestNotifier.setBgCheckEnabled(context, false)
        onBgCheckChanged(false)
        Toast.makeText(
          context,
          "Izin notifikasi ditolak di pengaturan HP.",
          Toast.LENGTH_LONG,
        ).show()
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Notifikasi Warga Masuk") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Opsi 3: Notifikasi Lokal & Cek Latar Belakang HP Android
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "Cek Otomatis HP Android",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Cek notifikasi warga tiap ~15 menit walau aplikasi ditutup (gratis tanpa layanan tambahan).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = bgEnabled,
              onCheckedChange = { checked ->
                if (!checked) {
                  AccessRequestNotifier.setBgCheckEnabled(context, false)
                  bgEnabled = false
                  onBgCheckChanged(false)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                  notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  AccessRequestNotifier.setBgCheckEnabled(context, true)
                  bgEnabled = true
                  onBgCheckChanged(true)
                }
              },
              modifier = Modifier.testTag("access_bg_check_switch"),
            )
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Opsi 1: Notifikasi Instan via ntfy (1-2 detik)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = "Notifikasi Instan (ntfy · 1–2 Detik)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Kirim push langsung ke aplikasi ntfy di HP Bendahara tepat saat ada warga mendaftarkan rumah.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = ntfyEnabled,
            onCheckedChange = {
              ntfyEnabled = it
              err = null
            },
            modifier = Modifier.testTag("ntfy_enabled_switch"),
          )
        }

        OutlinedTextField(
          value = ntfyTopic,
          onValueChange = {
            ntfyTopic = it.take(64)
            err = null
          },
          label = { Text("Nama Topik Rahasia ntfy") },
          placeholder = { Text("misal: kas-blok-d1-rahasia123") },
          supportingText = {
            Text("8–64 karakter (huruf, angka, '-' atau '_'). Jangan bagikan nama topik ke warga.")
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ntfy_topic_input"),
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedButton(
            onClick = {
              ntfyTopic = AccessRequestNotifier.generateDefaultTopic()
              err = null
            },
          ) {
            Text("Buat Acak")
          }
          OutlinedButton(
            onClick = {
              val clean = AccessRequestNotifier.normalizeNtfyTopic(ntfyTopic)
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cm.setPrimaryClip(ClipData.newPlainText("Topik ntfy", clean))
              Toast.makeText(context, "Topik ntfy disalin.", Toast.LENGTH_SHORT).show()
            },
          ) {
            Text("Salin Topik")
          }
          OutlinedButton(
            onClick = {
              val clean = AccessRequestNotifier.normalizeNtfyTopic(ntfyTopic)
              if (!AccessRequestNotifier.isValidNtfyTopic(clean)) {
                err = "Isi nama topik valid (8–64 karakter) terlebih dahulu."
              } else {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ntfy.sh/$clean"))
                context.startActivity(intent)
              }
            },
          ) {
            Text("Buka ntfy.sh")
          }
          OutlinedButton(
            enabled = !isMutating,
            onClick = {
              err = null
              onTestNtfy(ntfyTopic) { res ->
                res.onFailure { err = it.localizedMessage ?: "Gagal menguji notifikasi." }
              }
            },
          ) {
            Text("Uji Kirim")
          }
        }

        Surface(
          color = JagoSkySoft.copy(alpha = 0.6f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Cara aktifkan di HP Bendahara:\n1. Pasang aplikasi \"ntfy\" (Play Store / App Store) atau buka ntfy.sh.\n2. Tekan '+' (Subscribe) dan tempel Nama Topik di atas.\n3. Aktifkan sakelar ntfy lalu tekan Simpan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(10.dp),
          )
        }

        if (err != null) {
          Text(
            text = err!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !isMutating,
        onClick = {
          err = null
          onSaveNtfy(ntfyEnabled, ntfyTopic) { res ->
            res.onFailure { err = it.localizedMessage ?: "Gagal menyimpan pengaturan." }
          }
        },
        modifier = Modifier.testTag("save_access_notif_button"),
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Tutup") }
    },
  )
}

