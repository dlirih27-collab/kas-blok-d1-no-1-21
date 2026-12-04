package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccessRequest
import com.example.data.BlockAnnouncement
import com.example.data.AppUpdateInfo
import com.example.data.BlokD1Directory
import com.example.data.CashTransaction
import com.example.data.LedgerConfig
import com.example.data.MonthlyTransactionsDoc
import com.example.data.PaymentInfo
import com.example.data.SessionRole
import com.example.data.YearlyLedgerSummary
import com.example.ui.components.AccessRequestsManagementDialog
import com.example.ui.components.AnnouncementsSection
import com.example.ui.components.AppUpdateBannerCard
import com.example.ui.components.BankingHeroBalanceCard
import com.example.ui.components.BundledMigrationBannerCard
import com.example.ui.components.EditPaymentInfoDialog
import com.example.ui.components.MonthYearSelectorBar
import com.example.ui.components.MonthlyCashflowBarChart
import com.example.ui.components.PaymentInfoCard
import com.example.ui.components.PendingAccessRequestsBannerCard
import com.example.ui.components.QrisPreviewDialog
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.TransactionItemCard
import com.example.ui.components.TreasuryDonutChartCard
import com.example.ui.theme.Amber600
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Emerald600
import com.example.util.CurrencyFormat

