package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AccessCheckResult
import com.example.data.AccessRequest
import com.example.data.AppUpdateInfo
import com.example.data.AppsScriptSyncClient
import com.example.data.BlockAnnouncement
import com.example.data.BlokD1Directory
import com.example.data.CashTransaction
import com.example.data.GithubReleaseCheckResult
import com.example.data.GithubReleaseChecker
import com.example.data.GithubReleaseInfo
import com.example.data.HouseRegistration
import com.example.data.HouseTenantRecord
import com.example.data.LedgerConfig
import com.example.data.MigrationUiState
import com.example.data.MonthlyTransactionsDoc
import com.example.data.NotificationSettings
import com.example.data.PaymentInfo
import com.example.data.PinSecurity
import com.example.data.RelationalCsvTable
import com.example.data.SessionRole
import com.example.data.SpreadsheetMigrationBundle
import com.example.data.SpreadsheetMigrationParser
import com.example.data.SpreadsheetParseException
import com.example.data.TransactionType
import com.example.data.TreasuryRepository
import com.example.data.UiState
import com.example.data.YearlyLedgerSummary
import com.example.data.unwrapFirestoreError
import com.example.util.AccessRequestNotifier
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TreasuryViewModel(
  private val repository: TreasuryRepository,
  val currentUserId: String,
  val currentUserEmail: String?,
  val currentUserName: String? = null,
) : ViewModel() {

  private val calendar = Calendar.getInstance()
  private val _selectedYear = MutableStateFlow(calendar.get(Calendar.YEAR).coerceIn(2024, 2035))
  val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

  private val _selectedMonth = MutableStateFlow(calendar.get(Calendar.MONTH) + 1)
  val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

  private val _sessionRole = MutableStateFlow<SessionRole>(SessionRole.Unselected)
  val sessionRole: StateFlow<SessionRole> = _sessionRole.asStateFlow()

  private val _hasLedgerAccess = MutableStateFlow<Boolean?>(null)
  val hasLedgerAccess: StateFlow<Boolean?> = _hasLedgerAccess.asStateFlow()

  private val _blockedRegistration = MutableStateFlow<HouseRegistration?>(null)
  val blockedRegistration: StateFlow<HouseRegistration?> = _blockedRegistration.asStateFlow()

  private val _isBootstrapping = MutableStateFlow(true)
  val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

  private val _bootstrapError = MutableStateFlow<String?>(null)
  val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

  private val _isMutating = MutableStateFlow(false)
  val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

  private val _migrationUiState = MutableStateFlow<MigrationUiState>(MigrationUiState.Idle)
  val migrationUiState: StateFlow<MigrationUiState> = _migrationUiState.asStateFlow()

  private val _relationalCsvTables =
    MutableStateFlow<Map<RelationalCsvTable, String>>(emptyMap())
  val relationalCsvTables: StateFlow<Map<RelationalCsvTable, String>> =
    _relationalCsvTables.asStateFlow()

  private val _hasBundledMigration = MutableStateFlow(false)
  val hasBundledMigration: StateFlow<Boolean> = _hasBundledMigration.asStateFlow()

  private val _isReady = MutableStateFlow(false)
  private var syncedVersionKey: String = ""
  private var lastSyncedPublicSummaryKey: String = ""
  private var didAutoCheckUpdate = false

  private val _liveGithubRelease = MutableStateFlow<GithubReleaseInfo?>(null)
  val liveGithubRelease: StateFlow<GithubReleaseInfo?> = _liveGithubRelease.asStateFlow()

  private val _isCheckingUpdate = MutableStateFlow(false)
  val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

  private val _updateCheckStatus = MutableStateFlow<String?>(null)
  val updateCheckStatus: StateFlow<String?> = _updateCheckStatus.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 6)
  val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

  val ledgerState: StateFlow<UiState<LedgerConfig>> =
    _isReady
      .flatMapLatest { ready ->
        if (!ready) {
          flowOf<UiState<LedgerConfig>>(UiState.Loading)
        } else {
          repository
            .observeLedgerConfig()
            .map<LedgerConfig?, UiState<LedgerConfig>> { config ->
              if (config != null) UiState.Success(config) else UiState.Loading
            }
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing ledger config", root)
              emit(UiState.Error(root.localizedMessage ?: "Gagal memuat konfigurasi kas"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val yearSummaryState: StateFlow<UiState<YearlyLedgerSummary>> =
    combine(_isReady, _selectedYear) { ready, year -> ready to year }
      .flatMapLatest { (ready, year) ->
        if (!ready) {
          flowOf<UiState<YearlyLedgerSummary>>(UiState.Loading)
        } else {
          repository
            .observeYearSummary(year)
            .map<YearlyLedgerSummary, UiState<YearlyLedgerSummary>> { UiState.Success(it) }
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing year summary", root)
              emit(UiState.Error(root.localizedMessage ?: "Gagal memuat ringkasan tahun $year"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val monthDocState: StateFlow<UiState<MonthlyTransactionsDoc>> =
    combine(_isReady, _selectedYear, _selectedMonth) { ready, year, month ->
        Triple(ready, year, month)
      }
      .flatMapLatest { (ready, year, month) ->
        if (!ready) {
          flowOf<UiState<MonthlyTransactionsDoc>>(UiState.Loading)
        } else {
          repository
            .observeMonthDoc(year, month)
            .map<MonthlyTransactionsDoc, UiState<MonthlyTransactionsDoc>> { UiState.Success(it) }
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing month doc", root)
              emit(UiState.Error(root.localizedMessage ?: "Gagal memuat mutasi bulanan"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val qrisBase64State: StateFlow<String?> =
    _isReady
      .flatMapLatest { ready ->
        if (!ready) {
          flowOf(null)
        } else {
          repository
            .observeQrisImage()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing QRIS image", root)
              emit(null)
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val announcementsState: StateFlow<List<BlockAnnouncement>> =
    _isReady
      .flatMapLatest { ready ->
        if (!ready) {
          flowOf(emptyList())
        } else {
          repository
            .observeAnnouncements()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing announcements", root)
              emit(emptyList())
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val tenantHistoryState: StateFlow<List<HouseTenantRecord>> =
    _isReady
      .flatMapLatest { ready ->
        if (!ready) {
          flowOf(emptyList())
        } else {
          repository
            .observeTenantHistory()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing tenant history", root)
              emit(emptyList())
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val myHouseRegistrationState: StateFlow<HouseRegistration?> =
    _isReady
      .flatMapLatest { ready ->
        if (!ready) {
          flowOf(null)
        } else {
          repository
            .observeMyHouseRegistration()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing my house registration", root)
              emit(null)
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val myAccessRequestState: StateFlow<AccessRequest?> =
    _hasLedgerAccess
      .flatMapLatest { granted ->
        if (granted == false) {
          repository
            .observeMyAccessRequest()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing personal access request", root)
              emit(null)
            }
        } else {
          flowOf(null)
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  private val isAuthorizedTreasurerFlow =
    ledgerState
      .map { state ->
        state is UiState.Success && state.data.isUserAuthorizedTreasurer(currentUserId, currentUserEmail)
      }
      .distinctUntilChanged()

  val allRegistrationsState: StateFlow<List<HouseRegistration>> =
    combine(_isReady, _sessionRole, isAuthorizedTreasurerFlow) { ready, role, isTreasurer ->
        ready && (role is SessionRole.Bendahara || isTreasurer)
      }
      .distinctUntilChanged()
      .flatMapLatest { shouldListen ->
        if (!shouldListen) {
          flowOf(emptyList())
        } else {
          repository
            .observeAllHouseRegistrations()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing house registrations", root)
              emit(emptyList())
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val pendingAccessRequestsState: StateFlow<List<AccessRequest>> =
    combine(_isReady, _sessionRole, isAuthorizedTreasurerFlow) { ready, role, isTreasurer ->
        ready && (role is SessionRole.Bendahara || isTreasurer)
      }
      .distinctUntilChanged()
      .flatMapLatest { shouldListen ->
        if (!shouldListen) {
          flowOf(emptyList())
        } else {
          repository
            .observePendingAccessRequests()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing pending access requests", root)
              emit(emptyList())
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val notificationSettingsState: StateFlow<NotificationSettings> =
    combine(_isReady, isAuthorizedTreasurerFlow) { ready, isTreasurer -> ready && isTreasurer }
      .distinctUntilChanged()
      .flatMapLatest { shouldListen ->
        if (!shouldListen) {
          flowOf(NotificationSettings())
        } else {
          repository
            .observeNotificationSettings()
            .catch { error ->
              val root = unwrapFirestoreError(error) ?: throw error
              Log.w(TAG, "Error observing notification settings", root)
              emit(NotificationSettings())
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = NotificationSettings(),
      )

  init {
    bootstrap()
  }

  fun bootstrap() {
    viewModelScope.launch {
      _isBootstrapping.value = true
      _bootstrapError.value = null
      _blockedRegistration.value = null
      val checkRes = repository.checkOrBootstrapLedgerAccess()
      if (checkRes.isFailure) {
        _bootstrapError.value =
          checkRes.exceptionOrNull()?.localizedMessage
            ?: "Gagal menghubungkan ke database Kas Blok D1."
        _isBootstrapping.value = false
        return@launch
      }

      when (val result = checkRes.getOrNull()) {
        is AccessCheckResult.NeedsHouseSelection -> {
          _hasLedgerAccess.value = false
          _isReady.value = false
          _sessionRole.value = SessionRole.Unselected
          _isBootstrapping.value = false
          return@launch
        }
        is AccessCheckResult.Blocked -> {
          _blockedRegistration.value = result.registration
          _hasLedgerAccess.value = false
          _isReady.value = false
          _sessionRole.value = SessionRole.Unselected
          _isBootstrapping.value = false
          return@launch
        }
        is AccessCheckResult.Granted -> {
          val config = result.ledgerConfig
          val isTreasurer = config.isUserAuthorizedTreasurer(currentUserId, currentUserEmail)
          val activeReg =
            result.myRegistration?.takeIf {
              it.isActive && it.houseId in BlokD1Directory.houseIds
            }
          val resolvedResidentHouse = activeReg?.houseId ?: config.ownedHouseIdFor(currentUserId)

          if (!isTreasurer && resolvedResidentHouse == null) {
            _hasLedgerAccess.value = false
            _isReady.value = false
            _sessionRole.value = SessionRole.Unselected
            _isBootstrapping.value = false
            return@launch
          }

          _hasLedgerAccess.value = true
          _isReady.value = true

          if (!isTreasurer && resolvedResidentHouse != null) {
            val name =
              config.residents[resolvedResidentHouse]
                ?: activeReg?.residentName?.takeIf { it.isNotBlank() }
                ?: BlokD1Directory.defaultResidentMap[resolvedResidentHouse]
                ?: resolvedResidentHouse
            _sessionRole.value = SessionRole.Warga(resolvedResidentHouse, name)
          } else {
            val savedProfile = repository.getUserSessionProfile()
            if (savedProfile?.selectedRole == "warga" &&
              savedProfile.selectedHouseId in BlokD1Directory.houseIds
            ) {
              val houseId = savedProfile.selectedHouseId
              val name =
                config.residents[houseId]
                  ?: BlokD1Directory.defaultResidentMap[houseId]
                  ?: houseId
              _sessionRole.value = SessionRole.Warga(houseId, name)
            } else {
              _sessionRole.value = SessionRole.Unselected
            }
          }
          _isBootstrapping.value = false
        }
        null -> {
          _bootstrapError.value = "Status akses tidak diketahui."
          _isBootstrapping.value = false
        }
      }
    }
  }

  fun selectYear(year: Int) {
    _selectedYear.value = year.coerceIn(2020, 2100)
  }

  fun selectMonth(month: Int) {
    _selectedMonth.value = month.coerceIn(1, 12)
  }

  fun showMessage(msg: String) {
    _snackbarEvents.tryEmit(msg)
  }

  fun submitAccessRequest(
    houseId: String,
    residentName: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.submitAccessRequest(houseId, residentName)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Pengajuan rumah $houseId dikirim. Menunggu persetujuan Bendahara.")
      }
      onDone(res)
    }
  }

  fun cancelAccessRequest(onDone: (Result<Unit>) -> Unit) {
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.cancelMyAccessRequest()
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Pengajuan akses dibatalkan.")
      }
      onDone(res)
    }
  }

  fun approveAccessRequest(
    request: AccessRequest,
    targetHouseId: String,
    useRequesterName: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.approveAccessRequest(request, targetHouseId, useRequesterName)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("${request.requesterEmail} disetujui untuk rumah $targetHouseId.")
      }
      onDone(res)
    }
  }

  fun registerMyHouse(
    houseId: String,
    residentName: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.registerMyHouse(houseId, residentName)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Terdaftar ke rumah $houseId. Selamat datang di Kas Blok D1!")
        onDone(res)
        bootstrap()
      } else {
        onDone(res)
      }
    }
  }

  fun saveHouseRegistrationByTreasurer(
    docId: String?,
    email: String,
    houseId: String,
    residentName: String,
    status: String,
    note: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      onDone(Result.failure(IllegalStateException("Hanya Bendahara yang dapat mengedit daftar email & rumah.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res =
        repository.saveHouseRegistrationByTreasurer(
          docId = docId,
          email = email,
          houseId = houseId,
          residentName = residentName,
          status = status,
          note = note,
        )
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Data email $email ($houseId) berhasil disimpan.")
      }
      onDone(res)
    }
  }

  fun deleteHouseRegistrationByTreasurer(
    reg: HouseRegistration,
    onDone: (Result<Unit>) -> Unit = {},
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      onDone(Result.failure(IllegalStateException("Hanya Bendahara yang dapat menghapus data warga.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.deleteHouseRegistrationByTreasurer(reg)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Pendaftaran ${reg.email} (${reg.houseId}) dihapus.")
      }
      onDone(res)
    }
  }

  fun syncPublicSummaryIfNeeded(year: Int, balance: Long) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val currentCalYear = Calendar.getInstance().get(Calendar.YEAR)
    if (year != currentCalYear) return
    val key = "$year:$balance"
    if (lastSyncedPublicSummaryKey == key) return
    lastSyncedPublicSummaryKey = key
    viewModelScope.launch {
      repository.syncPublicSummary(year, balance)
    }
  }

  fun rejectAccessRequest(
    request: AccessRequest,
    reason: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.rejectAccessRequest(request, reason)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Pengajuan ${request.requesterEmail} ditolak.")
      }
      onDone(res)
    }
  }

  fun updateNotificationSettings(
    enabled: Boolean,
    topic: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      onDone(Result.failure(IllegalStateException("Hanya Bendahara yang dapat mengatur notifikasi.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updateNotificationSettings(enabled, topic)
      _isMutating.value = false
      res.fold(
        onSuccess = {
          _snackbarEvents.tryEmit(
            if (enabled) "Notifikasi instan ntfy aktif dan tersimpan."
            else "Notifikasi instan ntfy dinonaktifkan."
          )
        },
        onFailure = { err ->
          _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan pengaturan notifikasi.")
        },
      )
      onDone(res)
    }
  }

  fun sendTestNtfyNotification(
    topic: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      onDone(Result.failure(IllegalStateException("Hanya Bendahara yang dapat menguji notifikasi.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = AccessRequestNotifier.sendNtfyTestNotification(topic)
      _isMutating.value = false
      res.fold(
        onSuccess = { _snackbarEvents.tryEmit("Notifikasi uji coba terkirim ke topik ntfy.") },
        onFailure = { err ->
          _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengirim uji coba ke ntfy.sh.")
        },
      )
      onDone(res)
    }
  }

  fun loginAsWarga(
    houseId: String,
    residentName: String,
    ledgerConfig: LedgerConfig,
    myRegistration: HouseRegistration? = null,
  ) {
    val isTreasurer = ledgerConfig.isUserAuthorizedTreasurer(currentUserId, currentUserEmail)
    val registeredHouse =
      myRegistration?.takeIf { it.isActive && it.houseId in BlokD1Directory.houseIds }?.houseId
    val ownedHouse = registeredHouse ?: ledgerConfig.ownedHouseIdFor(currentUserId)
    val allowedHouseId =
      when {
        isTreasurer -> houseId
        ownedHouse != null -> ownedHouse
        else -> return
      }
    val resolvedName =
      ledgerConfig.residents[allowedHouseId]
        ?: residentName.ifBlank { BlokD1Directory.defaultResidentMap[allowedHouseId] ?: allowedHouseId }
    _sessionRole.value = SessionRole.Warga(allowedHouseId, resolvedName)
    viewModelScope.launch {
      repository.saveUserSessionProfile("warga", allowedHouseId)
    }
  }

  fun loginAsBendaharaWithPin(
    pin: String,
    ledgerConfig: LedgerConfig,
    onResult: (Result<Unit>) -> Unit,
  ) {
    if (pin.length != 6 || !pin.all { it.isDigit() }) {
      onResult(Result.failure(IllegalArgumentException("PIN harus 6 digit angka.")))
      return
    }

    if (!ledgerConfig.pinConfigured) {
      viewModelScope.launch {
        _isMutating.value = true
        val setupRes = repository.setupOrUpdateTreasurerPin(pin)
        if (setupRes.isSuccess) {
          repository.saveUserSessionProfile("bendahara", "")
          _sessionRole.value = SessionRole.Bendahara
          _snackbarEvents.tryEmit("PIN Bendahara berhasil dibuat & mode kelola aktif.")
        }
        _isMutating.value = false
        onResult(setupRes)
      }
      return
    }

    val isPinValid = PinSecurity.verifyPin(pin, ledgerConfig.pinSalt, ledgerConfig.pinHash)
    if (!isPinValid) {
      onResult(Result.failure(IllegalArgumentException("PIN Bendahara salah. Silakan coba lagi.")))
      return
    }

    val isServerTreasurer = ledgerConfig.isUserAuthorizedTreasurer(currentUserId, currentUserEmail)
    if (!isServerTreasurer) {
      onResult(
        Result.failure(
          IllegalStateException(
            "Akun Google ini belum terdaftar sebagai Bendahara Utama atau Bendahara Cadangan."
          )
        )
      )
      return
    }

    _sessionRole.value = SessionRole.Bendahara
    viewModelScope.launch { repository.saveUserSessionProfile("bendahara", "") }
    _snackbarEvents.tryEmit("Berhasil masuk sebagai Bendahara.")
    onResult(Result.success(Unit))
  }

  fun resetPinByAuthorizedAccount(
    newPin: String,
    ledgerConfig: LedgerConfig,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (!ledgerConfig.isUserAuthorizedTreasurer(currentUserId, currentUserEmail)) {
      onDone(
        Result.failure(
          IllegalStateException(
            "Hanya akun Google Bendahara Utama, Bendahara Cadangan, atau Admin yang dapat mereset PIN."
          )
        )
      )
      return
    }
    if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
      onDone(Result.failure(IllegalArgumentException("PIN baru harus 6 digit angka.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.setupOrUpdateTreasurerPin(newPin)
      _isMutating.value = false
      if (res.isSuccess) {
        _sessionRole.value = SessionRole.Bendahara
        repository.saveUserSessionProfile("bendahara", "")
        _snackbarEvents.tryEmit("PIN berhasil direset & masuk sebagai Bendahara.")
      }
      onDone(res)
    }
  }

  fun switchRoleOrHouse(ledgerConfig: LedgerConfig) {
    if (!ledgerConfig.isUserAuthorizedTreasurer(currentUserId, currentUserEmail)) {
      _snackbarEvents.tryEmit("Akun warga terkunci ke rumah yang sudah disetujui Bendahara.")
      return
    }
    _sessionRole.value = SessionRole.Unselected
  }

  fun changeTreasurerPin(
    currentPin: String,
    newPin: String,
    ledgerConfig: LedgerConfig,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      onDone(Result.failure(IllegalStateException("Hanya Bendahara yang dapat mengubah PIN.")))
      return
    }
    if (ledgerConfig.pinConfigured && !PinSecurity.verifyPin(currentPin, ledgerConfig.pinSalt, ledgerConfig.pinHash)) {
      onDone(Result.failure(IllegalArgumentException("PIN lama tidak sesuai.")))
      return
    }
    if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
      onDone(Result.failure(IllegalArgumentException("PIN baru harus 6 digit angka.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.setupOrUpdateTreasurerPin(newPin)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("PIN Bendahara berhasil diperbarui.")
      }
      onDone(res)
    }
  }

  fun toggleDuesForMonth(
    month: Int,
    houseId: String,
    residentName: String,
    markPaid: Boolean,
    monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val year = _selectedYear.value
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.toggleHouseDues(year, month, houseId, residentName, markPaid, monthlyFee)
      _isMutating.value = false
      res.fold(
        onSuccess = {
          val msg =
            if (markPaid) "$houseId ($residentName) ditandai Lunas ${BlokD1Directory.monthNamesShort[month - 1]}"
            else "Status iuran $houseId (${BlokD1Directory.monthNamesShort[month - 1]}) dibatalkan"
          _snackbarEvents.tryEmit(msg)
        },
        onFailure = { err ->
          _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui iuran.")
        },
      )
    }
  }

  fun toggleDues(
    houseId: String,
    residentName: String,
    markPaid: Boolean,
    monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  ) {
    toggleDuesForMonth(_selectedMonth.value, houseId, residentName, markPaid, monthlyFee)
  }

  fun payMultipleMonths(
    houseId: String,
    residentName: String,
    months: List<Int>,
    monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val year = _selectedYear.value
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.payMultipleMonthsDues(year, months, houseId, residentName, monthlyFee)
      _isMutating.value = false
      res.fold(
        onSuccess = {
          _snackbarEvents.tryEmit("${months.size} bulan iuran $houseId berhasil dicatat.")
        },
        onFailure = { err ->
          _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mencatat iuran multi-bulan.")
        },
      )
    }
  }

  fun addCashTransaction(
    type: TransactionType,
    category: String,
    amount: Long,
    note: String,
    dateMillis: Long,
    receiptBase64: String? = null,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      onDone(Result.failure(IllegalStateException("Mode Lihat Saja tidak dapat menambah data.")))
      return
    }
    val year = _selectedYear.value
    val month = _selectedMonth.value
    viewModelScope.launch {
      _isMutating.value = true
      val res =
        repository.addCashTransaction(
          year = year,
          month = month,
          type = type,
          category = category,
          amount = amount,
          note = note,
          dateMillis = dateMillis,
          receiptBase64 = receiptBase64,
        )
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Transaksi ${type.label} berhasil disimpan.")
      }
      onDone(res)
    }
  }

  fun updateCashTransaction(
    tx: CashTransaction,
    newReceiptBase64: String? = null,
    removeReceipt: Boolean = false,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val year = _selectedYear.value
    val month = _selectedMonth.value
    viewModelScope.launch {
      _isMutating.value = true
      val res =
        repository.updateOrDeleteCashTransaction(
          year = year,
          month = month,
          txId = tx.txId,
          updatedTx = tx,
          newReceiptBase64 = newReceiptBase64,
          removeReceipt = removeReceipt,
        )
      _isMutating.value = false
      if (res.isSuccess) _snackbarEvents.tryEmit("Mutasi kas diperbarui.")
      onDone(res)
    }
  }

  fun deleteCashTransaction(txId: String) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val year = _selectedYear.value
    val month = _selectedMonth.value
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updateOrDeleteCashTransaction(year, month, txId, null)
      _isMutating.value = false
      res.fold(
        onSuccess = { _snackbarEvents.tryEmit("Transaksi berhasil dihapus.") },
        onFailure = { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus transaksi.") },
      )
    }
  }

  fun fetchReceiptImage(assetId: String, onDone: (Result<String?>) -> Unit) {
    viewModelScope.launch {
      onDone(repository.fetchReceiptImage(assetId))
    }
  }

  fun fetchPreviousYearBalance(onDone: (Result<Long?>) -> Unit) {
    val targetYear = _selectedYear.value
    viewModelScope.launch {
      onDone(repository.fetchPreviousYearEndingBalance(targetYear))
    }
  }

  fun updateOpeningBalance(amount: Long, onDone: (Result<Unit>) -> Unit) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val year = _selectedYear.value
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updateOpeningBalance(year, amount)
      _isMutating.value = false
      if (res.isSuccess) _snackbarEvents.tryEmit("Saldo awal tahun $year diperbarui.")
      onDone(res)
    }
  }

  fun updateMonthlyFee(newFee: Long, onDone: (Result<Unit>) -> Unit) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updateMonthlyFee(newFee)
      _isMutating.value = false
      if (res.isSuccess) _snackbarEvents.tryEmit("Tarif iuran bulanan diperbarui.")
      onDone(res)
    }
  }

  fun updatePaymentInfo(
    info: PaymentInfo,
    newQrisBase64: String?,
    removeQris: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updatePaymentInfo(info, newQrisBase64, removeQris)
      _isMutating.value = false
      if (res.isSuccess) _snackbarEvents.tryEmit("Info rekening & QRIS berhasil disimpan.")
      onDone(res)
    }
  }

  fun syncInstalledBuildIfNewerTreasurer(
    ledgerConfig: LedgerConfig,
    installedVersionCode: Int,
    installedVersionName: String,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val ciRepo = GithubReleaseChecker.normalizeRepo(BuildConfig.GITHUB_REPO)
    val syncKey = "$installedVersionCode:$ciRepo"
    if (syncedVersionKey == syncKey) return
    syncedVersionKey = syncKey

    val installedLong = installedVersionCode.toLong()
    val currentCloud = ledgerConfig.parsedAppUpdate()
    val needsVersionBump = installedLong > currentCloud.latestVersionCode
    val needsRepoFill = ciRepo.isNotBlank() && currentCloud.githubRepo.isBlank()

    if (needsVersionBump || needsRepoFill) {
      val nextRepo = currentCloud.githubRepo.ifBlank { ciRepo }
      val normalizedExisting = GithubReleaseChecker.normalizeDirectUrl(currentCloud.downloadUrl)
      val nextUrl =
        when {
          GithubReleaseChecker.isDirectApkUrl(normalizedExisting) -> normalizedExisting
          _liveGithubRelease.value?.apkDownloadUrl?.startsWith("https://") == true ->
            _liveGithubRelease.value!!.apkDownloadUrl
          else -> ""
        }
      val updated =
        currentCloud.copy(
          latestVersionCode = maxOf(installedLong, currentCloud.latestVersionCode),
          latestVersionName =
            if (needsVersionBump || currentCloud.latestVersionName.isBlank()) installedVersionName
            else currentCloud.latestVersionName,
          downloadUrl = nextUrl,
          githubRepo = nextRepo,
          releaseNotes =
            currentCloud.releaseNotes.ifBlank {
              "Pembaruan aplikasi Kas Blok D1 versi $installedVersionName."
            },
        )
      viewModelScope.launch {
        val res = repository.updateAppUpdateInfo(updated)
        if (res.isSuccess && needsVersionBump) {
          _snackbarEvents.tryEmit("Versi baru v$installedVersionName otomatis disinkronkan ke seluruh warga.")
        }
      }
    }
  }

  fun autoCheckGithubUpdateIfNeeded(ledgerConfig: LedgerConfig) {
    if (didAutoCheckUpdate) return
    val repo =
      GithubReleaseChecker.resolveEffectiveRepo(
        cloudInfo = ledgerConfig.parsedAppUpdate(),
        buildConfigRepo = BuildConfig.GITHUB_REPO,
      )
    if (repo.isBlank()) return
    didAutoCheckUpdate = true
    viewModelScope.launch {
      when (val res = GithubReleaseChecker.fetchLatestRelease(repo)) {
        is GithubReleaseCheckResult.Success -> _liveGithubRelease.value = res.release
        is GithubReleaseCheckResult.RepoUnavailable,
        is GithubReleaseCheckResult.Error -> Unit
      }
    }
  }

  fun checkAppUpdateNow(ledgerConfig: LedgerConfig) {
    if (_isCheckingUpdate.value) return
    val cloud = ledgerConfig.parsedAppUpdate()
    val repo =
      GithubReleaseChecker.resolveEffectiveRepo(
        cloudInfo = cloud,
        buildConfigRepo = BuildConfig.GITHUB_REPO,
      )
    if (repo.isBlank()) {
      val hasCloudUpdate =
        cloud.isUpdateAvailable(
          installedVersionCode = BuildConfig.VERSION_CODE,
          installedVersionName = BuildConfig.VERSION_NAME,
          installedCiBuildNumber = BuildConfig.CI_BUILD_NUMBER,
        )
      val msg =
        if (hasCloudUpdate) {
          "Tersedia versi baru v${cloud.latestVersionName}. Ketuk Unduh untuk memperbarui."
        } else {
          "Aplikasi Kas Blok D1 sudah versi terbaru (v${BuildConfig.VERSION_NAME})."
        }
      _updateCheckStatus.value = msg
      _snackbarEvents.tryEmit(msg)
      return
    }

    viewModelScope.launch {
      _isCheckingUpdate.value = true
      _updateCheckStatus.value = "Memeriksa rilis terbaru..."
      when (val res = GithubReleaseChecker.fetchLatestRelease(repo)) {
        is GithubReleaseCheckResult.Success -> {
          _liveGithubRelease.value = res.release
          val merged =
            GithubReleaseChecker.mergeUpdateSources(
              cloudInfo = cloud,
              githubRelease = res.release,
              installedVersionCode = BuildConfig.VERSION_CODE,
              installedVersionName = BuildConfig.VERSION_NAME,
              installedCiBuild = BuildConfig.CI_BUILD_NUMBER,
              buildConfigRepo = BuildConfig.GITHUB_REPO,
            )
          val remoteCi =
            if (merged.downloadUrl == res.release.apkDownloadUrl || merged.latestVersionName == res.release.versionName)
              res.release.ciBuildNumber
            else 0
          val hasUpdate =
            merged.isUpdateAvailable(
              installedVersionCode = BuildConfig.VERSION_CODE,
              installedVersionName = BuildConfig.VERSION_NAME,
              installedCiBuildNumber = BuildConfig.CI_BUILD_NUMBER,
              remoteCiBuildNumber = remoteCi,
            )
          val msg =
            if (hasUpdate) {
              "Tersedia versi baru v${merged.latestVersionName}! Ketuk Unduh Langsung APK untuk pasang."
            } else {
              "Sudah versi terbaru (v${BuildConfig.VERSION_NAME})."
            }
          _updateCheckStatus.value = msg
          _snackbarEvents.tryEmit(msg)
        }
        is GithubReleaseCheckResult.RepoUnavailable -> {
          val hasCloudUpdate =
            cloud.isUpdateAvailable(
              installedVersionCode = BuildConfig.VERSION_CODE,
              installedVersionName = BuildConfig.VERSION_NAME,
              installedCiBuildNumber = BuildConfig.CI_BUILD_NUMBER,
            )
          val msg =
            if (hasCloudUpdate) {
              "Tersedia versi baru v${cloud.latestVersionName} dari info Bendahara."
            } else {
              "Rilis GitHub ($repo) belum tersedia/privat. Gunakan link Google Drive cadangan bila perlu."
            }
          _updateCheckStatus.value = msg
          _snackbarEvents.tryEmit(msg)
        }
        is GithubReleaseCheckResult.Error -> {
          _updateCheckStatus.value = res.message
          _snackbarEvents.tryEmit(res.message)
        }
      }
      _isCheckingUpdate.value = false
    }
  }

  fun updateAppUpdateInfo(info: AppUpdateInfo, onDone: (Result<Unit>) -> Unit) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updateAppUpdateInfo(info)
      _isMutating.value = false
      if (res.isSuccess) _snackbarEvents.tryEmit("Info pembaruan aplikasi berhasil disimpan.")
      onDone(res)
    }
  }

  fun deleteMyAccount(onDone: (Result<Unit>) -> Unit) {
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.deleteCurrentUserAccountData()
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Akun dan data profil pribadi Anda berhasil dihapus.")
      }
      onDone(res)
    }
  }

  fun updateTreasurerManagement(
    treasurerName: String,
    backupEmails: List<String>,
    claimPrimaryForSelf: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res =
        repository.updateTreasurerManagement(
          treasurerName = treasurerName,
          backupEmails = backupEmails,
          claimPrimaryForSelf = claimPrimaryForSelf,
        )
      _isMutating.value = false
      if (res.isSuccess) {
        val msg =
          if (claimPrimaryForSelf) "Akun ini kini menjadi Bendahara Utama & pengaturan disimpan."
          else "Pengaturan Bendahara & cadangan berhasil diperbarui."
        _snackbarEvents.tryEmit(msg)
      }
      onDone(res)
    }
  }

  fun updateResidentContact(
    houseId: String,
    newName: String,
    newPhone: String,
    resetOwnerLock: Boolean = false,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updateResidentContact(houseId, newName, newPhone, resetOwnerLock)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Data kontak $houseId ($newName) berhasil diperbarui.")
      }
      onDone(res)
    }
  }

  fun switchHouseTenant(
    houseId: String,
    newName: String,
    newPhone: String,
    oldPeriodLabel: String,
    oldNote: String,
    resetOwnerLock: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res =
        repository.switchHouseTenant(
          houseId = houseId,
          newName = newName,
          newPhone = newPhone,
          oldPeriodLabel = oldPeriodLabel,
          oldNote = oldNote,
          resetOwnerLock = resetOwnerLock,
        )
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit(
          "Pengontrak $houseId diganti ke $newName; nama & nomor HP sebelumnya tersimpan di riwayat."
        )
      }
      onDone(res)
    }
  }

  fun savePastTenantRecord(
    id: String?,
    houseId: String,
    residentName: String,
    phone: String,
    periodLabel: String,
    note: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res =
        repository.saveTenantHistoryRecord(
          id = id,
          houseId = houseId,
          residentName = residentName,
          phone = phone,
          periodLabel = periodLabel,
          note = note,
        )
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Riwayat pengontrak $houseId ($residentName) berhasil disimpan.")
      }
      onDone(res)
    }
  }

  fun deleteTenantHistoryRecord(recordId: String) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.deleteTenantHistoryRecord(recordId)
      _isMutating.value = false
      res.fold(
        onSuccess = { _snackbarEvents.tryEmit("Catatan riwayat pengontrak dihapus.") },
        onFailure = { _snackbarEvents.tryEmit(it.localizedMessage ?: "Gagal menghapus riwayat pengontrak.") },
      )
    }
  }

  fun updateSelfHousePhone(
    houseId: String,
    newPhone: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    val role = _sessionRole.value
    if (role !is SessionRole.Warga || role.houseId != houseId) {
      onDone(Result.failure(IllegalStateException("Anda hanya dapat mengedit nomor rumah yang sedang dipilih.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.updateSelfHousePhone(houseId, newPhone)
      _isMutating.value = false
      if (res.isSuccess) {
        _snackbarEvents.tryEmit("Nomor telepon rumah $houseId berhasil disimpan.")
      }
      onDone(res)
    }
  }

  fun saveAnnouncement(
    id: String?,
    title: String,
    body: String,
    category: String,
    pinned: Boolean,
    authorName: String,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.saveAnnouncement(id, title, body, category, pinned, authorName)
      _isMutating.value = false
      if (res.isSuccess) _snackbarEvents.tryEmit("Pengumuman warga dipublikasikan.")
      onDone(res)
    }
  }

  fun deleteAnnouncement(id: String) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.deleteAnnouncement(id)
      _isMutating.value = false
      res.fold(
        onSuccess = { _snackbarEvents.tryEmit("Pengumuman dihapus.") },
        onFailure = { _snackbarEvents.tryEmit(it.localizedMessage ?: "Gagal menghapus pengumuman.") },
      )
    }
  }

  fun checkBundledMigration(context: Context) {
    _hasBundledMigration.value =
      AppsScriptSyncClient.loadBundledMigrationAssetIfPresent(context) != null
  }

  fun resetMigrationState() {
    _migrationUiState.value = MigrationUiState.Idle
    _relationalCsvTables.value = emptyMap()
  }

  fun clearRelationalCsvTables() {
    _relationalCsvTables.value = emptyMap()
    if (_migrationUiState.value is MigrationUiState.Error) {
      _migrationUiState.value = MigrationUiState.Idle
    }
  }

  fun loadMigrationFromBundledAsset(
    context: Context,
    fallbackYear: Int,
    ledgerConfig: LedgerConfig,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    val raw = AppsScriptSyncClient.loadBundledMigrationAssetIfPresent(context)
    if (raw == null) {
      _migrationUiState.value = MigrationUiState.Error("Data awal Okt–Nov 2026 tidak ditemukan di aplikasi.")
      return
    }
    loadMigrationFromTextOrCsv(
      rawText = raw,
      sourceLabel = "Data Okt–Nov 2026",
      fallbackYear = fallbackYear,
      ledgerConfig = ledgerConfig,
    )
  }

  fun fetchMigrationFromAppsScript(
    context: Context,
    url: String,
    fallbackYear: Int,
    ledgerConfig: LedgerConfig,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      _migrationUiState.value =
        MigrationUiState.Error("Hanya Bendahara yang dapat menarik data migrasi.")
      return
    }
    val cleanUrl = url.trim()
    if (!cleanUrl.startsWith("https://")) {
      _migrationUiState.value =
        MigrationUiState.Error("Link Web App Apps Script wajib diawali https://.")
      return
    }
    viewModelScope.launch {
      _migrationUiState.value = MigrationUiState.Fetching("Menghubungi Google Apps Script...")
      val fetchRes = AppsScriptSyncClient.fetchFromAppsScript(cleanUrl)
      fetchRes.fold(
        onSuccess = { body ->
          AppsScriptSyncClient.saveUrl(context, cleanUrl)
          parseAndEmitMigrationBundle(
            rawText = body,
            sourceLabel = "Apps Script Web App",
            fallbackYear = fallbackYear,
            ledgerConfig = ledgerConfig,
          )
        },
        onFailure = { err ->
          _migrationUiState.value =
            MigrationUiState.Error(
              message = err.localizedMessage ?: "Gagal menghubungi server Apps Script.",
              showSnippetHint = true,
            )
        },
      )
    }
  }

  fun handleSelectedMigrationFiles(
    files: List<Pair<String, String>>,
    fallbackYear: Int,
    ledgerConfig: LedgerConfig,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      _migrationUiState.value =
        MigrationUiState.Error("Hanya Bendahara yang dapat mengimpor data kas.")
      return
    }
    if (files.isEmpty()) return

    val detectedRelational = linkedMapOf<RelationalCsvTable, String>()
    val ignoredAuthNames = mutableListOf<String>()
    val standaloneFiles = mutableListOf<Pair<String, String>>()

    for ((name, text) in files) {
      val rel = SpreadsheetMigrationParser.detectRelationalTable(text)
      if (rel != null) {
        detectedRelational[rel] = text
        continue
      }
      val ignored = SpreadsheetMigrationParser.detectUnsupportedAuthOrLogTable(text)
      if (ignored != null) {
        ignoredAuthNames.add(ignored)
        continue
      }
      standaloneFiles.add(name to text)
    }

    if (detectedRelational.isNotEmpty()) {
      val combined = _relationalCsvTables.value + detectedRelational
      _relationalCsvTables.value = combined
      _migrationUiState.value = MigrationUiState.Idle
      val hasHouses = RelationalCsvTable.HOUSES in combined
      val readyForAutoPreview =
        (files.size > 1 && hasHouses) ||
          (combined.size == 1 && RelationalCsvTable.EXPENSES in combined && files.size == 1)
      if (readyForAutoPreview) {
        processStagedRelationalCsv(fallbackYear, ledgerConfig)
      }
      return
    }

    if (standaloneFiles.isNotEmpty()) {
      val (name, text) = standaloneFiles.first()
      parseAndEmitMigrationBundle(
        rawText = text,
        sourceLabel = "File $name",
        fallbackYear = fallbackYear,
        ledgerConfig = ledgerConfig,
      )
      return
    }

    if (ignoredAuthNames.isNotEmpty()) {
      _migrationUiState.value =
        MigrationUiState.Error(
          "File (${ignoredAuthNames.distinct().joinToString(", ")}) hanya berisi data login/log web lama dan tidak perlu dimasukkan ke Kas Blok D1."
        )
    }
  }

  fun processStagedRelationalCsv(
    fallbackYear: Int,
    ledgerConfig: LedgerConfig,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      _migrationUiState.value =
        MigrationUiState.Error("Hanya Bendahara yang dapat mengimpor data kas.")
      return
    }
    val staged = _relationalCsvTables.value
    try {
      val baseResidents =
        BlokD1Directory.defaultResidentMap.toMutableMap().apply { putAll(ledgerConfig.residents) }
      val bundle =
        SpreadsheetMigrationParser.parseRelationalCsvTables(
          tables = staged,
          fallbackYear = fallbackYear,
          baseResidents = baseResidents,
          basePhones = ledgerConfig.residentPhones,
          defaultMonthlyFee = ledgerConfig.monthlyFee,
          sourceLabel = "Multi-File CSV (${staged.size} tabel)",
        )
      _migrationUiState.value = MigrationUiState.PreviewReady(bundle)
    } catch (e: SpreadsheetParseException) {
      _migrationUiState.value =
        MigrationUiState.Error(
          message = e.message ?: "Tabel CSV belum lengkap atau tidak dapat digabung.",
          showSnippetHint = e.showSnippetHint,
        )
    } catch (e: Exception) {
      _migrationUiState.value =
        MigrationUiState.Error(
          message = e.localizedMessage ?: "Gagal memproses gabungan tabel CSV.",
          showSnippetHint = false,
        )
    }
  }

  fun loadMigrationFromTextOrCsv(
    rawText: String,
    sourceLabel: String,
    fallbackYear: Int,
    ledgerConfig: LedgerConfig,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      _migrationUiState.value =
        MigrationUiState.Error("Hanya Bendahara yang dapat mengimpor data kas.")
      return
    }
    parseAndEmitMigrationBundle(
      rawText = rawText,
      sourceLabel = sourceLabel,
      fallbackYear = fallbackYear,
      ledgerConfig = ledgerConfig,
    )
  }

  private fun parseAndEmitMigrationBundle(
    rawText: String,
    sourceLabel: String,
    fallbackYear: Int,
    ledgerConfig: LedgerConfig,
  ) {
    try {
      val baseResidents =
        BlokD1Directory.defaultResidentMap.toMutableMap().apply { putAll(ledgerConfig.residents) }
      val bundle =
        SpreadsheetMigrationParser.parseRawPayload(
          rawInput = rawText,
          fallbackYear = fallbackYear,
          baseResidents = baseResidents,
          basePhones = ledgerConfig.residentPhones,
          defaultMonthlyFee = ledgerConfig.monthlyFee,
          sourceLabel = sourceLabel,
        )
      _migrationUiState.value = MigrationUiState.PreviewReady(bundle)
    } catch (e: SpreadsheetParseException) {
      _migrationUiState.value =
        MigrationUiState.Error(
          message = e.message ?: "Format data Spreadsheet tidak dikenali.",
          showSnippetHint = e.showSnippetHint,
        )
    } catch (e: Exception) {
      _migrationUiState.value =
        MigrationUiState.Error(
          message = e.localizedMessage ?: "Gagal memproses data Spreadsheet.",
          showSnippetHint = false,
        )
    }
  }

  fun syncDefaultDirectoryToCloud(
    onDone: (Result<BlokD1Directory.DirectorySyncPlan>) -> Unit = {},
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) return
    viewModelScope.launch {
      _isMutating.value = true
      val res = repository.syncDefaultDirectoryToCloud()
      _isMutating.value = false
      res.fold(
        onSuccess = { plan ->
          val msg =
            if (plan.changedHousesCount == 0) {
              "Direktori 21 kontak warga sudah lengkap di cloud."
            } else {
              "Sinkronisasi berhasil: ${plan.missingPhonesFilledCount} no. HP & ${plan.namesMergedCount} nama warga diperbarui."
            }
          _snackbarEvents.tryEmit(msg)
        },
        onFailure = { err ->
          _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyinkronkan direktori kontak warga.")
        },
      )
      onDone(res)
    }
  }

  fun applySpreadsheetMigration(
    bundle: SpreadsheetMigrationBundle,
    onDone: (Result<Unit>) -> Unit,
  ) {
    if (_sessionRole.value !is SessionRole.Bendahara) {
      onDone(Result.failure(IllegalStateException("Hanya Bendahara yang dapat menimpa data kas.")))
      return
    }
    viewModelScope.launch {
      _isMutating.value = true
      _migrationUiState.value =
        MigrationUiState.Applying(
          if (bundle.contactsOnly) {
            "Menyimpan direktori nama & nomor HP warga ke cloud..."
          } else {
            "Menyimpan ${bundle.years.size} tahun data ke cloud..."
          }
        )
      val res = repository.applySpreadsheetMigration(bundle)
      _isMutating.value = false
      res.fold(
        onSuccess = {
          if (!bundle.contactsOnly) {
            bundle.years.lastOrNull()?.let { _selectedYear.value = it.year }
          }
          _migrationUiState.value = MigrationUiState.Idle
          _relationalCsvTables.value = emptyMap()
          if (bundle.contactsOnly) {
            _snackbarEvents.tryEmit(
              "Direktori kontak warga tersimpan (${bundle.residents.size} rumah · ${bundle.residentPhones.size} no. HP)."
            )
          } else {
            val yearRange =
              if (bundle.years.size == 1) "tahun ${bundle.years.first().year}"
              else "${bundle.years.size} tahun (${bundle.years.first().year}–${bundle.years.last().year})"
            _snackbarEvents.tryEmit(
              "Migrasi $yearRange berhasil (${bundle.totalTransactionsCount} catatan iuran & mutasi)."
            )
          }
        },
        onFailure = { err ->
          _migrationUiState.value =
            MigrationUiState.Error(err.localizedMessage ?: "Gagal menyimpan migrasi ke Firestore.")
        },
      )
      onDone(res)
    }
  }

  private companion object {
    const val TAG = "TreasuryVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
