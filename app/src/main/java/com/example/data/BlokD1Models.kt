package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.security.SecureRandom

object BlokD1Directory {
  const val LEDGER_ID = "blok-d1"
  const val DEFAULT_LEDGER_TITLE = "Kas Warga Blok D1"
  const val MONTHLY_FEE_IDR = 10_000L
  const val QRIS_ASSET_ID = "qris_main"
  const val SUPER_ADMIN_EMAIL = "dlirih27@gmail.com"

  val defaultResidents: List<Pair<String, String>> = listOf(
    "D1-01" to "Loyo",
    "D1-02" to "Wahyu",
    "D1-03" to "Pakde Qomar",
    "D1-04" to "Ardi",
    "D1-05" to "Vero",
    "D1-06" to "Rahes / Tadi",
    "D1-07" to "Hafis / Hadi (Ayah Salma)",
    "D1-08" to "Abdul",
    "D1-09" to "Rosul / Abah Sila",
    "D1-10" to "Hendri",
    "D1-11" to "Juned",
    "D1-12" to "Rey (Ayah Rey)",
    "D1-13" to "Rasyid",
    "D1-14" to "Maman",
    "D1-15" to "Wito",
    "D1-16" to "Abas",
    "D1-17" to "Pak Sigit / Bapak Enggar",
    "D1-18" to "Ayah Tasya",
    "D1-19" to "Irfan (Om Scoopy Merah)",
    "D1-20" to "Arif / Tante Saroh",
    "D1-21" to "Mblon",
  )

  val defaultResidentPhones: List<Pair<String, String>> = listOf(
    "D1-01" to "082226944009",
    "D1-02" to "0822298988375",
    "D1-03" to "0895615723729",
    "D1-04" to "088808702645",
    "D1-05" to "081251828041",
    "D1-06" to "082310886790",
    "D1-07" to "088223767874",
    "D1-08" to "085694698042",
    "D1-09" to "0895345866700",
    "D1-10" to "089612426372",
    "D1-11" to "085718531044",
    "D1-12" to "08872394854",
    "D1-13" to "+6289667867344",
    "D1-14" to "085215142426",
    "D1-15" to "085778842880",
    "D1-16" to "083871999473",
    "D1-17" to "081262192193",
    "D1-18" to "081386604430",
    "D1-19" to "083139979745",
    "D1-20" to "08972071877",
    "D1-21" to "08990037276",
  )

  val defaultResidentMap: Map<String, String> = defaultResidents.toMap()

  val defaultResidentPhoneMap: Map<String, String> = defaultResidentPhones.toMap()

  private val unmergedLegacyNames: Map<String, Set<String>> = mapOf(
    "D1-06" to setOf("rahes", "tadi"),
    "D1-07" to setOf("hafis", "hadi", "ayah salma"),
    "D1-09" to setOf("rosul", "abah sila"),
    "D1-12" to setOf("rey", "ayah rey"),
    "D1-17" to setOf("bapak enggar", "pak sigit"),
    "D1-19" to setOf("irfan", "om scoopy merah"),
    "D1-20" to setOf("saroh", "tante saroh", "arif"),
  )

  val houseIds: List<String> = defaultResidents.map { it.first }

  data class DirectorySyncPlan(
    val updatedResidents: Map<String, String>,
    val updatedPhones: Map<String, String>,
    val changedHousesCount: Int,
    val missingPhonesFilledCount: Int,
    val namesMergedCount: Int,
  )