@Composable
fun DashboardTab(
  ledgerConfig: LedgerConfig,
  yearSummary: YearlyLedgerSummary,
  monthDoc: MonthlyTransactionsDoc,
  announcements: List<BlockAnnouncement>,
  pendingAccessRequests: List<AccessRequest>,
  qrisBase64: String?,
  selectedYear: Int,
  selectedMonth: Int,
  sessionRole: SessionRole,
  canSwitchRole: Boolean,
  isMutating: Boolean,
  onYearChange: (Int) -> Unit,
  onMonthChange: (Int) -> Unit,
  onShareClick: () -> Unit,
  onSwitchRoleClick: () -> Unit,
  onNavigateToDues: () -> Unit,
  onNavigateToTransactions: () -> Unit,
  onTransactionClick: (CashTransaction) -> Unit,
  onSavePaymentInfo: (PaymentInfo, newQrisBase64: String?, removeQris: Boolean, onDone: (Result<Unit>) -> Unit) -> Unit,
  onSaveAnnouncement: (
    id: String?,
    title: String,
    body: String,
    category: String,
    pinned: Boolean,
    authorName: String,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onDeleteAnnouncement: (String) -> Unit,
  onApproveAccessRequest: (
    request: AccessRequest,
    targetHouseId: String,
    useRequesterName: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onRejectAccessRequest: (request: AccessRequest, reason: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  updateBannerDismissed: Boolean,
  onDismissUpdateBanner: () -> Unit,
  effectiveAppUpdate: AppUpdateInfo = ledgerConfig.parsedAppUpdate(),
  remoteCiBuildNumber: Int = 0,
  hasBundledMigration: Boolean,
  onOpenBundledMigration: () -> Unit,
) {
  val monthIncome = yearSummary.monthlyIncome[selectedMonth.toString()] ?: 0L
  val monthExpense = yearSummary.monthlyExpense[selectedMonth.toString()] ?: 0L
  val paidCount = yearSummary.paidHousesCountForMonth(selectedMonth)
  val recentTxs = monthDoc.parsedTransactions().take(5)
  val isBendahara = sessionRole is SessionRole.Bendahara
  val paymentInfo = remember(ledgerConfig) { ledgerConfig.parsedPaymentInfo() }

  var showQrisPreview by remember { mutableStateOf(false) }
  var showEditPaymentDialog by remember { mutableStateOf(false) }
  var showAccessApprovalDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("dashboard_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      BankingHeroBalanceCard(
        balance = yearSummary.currentBalance,
        monthIncome = monthIncome,
        monthExpense = monthExpense,
        monthlyFee = ledgerConfig.monthlyFee,
        selectedMonth = selectedMonth,
        selectedYear = selectedYear,
        sessionRole = sessionRole,
        canSwitchRole = canSwitchRole,
        onShareClick = onShareClick,
        onSwitchRoleClick = onSwitchRoleClick,
      )
    }

    item {
      AppUpdateBannerCard(
        appUpdate = effectiveAppUpdate,
        remoteCiBuildNumber = remoteCiBuildNumber,
        visible = !updateBannerDismissed,
        onDismissForSession = onDismissUpdateBanner,
      )
    }

    if (isBendahara &&
      hasBundledMigration &&
      yearSummary.totalIncome == 0L &&
      yearSummary.totalExpense == 0L
    ) {
      item {
        BundledMigrationBannerCard(
          onOpenBundledMigration = onOpenBundledMigration,
        )
      }
    }

    if (isBendahara && pendingAccessRequests.isNotEmpty()) {
      item {
        PendingAccessRequestsBannerCard(
          pendingRequests = pendingAccessRequests,
          onOpenApprovalDialog = { showAccessApprovalDialog = true },
        )
      }
    }

    if (sessionRole is SessionRole.Warga) {
      item {
        val paidThisMonth = yearSummary.isHousePaid(sessionRole.houseId, selectedMonth)
        val paidMonthsCount = yearSummary.paidMonthsForHouse(sessionRole.houseId).size
        val monthName = BlokD1Directory.monthNamesFull[selectedMonth - 1]
        val myPhone = ledgerConfig.phoneFor(sessionRole.houseId)
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
              .testTag("warga_personal_status_card"),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = if (paidThisMonth) Icons.Default.CheckCircle else Icons.Default.Schedule,
              contentDescription = null,
              tint = if (paidThisMonth) Emerald600 else Amber600,
              modifier = Modifier.size(30.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Status Rumah ${sessionRole.houseId} (${sessionRole.residentName})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (paidThisMonth) "Iuran $monthName $selectedYear sudah Lunas · $paidMonthsCount/12 bulan tahun ini"
                  else "Iuran $monthName $selectedYear Belum Bayar (${CurrencyFormat.formatRupiah(ledgerConfig.monthlyFee)})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (myPhone.isBlank()) {
                TextButton(
                  onClick = onNavigateToDues,
                  contentPadding = PaddingValues(0.dp),
                ) {
                  Text("Lengkapi No. HP rumah Anda →", style = MaterialTheme.typography.labelMedium)
                }
              }
            }
          }
        }
      }
    }

    // Papan Pengumuman Warga Blok D1
    item {
      AnnouncementsSection(
        announcements = announcements,
        isBendahara = isBendahara,
        isMutating = isMutating,
        treasurerName = ledgerConfig.treasurerName,
        onSaveAnnouncement = onSaveAnnouncement,
        onDeleteAnnouncement = onDeleteAnnouncement,
      )
    }

    // Info Rekening & QRIS Pembayaran Iuran
    item {
      PaymentInfoCard(
        paymentInfo = paymentInfo,
        monthlyFee = ledgerConfig.monthlyFee,
        isBendahara = isBendahara,
        onShowQrisClick = { showQrisPreview = true },
        onEditPaymentInfoClick = { showEditPaymentDialog = true },
      )
    }

    item {
      MonthYearSelectorBar(
        selectedYear = selectedYear,
        selectedMonth = selectedMonth,
        onYearChange = onYearChange,
        onMonthSelect = onMonthChange,
      )
    }

    // Collection quick progress card
    item {
      val collected = paidCount * ledgerConfig.monthlyFee
      val target = 21L * ledgerConfig.monthlyFee
      val progress = (paidCount / 21f).coerceIn(0f, 1f)
      Card(
        onClick = onNavigateToDues,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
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
            Text(
              text = "Kolektabilitas Iuran ${BlokD1Directory.monthNamesFull[selectedMonth - 1]}",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(50),
            ) {
              Text(
                text = "$paidCount / 21 Lunas",
                style = BankingNumberStyle.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
            color = Emerald600,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Terkumpul: ${CurrencyFormat.formatRupiah(collected)}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Target: ${CurrencyFormat.formatRupiah(target)}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Grafik Batang (Monthly Bar Chart)
    item {
      MonthlyCashflowBarChart(
        monthlyIncome = yearSummary.monthlyIncome,
        monthlyExpense = yearSummary.monthlyExpense,
        selectedMonth = selectedMonth,
        onMonthTapped = onMonthChange,
      )
    }

    // Grafik Bulat (Donut Chart)
    item {
      TreasuryDonutChartCard(
        totalDuesIncome = yearSummary.totalDuesIncome,
        totalOtherIncome = yearSummary.totalOtherIncome,
        categoryExpenses = yearSummary.categoryExpenses,
      )
    }

    item {
      SectionHeaderRow(
        title = "Mutasi ${BlokD1Directory.monthNamesShort[selectedMonth - 1]} $selectedYear",
        actionLabel = "Lihat Semua",
        onActionClick = onNavigateToTransactions,
      )
    }

    if (recentTxs.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
          Text(
            text =
              if (isBendahara) "Belum ada mutasi pada bulan ini. Buka tab Iuran atau Mutasi untuk mulai mencatat."
              else "Belum ada catatan transaksi pada bulan ${BlokD1Directory.monthNamesFull[selectedMonth - 1]} $selectedYear.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(recentTxs, key = { it.txId }) { tx ->
        TransactionItemCard(
          tx = tx,
          canEdit = isBendahara,
          onClick = { onTransactionClick(tx) },
        )
      }
    }
  }

  if (showQrisPreview) {
    QrisPreviewDialog(
      paymentInfo = paymentInfo,
      qrisBase64 = qrisBase64,
      monthlyFee = ledgerConfig.monthlyFee,
      onDismiss = { showQrisPreview = false },
    )
  }

  if (showEditPaymentDialog && isBendahara) {
    EditPaymentInfoDialog(
      initialInfo = paymentInfo,
      currentQrisBase64 = qrisBase64,
      isMutating = isMutating,
      onSave = onSavePaymentInfo,
      onDismiss = { showEditPaymentDialog = false },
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
}
