package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.auth.signOutGoogle
import com.example.data.GithubReleaseChecker
import com.example.data.MonthlyTransactionsDoc
import com.example.data.SessionRole
import com.example.data.UiState
import com.example.data.YearlyLedgerSummary
import com.example.ui.components.CompactAppHeader
import com.example.ui.components.PeriodPickerBottomSheet
import com.example.ui.components.SpreadsheetMigrationDialog
import com.example.ui.theme.ThemeMode
import com.example.util.AccessRequestNotifier
import com.example.util.ReportGenerator
import com.example.viewmodel.TreasuryViewModel
import kotlinx.coroutines.launch

private data class BankingNavItem(
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val navItems =
  listOf(
    BankingNavItem(R.string.tab_summary, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_summary"),
    BankingNavItem(R.string.tab_dues, Icons.Filled.Checklist, Icons.Outlined.Checklist, "nav_dues"),
    BankingNavItem(
      R.string.tab_transactions,
      Icons.Filled.AccountBalanceWallet,
      Icons.Outlined.AccountBalanceWallet,
      "nav_transactions",
    ),
    BankingNavItem(R.string.tab_reports, Icons.Filled.Description, Icons.Outlined.Description, "nav_reports"),
  )

@Composable
fun MainBankingShell(
  viewModel: TreasuryViewModel,
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  openApprovalsTrigger: Int = 0,
  onThemeModeChange: (ThemeMode) -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember { CredentialManager.create(context) }

  val isBootstrapping by viewModel.isBootstrapping.collectAsStateWithLifecycle()
  val bootstrapError by viewModel.bootstrapError.collectAsStateWithLifecycle()
  val hasLedgerAccess by viewModel.hasLedgerAccess.collectAsStateWithLifecycle()
  val blockedRegistration by viewModel.blockedRegistration.collectAsStateWithLifecycle()
  val myHouseRegistration by viewModel.myHouseRegistrationState.collectAsStateWithLifecycle()
  val allRegistrations by viewModel.allRegistrationsState.collectAsStateWithLifecycle()
  val pendingAccessRequests by viewModel.pendingAccessRequestsState.collectAsStateWithLifecycle()
  val notificationSettings by viewModel.notificationSettingsState.collectAsStateWithLifecycle()
  val sessionRole by viewModel.sessionRole.collectAsStateWithLifecycle()
  val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
  val yearSummaryState by viewModel.yearSummaryState.collectAsStateWithLifecycle()
  val monthDocState by viewModel.monthDocState.collectAsStateWithLifecycle()
  val qrisBase64 by viewModel.qrisBase64State.collectAsStateWithLifecycle()
  val announcements by viewModel.announcementsState.collectAsStateWithLifecycle()
  val tenantHistory by viewModel.tenantHistoryState.collectAsStateWithLifecycle()
  val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
  val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
  val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
  val migrationUiState by viewModel.migrationUiState.collectAsStateWithLifecycle()
  val stagedRelationalTables by viewModel.relationalCsvTables.collectAsStateWithLifecycle()
  val hasBundledMigration by viewModel.hasBundledMigration.collectAsStateWithLifecycle()
  val liveGithubRelease by viewModel.liveGithubRelease.collectAsStateWithLifecycle()
  val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
  val updateCheckStatus by viewModel.updateCheckStatus.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(Unit) {
    viewModel.checkBundledMigration(context)
    viewModel.snackbarEvents.collect { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  val handleGoogleSignOut: () -> Unit = {
    AccessRequestNotifier.clearTreasurerSession(context)
    signOutGoogle(credentialManager = credentialManager, scope = scope)
  }

  if (isBootstrapping) {
    Box(
      modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CircularProgressIndicator()
        Text("Menghubungkan ke Kas Blok D1...", style = MaterialTheme.typography.bodyMedium)
      }
    }
    return
  }

  if (bootstrapError != null) {
    Box(
      modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = bootstrapError ?: "Gagal memuat data kas.",
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.error,
        )
        Button(onClick = { viewModel.bootstrap() }) { Text("Coba Lagi") }
        Button(onClick = handleGoogleSignOut) { Text("Keluar Akun Google") }
      }
    }
    return
  }

  if (hasLedgerAccess == false) {
    AccessRequestScreen(
      userEmail = viewModel.currentUserEmail,
      userDisplayName = viewModel.currentUserName,
      blockedRegistration = blockedRegistration,
      isMutating = isMutating,
      onRegisterHouse = viewModel::registerMyHouse,
      onRefreshAccess = { viewModel.bootstrap() },
      onSignOutGoogle = handleGoogleSignOut,
    )
    return
  }

  val ledgerConfig =
    when (val state = ledgerState) {
      is UiState.Success -> state.data
      is UiState.Error -> {
        Box(
          modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
            Button(onClick = { viewModel.bootstrap() }) { Text("Muat Ulang") }
          }
        }
        return
      }
      UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
        return
      }
    }

  val isTreasurer = ledgerConfig.isUserAuthorizedTreasurer(viewModel.currentUserId, viewModel.currentUserEmail)
  val ownedHouseId = ledgerConfig.ownedHouseIdFor(viewModel.currentUserId)
  val resolvedResidentHouseId =
    myHouseRegistration
      ?.takeIf { it.isActive && it.houseId in com.example.data.BlokD1Directory.houseIds }
      ?.houseId ?: ownedHouseId

  LaunchedEffect(isTreasurer) {
    AccessRequestNotifier.setTreasurerSessionActive(context, isTreasurer)
  }

  LaunchedEffect(isTreasurer, pendingAccessRequests) {
    if (isTreasurer) {
      AccessRequestNotifier.notifyIfNewPending(context, pendingAccessRequests)
    }
  }

  LaunchedEffect(
    isTreasurer,
    resolvedResidentHouseId,
    myHouseRegistration?.status,
    ledgerConfig.residents,
  ) {
    if (!isTreasurer && myHouseRegistration?.isBlocked == true) {
      viewModel.bootstrap()
    } else if (!isTreasurer && resolvedResidentHouseId != null) {
      val resolvedName =
        ledgerConfig.residents[resolvedResidentHouseId]
          ?: myHouseRegistration?.residentName?.takeIf { it.isNotBlank() }
          ?: resolvedResidentHouseId
      val current = sessionRole
      if (current !is SessionRole.Warga ||
        current.houseId != resolvedResidentHouseId ||
        current.residentName != resolvedName
      ) {
        viewModel.loginAsWarga(
          houseId = resolvedResidentHouseId,
          residentName = resolvedName,
          ledgerConfig = ledgerConfig,
          myRegistration = myHouseRegistration,
        )
      }
    }
  }

  if (sessionRole is SessionRole.Unselected) {
    if (!isTreasurer) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }
    HouseLoginScreen(
      ledgerConfig = ledgerConfig,
      isMutating = isMutating,
      currentUserId = viewModel.currentUserId,
      userEmail = viewModel.currentUserEmail,
      onSelectWargaHouse = { houseId, name -> viewModel.loginAsWarga(houseId, name, ledgerConfig) },
      onSubmitBendaharaPin = { pin, onError ->
        viewModel.loginAsBendaharaWithPin(pin, ledgerConfig) { res ->
          res.onFailure { onError(it.localizedMessage ?: "Gagal masuk Bendahara") }
        }
      },
      onResetPinByAuthorizedAccount = { newPin, onDone ->
        viewModel.resetPinByAuthorizedAccount(newPin, ledgerConfig, onDone)
      },
      onSignOutGoogle = handleGoogleSignOut,
    )
    return
  }

  var activeTab by remember { mutableIntStateOf(0) }
  var reportsSubTab by remember { mutableIntStateOf(0) }
  var addTxTrigger by remember { mutableIntStateOf(0) }
  var showPeriodPicker by remember { mutableStateOf(false) }
  var balanceHidden by remember { mutableStateOf(false) }
  var updateBannerDismissed by remember { mutableStateOf(false) }
  var showSpreadsheetMigrationDialog by remember { mutableStateOf(false) }
  var handledApprovalsTrigger by remember { mutableIntStateOf(0) }
  var openApprovalsDialogTrigger by remember { mutableIntStateOf(0) }
  BackHandler(enabled = activeTab != 0) { activeTab = 0 }

  LaunchedEffect(openApprovalsTrigger, sessionRole) {
    if (openApprovalsTrigger > handledApprovalsTrigger && sessionRole is SessionRole.Bendahara) {
      handledApprovalsTrigger = openApprovalsTrigger
      reportsSubTab = 1
      activeTab = 3
      openApprovalsDialogTrigger++
    }
  }

  LaunchedEffect(sessionRole, ledgerConfig.appUpdate) {
    if (sessionRole is SessionRole.Bendahara) {
      viewModel.syncInstalledBuildIfNewerTreasurer(
        ledgerConfig = ledgerConfig,
        installedVersionCode = BuildConfig.VERSION_CODE,
        installedVersionName = BuildConfig.VERSION_NAME,
      )
    }
    viewModel.autoCheckGithubUpdateIfNeeded(ledgerConfig)
  }

  val effectiveAppUpdate =
    remember(ledgerConfig.appUpdate, liveGithubRelease) {
      GithubReleaseChecker.mergeUpdateSources(
        cloudInfo = ledgerConfig.parsedAppUpdate(),
        githubRelease = liveGithubRelease,
        installedVersionCode = BuildConfig.VERSION_CODE,
        installedVersionName = BuildConfig.VERSION_NAME,
        installedCiBuild = BuildConfig.CI_BUILD_NUMBER,
        buildConfigRepo = BuildConfig.GITHUB_REPO,
      )
    }
  val remoteCiBuildNumber =
    liveGithubRelease?.let { gh ->
      if (effectiveAppUpdate.downloadUrl == gh.apkDownloadUrl ||
        effectiveAppUpdate.latestVersionName == gh.versionName
      ) {
        gh.ciBuildNumber
      } else {
        0
      }
    } ?: 0

  val yearSummary =
    when (val ys = yearSummaryState) {
      is UiState.Success -> ys.data
      is UiState.Error -> YearlyLedgerSummary(year = selectedYear.toLong())
      UiState.Loading -> YearlyLedgerSummary(year = selectedYear.toLong())
    }

  val monthDoc =
    when (val md = monthDocState) {
      is UiState.Success -> md.data
      is UiState.Error -> MonthlyTransactionsDoc(year = selectedYear.toLong(), month = selectedMonth.toLong())
      UiState.Loading -> MonthlyTransactionsDoc(year = selectedYear.toLong(), month = selectedMonth.toLong())
    }

  val isBendahara = sessionRole is SessionRole.Bendahara

  LaunchedEffect(isBendahara, selectedYear, yearSummaryState) {
    val ys = yearSummaryState
    if (isBendahara && ys is UiState.Success) {
      viewModel.syncPublicSummaryIfNeeded(selectedYear, ys.data.currentBalance)
    }
  }

  val shareText: () -> Unit = {
    ReportGenerator.shareTextReport(
      context = context,
      ledger = ledgerConfig,
      summary = yearSummary,
      month = selectedMonth,
      monthTransactions = monthDoc.parsedTransactions(),
    )
  }

  val sharePdf: () -> Unit = {
    val res =
      ReportGenerator.sharePdfReport(
        context = context,
        ledger = ledgerConfig,
        summary = yearSummary,
        month = selectedMonth,
        monthTransactions = monthDoc.parsedTransactions(),
      )
    res.onFailure { err ->
      scope.launch {
        snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal membuat PDF laporan.")
      }
    }
  }

  val stepMonth: (Int) -> Unit = { delta ->
    var nextMonth = selectedMonth + delta
    var nextYear = selectedYear
    if (nextMonth < 1) {
      nextMonth = 12
      nextYear = (selectedYear - 1).coerceAtLeast(2024)
    } else if (nextMonth > 12) {
      nextMonth = 1
      nextYear = (selectedYear + 1).coerceAtMost(2030)
    }
    if (nextYear != selectedYear) viewModel.selectYear(nextYear)
    viewModel.selectMonth(nextMonth)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 700.dp

    Scaffold(
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        CompactAppHeader(
          selectedYear = selectedYear,
          selectedMonth = selectedMonth,
          sessionRole = sessionRole,
          canSwitchRole = isTreasurer,
          onPrevMonth = { stepMonth(-1) },
          onNextMonth = { stepMonth(1) },
          onOpenPeriodPicker = { showPeriodPicker = true },
          onSwitchRoleClick = { viewModel.switchRoleOrHouse(ledgerConfig) },
          onOpenSettings = {
            reportsSubTab = 1
            activeTab = 3
          },
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            windowInsets = WindowInsets.navigationBars,
          ) {
            navItems.forEachIndexed { index, item ->
              val selected = activeTab == index
              NavigationBarItem(
                selected = selected,
                onClick = { activeTab = index },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = stringResource(item.labelRes),
                  )
                },
                label = { Text(stringResource(item.labelRes)) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  ),
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            navItems.forEachIndexed { index, item ->
              val selected = activeTab == index
              NavigationRailItem(
                selected = selected,
                onClick = { activeTab = index },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = stringResource(item.labelRes),
                  )
                },
                label = { Text(stringResource(item.labelRes)) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  ),
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Box(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            when (activeTab) {
              0 ->
                DashboardTab(
                  ledgerConfig = ledgerConfig,
                  yearSummary = yearSummary,
                  monthDoc = monthDoc,
                  announcements = announcements,
                  pendingAccessRequests = pendingAccessRequests,
                  qrisBase64 = qrisBase64,
                  selectedYear = selectedYear,
                  selectedMonth = selectedMonth,
                  sessionRole = sessionRole,
                  canSwitchRole = isTreasurer,
                  isMutating = isMutating,
                  balanceHidden = balanceHidden,
                  onToggleBalanceVisibility = { balanceHidden = !balanceHidden },
                  onMonthChange = viewModel::selectMonth,
                  onShareClick = shareText,
                  onSwitchRoleClick = { viewModel.switchRoleOrHouse(ledgerConfig) },
                  onNavigateToDues = { activeTab = 1 },
                  onNavigateToTransactions = { activeTab = 2 },
                  onQuickAddTransaction = {
                    activeTab = 2
                    addTxTrigger++
                  },
                  onOpenSettings = {
                    reportsSubTab = 1
                    activeTab = 3
                  },
                  onTransactionClick = { activeTab = 2 },
                  onSavePaymentInfo = viewModel::updatePaymentInfo,
                  onSaveAnnouncement = viewModel::saveAnnouncement,
                  onDeleteAnnouncement = viewModel::deleteAnnouncement,
                  onApproveAccessRequest = viewModel::approveAccessRequest,
                  onRejectAccessRequest = viewModel::rejectAccessRequest,
                  updateBannerDismissed = updateBannerDismissed,
                  onDismissUpdateBanner = { updateBannerDismissed = true },
                  effectiveAppUpdate = effectiveAppUpdate,
                  remoteCiBuildNumber = remoteCiBuildNumber,
                  hasBundledMigration = hasBundledMigration,
                  onOpenBundledMigration = {
                    viewModel.loadMigrationFromBundledAsset(context, selectedYear, ledgerConfig)
                    showSpreadsheetMigrationDialog = true
                  },
                )

              1 ->
                DuesTab(
                  ledgerConfig = ledgerConfig,
                  yearSummary = yearSummary,
                  monthDoc = monthDoc,
                  tenantHistory = tenantHistory,
                  selectedYear = selectedYear,
                  selectedMonth = selectedMonth,
                  sessionRole = sessionRole,
                  currentUserId = viewModel.currentUserId,
                  isMutating = isMutating,
                  onYearChange = viewModel::selectYear,
                  onMonthChange = viewModel::selectMonth,
                  onTogglePaid = { houseId, name, markPaid ->
                    viewModel.toggleDues(houseId, name, markPaid, ledgerConfig.monthlyFee)
                  },
                  onToggleCellForMonth = { month, houseId, name, markPaid ->
                    viewModel.toggleDuesForMonth(month, houseId, name, markPaid, ledgerConfig.monthlyFee)
                  },
                  onPayMultipleMonths = { houseId, name, months ->
                    viewModel.payMultipleMonths(houseId, name, months, ledgerConfig.monthlyFee)
                  },
                  onUpdateResidentContact = viewModel::updateResidentContact,
                  onSwitchHouseTenant = viewModel::switchHouseTenant,
                  onSavePastTenantRecord = viewModel::savePastTenantRecord,
                  onDeleteTenantHistoryRecord = viewModel::deleteTenantHistoryRecord,
                  onUpdateSelfHousePhone = viewModel::updateSelfHousePhone,
                  onSyncDefaultDirectory = { viewModel.syncDefaultDirectoryToCloud() },
                  myHouseRegistration = myHouseRegistration,
                  allRegistrations = allRegistrations,
                )

              2 ->
                TransactionsTab(
                  monthDoc = monthDoc,
                  selectedYear = selectedYear,
                  selectedMonth = selectedMonth,
                  isBendahara = isBendahara,
                  isMutating = isMutating,
                  addTxTrigger = addTxTrigger,
                  onAddTransaction = viewModel::addCashTransaction,
                  onUpdateTransaction = viewModel::updateCashTransaction,
                  onDeleteTransaction = viewModel::deleteCashTransaction,
                  onFetchReceipt = viewModel::fetchReceiptImage,
                )

              else ->
                ReportsAccountTab(
                  ledgerConfig = ledgerConfig,
                  yearSummary = yearSummary,
                  monthDoc = monthDoc,
                  pendingAccessRequests = pendingAccessRequests,
                  qrisBase64 = qrisBase64,
                  selectedYear = selectedYear,
                  selectedMonth = selectedMonth,
                  sessionRole = sessionRole,
                  canSwitchRole = isTreasurer,
                  userEmail = viewModel.currentUserEmail,
                  isMutating = isMutating,
                  onShareTextReport = shareText,
                  onSharePdfReport = sharePdf,
                  onSwitchRoleOrHouse = { viewModel.switchRoleOrHouse(ledgerConfig) },
                  onChangePin = { oldPin, newPin, onDone ->
                    viewModel.changeTreasurerPin(oldPin, newPin, ledgerConfig, onDone)
                  },
                  onFetchPreviousYearBalance = viewModel::fetchPreviousYearBalance,
                  onUpdateOpeningBalance = viewModel::updateOpeningBalance,
                  onUpdateMonthlyFee = viewModel::updateMonthlyFee,
                  onSavePaymentInfo = viewModel::updatePaymentInfo,
                  onUpdateTreasurerManagement = viewModel::updateTreasurerManagement,
                  onSaveAppUpdateInfo = viewModel::updateAppUpdateInfo,
                  onApproveAccessRequest = viewModel::approveAccessRequest,
                  onRejectAccessRequest = viewModel::rejectAccessRequest,
                  onOpenSpreadsheetMigration = {
                    viewModel.resetMigrationState()
                    showSpreadsheetMigrationDialog = true
                  },
                  onSignOutGoogle = handleGoogleSignOut,
                  effectiveAppUpdate = effectiveAppUpdate,
                  remoteCiBuildNumber = remoteCiBuildNumber,
                  isCheckingUpdate = isCheckingUpdate,
                  updateCheckStatus = updateCheckStatus,
                  onCheckUpdateClick = { viewModel.checkAppUpdateNow(ledgerConfig) },
                  activeSubTab = reportsSubTab,
                  onSubTabChange = { reportsSubTab = it },
                  themeMode = themeMode,
                  onThemeModeChange = onThemeModeChange,
                  onMonthSelect = viewModel::selectMonth,
                  notificationSettings = notificationSettings,
                  openApprovalsTrigger = openApprovalsDialogTrigger,
                  onSaveNotificationSettings = viewModel::updateNotificationSettings,
                  onTestNtfyNotification = viewModel::sendTestNtfyNotification,
                  onDeleteAccount = { onDone ->
                    viewModel.deleteMyAccount { res ->
                      if (res.isSuccess) {
                        AccessRequestNotifier.clearTreasurerSession(context)
                        signOutGoogle(credentialManager = credentialManager, scope = scope)
                      }
                      onDone(res)
                    }
                  },
                  allRegistrations = allRegistrations,
                  onSaveHouseRegistration = viewModel::saveHouseRegistrationByTreasurer,
                  onDeleteHouseRegistration = { reg, onDone ->
                    viewModel.deleteHouseRegistrationByTreasurer(reg, onDone)
                  },
                )
            }
          }
        }
      }
    }
  }

  if (showPeriodPicker) {
    PeriodPickerBottomSheet(
      selectedYear = selectedYear,
      selectedMonth = selectedMonth,
      onSelectYear = viewModel::selectYear,
      onSelectMonth = viewModel::selectMonth,
      onDismiss = { showPeriodPicker = false },
    )
  }

  if (showSpreadsheetMigrationDialog && isBendahara) {
    SpreadsheetMigrationDialog(
      initialYear = selectedYear,
      migrationState = migrationUiState,
      stagedRelationalTables = stagedRelationalTables,
      hasBundledMigration = hasBundledMigration,
      isMutating = isMutating,
      onFetchAppsScript = { url, fallbackYear ->
        viewModel.fetchMigrationFromAppsScript(context, url, fallbackYear, ledgerConfig)
      },
      onParseTextOrCsv = { rawText, sourceLabel, fallbackYear ->
        viewModel.loadMigrationFromTextOrCsv(rawText, sourceLabel, fallbackYear, ledgerConfig)
      },
      onPickFiles = { files, fallbackYear ->
        viewModel.handleSelectedMigrationFiles(files, fallbackYear, ledgerConfig)
      },
      onProcessRelationalCsv = { fallbackYear ->
        viewModel.processStagedRelationalCsv(fallbackYear, ledgerConfig)
      },
      onClearRelationalCsv = viewModel::clearRelationalCsvTables,
      onLoadBundledAsset = { fallbackYear ->
        viewModel.loadMigrationFromBundledAsset(context, fallbackYear, ledgerConfig)
      },
      onConfirmApply = { bundle, onDone ->
        viewModel.applySpreadsheetMigration(bundle) { res ->
          if (res.isSuccess) onDone()
        }
      },
      onResetToInput = viewModel::resetMigrationState,
      onDismiss = {
        viewModel.resetMigrationState()
        showSpreadsheetMigrationDialog = false
      },
    )
  }
}