  fun computeDirectorySyncPlan(config: LedgerConfig): DirectorySyncPlan {
    val nextResidents = LinkedHashMap<String, String>()
    val nextPhones = LinkedHashMap<String, String>(config.residentPhones)
    var changedHouses = 0
    var phonesFilled = 0
    var namesMerged = 0

    for (houseId in houseIds) {
      val currentName = config.residents[houseId].orEmpty().trim()
      val targetName = defaultResidentMap[houseId] ?: houseId
      val legacySet = unmergedLegacyNames[houseId].orEmpty()
      val shouldUpdateName =
        currentName.isBlank() ||
          (currentName.lowercase() in legacySet && !currentName.equals(targetName, ignoreCase = true))
      val resolvedName = if (shouldUpdateName) targetName else currentName
      nextResidents[houseId] = resolvedName

      val currentPhone = config.residentPhones[houseId].orEmpty().trim()
      val targetPhone = defaultResidentPhoneMap[houseId].orEmpty()
      val shouldFillPhone = currentPhone.isBlank() && targetPhone.isNotBlank()
      if (shouldFillPhone) {
        nextPhones[houseId] = targetPhone
      }

      if (shouldUpdateName) namesMerged++
      if (shouldFillPhone) phonesFilled++
      if (shouldUpdateName || shouldFillPhone) changedHouses++
    }

    return DirectorySyncPlan(
      updatedResidents = nextResidents,
      updatedPhones = nextPhones,
      changedHousesCount = changedHouses,
      missingPhonesFilledCount = phonesFilled,
      namesMergedCount = namesMerged,
    )
  }

  val monthNamesShort = listOf(
    "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
    "Jul", "Agt", "Sep", "Okt", "Nov", "Des",
  )

  val monthNamesFull = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember",
  )

  val expenseCategories = listOf(
    "Kebersihan",
    "Keamanan",
    "Perbaikan",
    "Sosial & Acara",
    "Operasional",
  )

  val otherIncomeCategories = listOf(
    "Sumbangan Warga",
    "Dana Kegiatan",
    "Bunga / Lainnya",
  )

  val announcementCategories = listOf(
    "Info",
    "Kegiatan",
    "Keamanan",
    "Iuran",
  )

  fun formatMonthKey(year: Int, month: Int): String =
    "%04d-%02d".format(year, month.coerceIn(1, 12))
}

enum class TransactionType(val label: String) {
  DUES("Iuran Warga"),
  OTHER_INCOME("Pemasukan Lain"),
  EXPENSE("Pengeluaran");

  companion object {
    fun fromRaw(raw: String?): TransactionType =
      entries.firstOrNull { it.name == raw } ?: EXPENSE
  }
}

sealed interface SessionRole {
  data object Unselected : SessionRole
  data class Warga(val houseId: String, val residentName: String) : SessionRole
  data object Bendahara : SessionRole
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

sealed interface AccessCheckResult {
  data class Granted(
    val ledgerConfig: LedgerConfig,
    val myRegistration: HouseRegistration? = null,
  ) : AccessCheckResult
  data class NeedsHouseSelection(val prefillName: String = "") : AccessCheckResult
  data class Blocked(val registration: HouseRegistration) : AccessCheckResult
}

data class PaymentInfo(
  val bankName: String = "",
  val accountNumber: String = "",
  val accountHolder: String = "",
  val ewalletNote: String = "",
  val hasQris: Boolean = false,
) {
  val isConfigured: Boolean
    get() =
      bankName.isNotBlank() ||
        accountNumber.isNotBlank() ||
        ewalletNote.isNotBlank() ||
        hasQris

  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "bankName" to bankName.trim(),
      "accountNumber" to accountNumber.trim(),
      "accountHolder" to accountHolder.trim(),
      "ewalletNote" to ewalletNote.trim(),
      "hasQris" to hasQris,
    )

  companion object {
    fun fromMap(map: Map<String, Any?>?): PaymentInfo {
      if (map == null) return PaymentInfo()
      return PaymentInfo(
        bankName = map["bankName"] as? String ?: "",
        accountNumber = map["accountNumber"] as? String ?: "",
        accountHolder = map["accountHolder"] as? String ?: "",
        ewalletNote = map["ewalletNote"] as? String ?: "",
        hasQris = map["hasQris"] as? Boolean ?: false,
      )
    }
  }
}

data class NotificationSettings(
  val ntfyEnabled: Boolean = false,
  val ntfyTopic: String = "",
  val updatedBy: String = "",
)

