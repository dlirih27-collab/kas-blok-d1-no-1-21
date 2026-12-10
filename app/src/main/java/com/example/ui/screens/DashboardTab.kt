package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccessRequest
import com.example.data.AppUpdateInfo
import com.example.data.BlockAnnouncement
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
import com.example.ui.components.CombinedAnalyticsCard
import com.example.ui.components.EditPaymentInfoDialog
import com.example.ui.components.MonarchSummaryWidgetsRow
import com.example.ui.components.PaymentInfoCard
import com.example.ui.components.PendingAccessRequestsBannerCard
import com.example.ui.components.QrisPreviewDialog
import com.example.ui.components.QuickActionItem
import com.example.ui.components.QuickActionsRow
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900
import com.example.ui.theme.JagoGoldDark
import com.example.ui.theme.JagoGoldSoft
import com.example.ui.theme.JagoPurple
import com.example.ui.theme.JagoPurpleSoft
import com.example.ui.theme.JagoSky
import com.example.ui.theme.JagoSkySoft
import com.example.util.ContactLauncher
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
  balanceHidden: Boolean = false,
  onToggleBalanceVisibility: () -> Unit = {},
  onMonthChange: (Int) -> Unit,
  onShareClick: () -> Unit,
  onSwitchRoleClick: () -> Unit,
  onNavigateToDues: () -> Unit,
  onNavigateToTransactions: () -> Unit,
  onQuickAddTransaction: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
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
  val context = LocalContext.current
  val monthIncome = yearSummary.monthlyIncome[selectedMonth.toString()] ?: 0L
  val monthExpense = yearSummary.monthlyExpense[selectedMonth.toString()] ?: 0L
  val paidCount = yearSummary.paidHousesCountForMonth(selectedMonth)
  val recentTxs = monthDoc.parsedTransactions().take(5)
  val isBendahara = sessionRole is SessionRole.Bendahara
  val paymentInfo = remember(ledgerConfig) { ledgerConfig.parsedPaymentInfo() }
  val monthNameFull = BlokD1Directory.monthNamesFull[(selectedMonth - 1).coerceIn(0, 11)]

  var showQrisPreview by remember { mutableStateOf(false) }
  var showEditPaymentDialog by remember { mutableStateOf(false) }
  var showAccessApprovalDialog by remember { mutableStateOf(false) }

  val sendPaymentConfirmationWa: () -> Unit = {
    val wargaRole = sessionRole as? SessionRole.Warga
    ContactLauncher.sendPaymentConfirmation(
      context = context,
      treasurerName = ledgerConfig.treasurerName,
      houseId = wargaRole?.houseId,
      residentName = wargaRole?.residentName,
      monthName = monthNameFull,
      year = selectedYear,
      monthlyFee = ledgerConfig.monthlyFee,
    )
  }

  // Bank Jago Pocket-colored Quick Actions
  val quickActions =
    if (isBendahara) {
      listOf(
        QuickActionItem(
          label = "Catat Kas",
          icon = Icons.Default.AddCircle,
          containerColor = JagoGoldSoft,
          contentColor = JagoGoldDark,
          testTag = "quick_action_add_tx",
          onClick = onQuickAddTransaction,
        ),
        QuickActionItem(
          label = "Tandai Iuran",
          icon = Icons.Default.FactCheck,
          containerColor = Emerald100,
          contentColor = Emerald900,
          testTag = "quick_action_dues",
          onClick = onNavigateToDues,
        ),
        QuickActionItem(
          label = "Bagikan WA",
          icon = Icons.Default.Share,
          containerColor = JagoSkySoft,
          contentColor = JagoSky,
          testTag = "quick_action_share",
          onClick = onShareClick,
        ),
        QuickActionItem(
          label = "Panel Admin",
          icon = Icons.Default.Settings,
          containerColor = JagoPurpleSoft,
          contentColor = JagoPurple,
          testTag = "quick_action_settings",
          onClick = onOpenSettings,
        ),
      )
    } else {
      listOf(
        QuickActionItem(
          label = if (paymentInfo.hasQris) "Bayar QRIS" else "Rekening",
          icon = Icons.Default.QrCode2,
          containerColor = JagoGoldSoft,
          contentColor = JagoGoldDark,
          testTag = "quick_action_qris",
          onClick = { showQrisPreview = true },
        ),
        QuickActionItem(
          label = "Konfirmasi",
          icon = Icons.AutoMirrored.Filled.Chat,
          containerColor = Emerald100,
          contentColor = Emerald900,
          testTag = "quick_action_confirm_wa",
          onClick = sendPaymentConfirmationWa,
        ),
        QuickActionItem(
          label = "21 Rumah",
          icon = Icons.Default.GridView,
          containerColor = JagoPurpleSoft,
          contentColor = JagoPurple,
          testTag = "quick_action_dues_grid",
          onClick = onNavigateToDues,
        ),
        QuickActionItem(
          label = "Mutasi",
          icon = Icons.AutoMirrored.Filled.ReceiptLong,
          containerColor = JagoSkySoft,
          contentColor = JagoSky,
          testTag = "quick_action_transactions",
          onClick = onNavigateToTransactions,
        ),
      )
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("dashboard_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 1. Bank Jago Hero Kantong Card
    item {
      BankingHeroBalanceCard(
        balance = yearSummary.currentBalance,
        monthIncome = monthIncome,
        monthExpense = monthExpense,
        paidHousesCount = paidCount,
        monthlyFee = ledgerConfig.monthlyFee,
        selectedMonth = selectedMonth,
        selectedYear = selectedYear,
        sessionRole = sessionRole,
        canSwitchRole = canSwitchRole,
        balanceHidden = balanceHidden,
        onToggleBalanceVisibility = onToggleBalanceVisibility,
        onShareClick = onShareClick,
        onSwitchRoleClick = onSwitchRoleClick,
      )
    }

    // 2. Quick Actions Bar
    item {
      QuickActionsRow(actions = quickActions)
    }

    // 3. Monarch Money 2-Column KPI Widgets (Target Iuran + Arus Kas Bersih)
    item {
      MonarchSummaryWidgetsRow(
        paidCount = paidCount,
        monthlyFee = ledgerConfig.monthlyFee,
        monthIncome = monthIncome,
        monthExpense = monthExpense,
        selectedMonth = selectedMonth,
        balanceHidden = balanceHidden,
        onDuesWidgetClick = onNavigateToDues,
        onCashflowWidgetClick = onNavigateToTransactions,
      )
    }

    // 4. Urgent / Action Needed Widgets (App Update, Migration, Approvals)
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

    // 5. Monarch "Your Standing" Widget for Warga
    if (sessionRole is SessionRole.Warga) {
      item {
        val paidThisMonth = yearSummary.isHousePaid(sessionRole.houseId, selectedMonth)
        val paidMonthsCount = yearSummary.paidMonthsForHouse(sessionRole.houseId).size
        val myPhone = ledgerConfig.phoneFor(sessionRole.houseId)
        val borderTint = if (paidThisMonth) Emerald600.copy(alpha = 0.35f) else Amber600.copy(alpha = 0.5f)
        val badgeColor = if (paidThisMonth) Emerald100 else JagoGoldSoft
        val badgeTextColor = if (paidThisMonth) Emerald900 else JagoGoldDark

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.2.dp, borderTint, RoundedCornerShape(18.dp))
              .testTag("warga_personal_status_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                color = badgeColor,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  imageVector = if (paidThisMonth) Icons.Default.CheckCircle else Icons.Default.Schedule,
                  contentDescription = null,
                  tint = badgeTextColor,
                  modifier = Modifier.padding(10.dp),
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "Rumah ${sessionRole.houseId} · ${sessionRole.residentName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  Surface(color = badgeColor, shape = RoundedCornerShape(50)) {
                    Text(
                      text = if (paidThisMonth) "LUNAS" else "BELUM",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = badgeTextColor,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                  }
                }
                Text(
                  text =
                    if (paidThisMonth) {
                      "Iuran $monthNameFull $selectedYear lunas · $paidMonthsCount/12 bulan tahun ini"
                    } else {
                      "Iuran $monthNameFull $selectedYear sebesar ${CurrencyFormat.formatRupiah(ledgerConfig.monthlyFee)}"
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (!paidThisMonth && paymentInfo.isConfigured) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { showQrisPreview = true },
                  colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Bayar Sekarang")
                }
                OutlinedButton(
                  onClick = sendPaymentConfirmationWa,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Konfirmasi WA")
                }
              }
            }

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

    // 6. Monarch Community Announcements Widget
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

    // 7. Bank Jago Charts inside Monarch Widget Frame
    item {
      CombinedAnalyticsCard(
        monthlyIncome = yearSummary.monthlyIncome,
        monthlyExpense = yearSummary.monthlyExpense,
        selectedMonth = selectedMonth,
        totalDuesIncome = yearSummary.totalDuesIncome,
        totalOtherIncome = yearSummary.totalOtherIncome,
        categoryExpenses = yearSummary.categoryExpenses,
        onMonthTapped = onMonthChange,
      )
    }

    // 8. Rekening & QRIS Widget
    item {
      PaymentInfoCard(
        paymentInfo = paymentInfo,
        monthlyFee = ledgerConfig.monthlyFee,
        isBendahara = isBendahara,
        onShowQrisClick = { showQrisPreview = true },
        onEditPaymentInfoClick = { showEditPaymentDialog = true },
        onConfirmPaymentClick = if (!isBendahara) sendPaymentConfirmationWa else null,
      )
    }

    // 9. Splitwise Recent Activity Widget
    item {
      SectionHeaderRow(
        title = "Aktivitas ${BlokD1Directory.monthNamesShort[(selectedMonth - 1).coerceIn(0, 11)]} $selectedYear",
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
              if (isBendahara) "Belum ada mutasi pada bulan ini. Ketuk Catat Kas di atas untuk mulai mencatat."
              else "Belum ada aktivitas transaksi pada bulan $monthNameFull $selectedYear.",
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
      onConfirmPaymentClick = if (!isBendahara) sendPaymentConfirmationWa else null,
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