data class AppUpdateInfo(
  val latestVersionCode: Long = 0L,
  val latestVersionName: String = "",
  val downloadUrl: String = "",
  val releaseNotes: String = "",
  val githubRepo: String = "",
  val updatedAtMillis: Long = 0L,
) {
  fun isUpdateAvailable(
    installedVersionCode: Int,
    installedVersionName: String = "",
    installedCiBuildNumber: Int = 0,
    remoteCiBuildNumber: Int = 0,
  ): Boolean {
    if (latestVersionName.isBlank() && latestVersionCode <= 0L) return false
    if (latestVersionCode > installedVersionCode.toLong()) return true
    if (latestVersionCode > 0L && latestVersionCode < installedVersionCode.toLong()) return false
    val verCmp = compareSemanticVersions(latestVersionName, installedVersionName)
    if (verCmp != 0) return verCmp > 0
    if (installedCiBuildNumber > 0 && remoteCiBuildNumber > installedCiBuildNumber) return true
    return false
  }

  fun isValidHttpsUrl(): Boolean {
    val clean = downloadUrl.trim()
    return clean.isEmpty() || clean.startsWith("https://")
  }

  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "latestVersionCode" to latestVersionCode,
      "latestVersionName" to latestVersionName.trim().take(24),
      "downloadUrl" to downloadUrl.trim().take(300),
      "releaseNotes" to releaseNotes.trim().take(300),
      "githubRepo" to GithubReleaseChecker.normalizeRepo(githubRepo).take(100),
      "updatedAtMillis" to updatedAtMillis,
    )

  companion object {
    fun compareSemanticVersions(remote: String, installed: String): Int {
      val cleanRemote = remote.trim().removePrefix("v").removePrefix("V")
      val cleanInstalled = installed.trim().removePrefix("v").removePrefix("V")
      if (cleanRemote.isBlank() || cleanInstalled.isBlank()) return 0
      val rParts = cleanRemote.split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
      val iParts = cleanInstalled.split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
      if (rParts.isEmpty() || iParts.isEmpty()) return 0
      val maxLen = maxOf(rParts.size, iParts.size)
      for (idx in 0 until maxLen) {
        val rv = rParts.getOrElse(idx) { 0 }
        val iv = iParts.getOrElse(idx) { 0 }
        if (rv != iv) return rv.compareTo(iv)
      }
      return 0
    }

    fun fromMap(map: Map<String, Any?>?): AppUpdateInfo {
      if (map == null) return AppUpdateInfo()
      return AppUpdateInfo(
        latestVersionCode = (map["latestVersionCode"] as? Number)?.toLong() ?: 0L,
        latestVersionName = map["latestVersionName"] as? String ?: "",
        downloadUrl = map["downloadUrl"] as? String ?: "",
        releaseNotes = map["releaseNotes"] as? String ?: "",
        githubRepo = map["githubRepo"] as? String ?: "",
        updatedAtMillis = (map["updatedAtMillis"] as? Number)?.toLong() ?: 0L,
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class LedgerConfig(
  @DocumentId val id: String = "",
  val title: String = BlokD1Directory.DEFAULT_LEDGER_TITLE,
  val monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  val treasurerUid: String = "",
  val treasurerEmail: String? = null,
  val treasurerName: String = "Bendahara Blok D1",
  val backupTreasurerEmails: List<String> = emptyList(),
  val backupTreasurerUids: List<String> = emptyList(),
  val pinHash: String = "",
  val pinSalt: String = "",
  val pinConfigured: Boolean = false,
  val memberUids: List<String> = emptyList(),
  val residents: Map<String, String> = BlokD1Directory.defaultResidentMap,
  val residentPhones: Map<String, String> = emptyMap(),
  val houseOwnerUids: Map<String, String> = emptyMap(),
  val houseOwnerEmails: Map<String, String> = emptyMap(),
  val phoneEditHouseId: String = "",
  val paymentInfo: Map<String, Any?> = emptyMap(),
  val appUpdate: Map<String, Any?> = emptyMap(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun orderedResidents(): List<Pair<String, String>> =
    BlokD1Directory.houseIds.map { houseId ->
      houseId to (residents[houseId] ?: BlokD1Directory.defaultResidentMap[houseId] ?: houseId)
    }

  fun phoneFor(houseId: String): String = residentPhones[houseId].orEmpty()

  fun ownerUidFor(houseId: String): String = houseOwnerUids[houseId].orEmpty()

  fun ownerEmailFor(houseId: String): String = houseOwnerEmails[houseId].orEmpty()

  fun ownedHouseIdFor(uid: String): String? =
    if (uid.isBlank()) null
    else houseOwnerUids.entries.firstOrNull { it.value == uid }?.key

  fun canResidentEditHousePhone(houseId: String, uid: String): Boolean {
    val owner = ownerUidFor(houseId)
    return uid.isNotBlank() && owner == uid
  }

  fun parsedPaymentInfo(): PaymentInfo = PaymentInfo.fromMap(paymentInfo)

  fun parsedAppUpdate(): AppUpdateInfo = AppUpdateInfo.fromMap(appUpdate)

  fun isUserAuthorizedTreasurer(uid: String, email: String?): Boolean {
    if (uid.isNotBlank() && (treasurerUid == uid || uid in backupTreasurerUids)) return true
    if (!email.isNullOrBlank()) {
      val norm = email.trim().lowercase()
      if (norm == BlokD1Directory.SUPER_ADMIN_EMAIL) return true
      if (norm in backupTreasurerEmails.map { it.lowercase() }) return true
    }
    return false
  }
}

@Keep
@IgnoreExtraProperties
data class YearlyLedgerSummary(
  @DocumentId val id: String = "",
  val year: Long = 2026L,
  val openingBalance: Long = 0L,
  val duesMonths: Map<String, List<Long>> = emptyMap(),
  val monthlyIncome: Map<String, Long> = emptyMap(),
  val monthlyExpense: Map<String, Long> = emptyMap(),
  val categoryExpenses: Map<String, Long> = emptyMap(),
  val totalDuesIncome: Long = 0L,
  val totalOtherIncome: Long = 0L,
  val totalExpense: Long = 0L,
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val totalIncome: Long
    get() = totalDuesIncome + totalOtherIncome

  val currentBalance: Long
    get() = openingBalance + totalIncome - totalExpense

  fun isHousePaid(houseId: String, month: Int): Boolean =
    duesMonths[houseId]?.any { it.toInt() == month } == true

  fun paidHousesCountForMonth(month: Int): Int =
    BlokD1Directory.houseIds.count { isHousePaid(it, month) }

  fun paidMonthsForHouse(houseId: String): Set<Int> =
    duesMonths[houseId]?.map { it.toInt() }?.toSet() ?: emptySet()
}

@Keep
@IgnoreExtraProperties
data class CashTransaction(
  val txId: String = "",
  val type: String = TransactionType.EXPENSE.name,
  val category: String = "Operasional",
  val amount: Long = 0L,
  val houseId: String = "",
  val residentName: String = "",
  val note: String = "",
  val hasReceipt: Boolean = false,
  val dateMillis: Long = 0L,
  val createdBy: String = "",
) {
  val parsedType: TransactionType
    get() = TransactionType.fromRaw(type)

  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "txId" to txId,
      "type" to type,
      "category" to category,
      "amount" to amount,
      "houseId" to houseId,
      "residentName" to residentName,
      "note" to note,
      "hasReceipt" to hasReceipt,
      "dateMillis" to dateMillis,
      "createdBy" to createdBy,
    )

  companion object {
    fun fromMap(map: Map<String, Any?>): CashTransaction =
      CashTransaction(
        txId = map["txId"] as? String ?: "",
        type = map["type"] as? String ?: TransactionType.EXPENSE.name,
        category = map["category"] as? String ?: "Operasional",
        amount = (map["amount"] as? Number)?.toLong() ?: 0L,
        houseId = map["houseId"] as? String ?: "",
        residentName = map["residentName"] as? String ?: "",
        note = map["note"] as? String ?: "",
        hasReceipt = map["hasReceipt"] as? Boolean ?: false,
        dateMillis = (map["dateMillis"] as? Number)?.toLong() ?: 0L,
        createdBy = map["createdBy"] as? String ?: "",
      )
  }
}

@Keep
@IgnoreExtraProperties
data class MonthlyTransactionsDoc(
  @DocumentId val id: String = "",
  val monthKey: String = "",
  val year: Long = 2026L,
  val month: Long = 1L,
  val transactions: List<Map<String, Any?>> = emptyList(),
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedTransactions(): List<CashTransaction> =
    transactions.map { CashTransaction.fromMap(it) }.sortedByDescending { it.dateMillis }
}

@Keep
@IgnoreExtraProperties
data class ReceiptImageDoc(
  @DocumentId val docId: String = "",
  val assetId: String = "",
  val imageBase64: String = "",
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BlockAnnouncement(
  @DocumentId val docId: String = "",
  val id: String = "",
  val title: String = "",
  val body: String = "",
  val category: String = "Info",
  val pinned: Boolean = false,
  val authorName: String = "Bendahara",
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val effectiveId: String
    get() = id.ifBlank { docId }
}

@Keep
@IgnoreExtraProperties
data class HouseTenantRecord(
  @DocumentId val docId: String = "",
  val id: String = "",
  val houseId: String = "",
  val residentName: String = "",
  val phone: String = "",
  val previousEmail: String = "",
  val periodLabel: String = "",
  val status: String = "ended",
  val movedInMillis: Long = 0L,
  val movedOutMillis: Long = 0L,
  val note: String = "",
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val effectiveId: String
    get() = id.ifBlank { docId }

  fun matchesQuery(normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    return residentName.lowercase().contains(normalizedQuery) ||
      phone.lowercase().contains(normalizedQuery) ||
      periodLabel.lowercase().contains(normalizedQuery) ||
      note.lowercase().contains(normalizedQuery) ||
      previousEmail.lowercase().contains(normalizedQuery)
  }
}

@Keep
@IgnoreExtraProperties
data class UserSessionProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val selectedRole: String = "warga",
  val selectedHouseId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AccessRequest(
  @DocumentId val id: String = "",
  val userId: String = "",
  val requesterEmail: String = "",
  val requesterName: String = "",
  val requestedHouseId: String = "",
  val status: String = "pending",
  val approvedHouseId: String = "",
  val reviewNote: String = "",
  val reviewedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isPending: Boolean get() = status == "pending"
  val isApproved: Boolean get() = status == "approved"
  val isRejected: Boolean get() = status == "rejected"
}

@Keep
@IgnoreExtraProperties
data class PublicTreasurySummary(
  @DocumentId val docId: String = "",
  val currentBalance: Long = 0L,
  val currentYear: Long = 2026L,
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class HouseRegistration(
  @DocumentId val docId: String = "",
  val userId: String = "",
  val email: String = "",
  val residentName: String = "",
  val houseId: String = "",
  val status: String = "active",
  val note: String = "",
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val effectiveId: String
    get() = docId.ifBlank { userId }

  val isActive: Boolean
    get() = status == "active"

  val isBlocked: Boolean
    get() = status == "blocked"
}

object PinSecurity {
  private val secureRandom = SecureRandom()

  fun generateSalt(): String {
    val bytes = ByteArray(16)
    secureRandom.nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun hashPin(pin: String, salt: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
    if (salt.isBlank() || expectedHash.length != 64) return false
    val candidate = hashPin(pin, salt)
    return MessageDigest.isEqual(
      candidate.toByteArray(Charsets.UTF_8),
      expectedHash.toByteArray(Charsets.UTF_8),
    )
  }
}

object PhoneFormat {
  fun sanitizeInput(raw: String): String {
    val trimmed = raw.trim()
    val hasPlus = trimmed.startsWith("+")
    val digits = trimmed.filter { it.isDigit() }.take(15)
    return if (hasPlus && digits.isNotEmpty()) "+$digits" else digits
  }

  fun isValidOrBlank(phone: String): Boolean {
    val clean = phone.trim()
    if (clean.isEmpty()) return true
    val digits = clean.filter { it.isDigit() }
    return digits.length in 8..15
  }

  fun toWhatsAppDigits(phone: String): String {
    val digits = phone.filter { it.isDigit() }
    return when {
      digits.startsWith("62") -> digits
      digits.startsWith("0") && digits.length > 1 -> "62${digits.drop(1)}"
      digits.startsWith("8") -> "62$digits"
      else -> digits
    }
  }
}
