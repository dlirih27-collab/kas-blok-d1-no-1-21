package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TreasuryRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Pengguna harus terverifikasi Google sebelum mengakses kas.")

  private val ledgerRef
    get() = db.collection("ledgers").document(BlokD1Directory.LEDGER_ID)

  private fun yearRef(year: Int) = ledgerRef.collection("years").document(year.toString())

  private fun monthRef(year: Int, month: Int) =
    ledgerRef.collection("months").document(BlokD1Directory.formatMonthKey(year, month))

  private fun receiptRef(assetId: String) = ledgerRef.collection("receipts").document(assetId)

  private fun announcementsCollection() = ledgerRef.collection("announcements")

  private fun announcementRef(id: String) = announcementsCollection().document(id)

  private fun userRef(uid: String) = db.collection("users").document(uid)

  private fun accessRequestsCollection() = db.collection("accessRequests")

  private fun accessRequestRef(uid: String) = accessRequestsCollection().document(uid)

  suspend fun checkOrBootstrapLedgerAccess(): Result<AccessCheckResult> {
    val path = ledgerRef.path
    return try {
      val uid = requireUserId()
      val existingSnapshot =
        try {
          ledgerRef.get().await()
        } catch (e: FirebaseFirestoreException) {
          if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return Result.success(AccessCheckResult.PendingApproval)
          } else {
            throw e
          }
        }

      if (!existingSnapshot.exists()) {
        val payload =
          mapOf(
            "title" to BlokD1Directory.DEFAULT_LEDGER_TITLE,
            "monthlyFee" to BlokD1Directory.MONTHLY_FEE_IDR,
            "treasurerUid" to "",
            "treasurerName" to "Bendahara Blok D1",
            "pinHash" to "",
            "pinSalt" to "",
            "pinConfigured" to false,
            "memberUids" to listOf(uid),
            "residents" to BlokD1Directory.defaultResidentMap,
            "houseOwnerUids" to emptyMap<String, String>(),
            "houseOwnerEmails" to emptyMap<String, String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ledgerRef.set(payload).await()
        val createdSnap = ledgerRef.get().await()
        val parsed =
          createdSnap.toObject(
            LedgerConfig::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ) ?: LedgerConfig()
        Result.success(AccessCheckResult.Granted(parsed))
      } else {
        val parsed =
          existingSnapshot.toObject(
            LedgerConfig::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ) ?: LedgerConfig()
        Result.success(AccessCheckResult.Granted(parsed))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  fun observeMyAccessRequest(): Flow<AccessRequest?> = flow {
    val uid = requireUserId()
    val ref = accessRequestRef(uid)
    emitAll(
      ref
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null
          else
            snapshot.toObject(
              AccessRequest::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.GET, ref.path)
          }
          throw error
        }
    )
  }

  fun observePendingAccessRequests(): Flow<List<AccessRequest>> = flow {
    val uid = requireUserId()
    val queryRef = accessRequestsCollection().whereEqualTo("status", "pending")
    emitAll(
      queryRef
        .snapshots()
        .map { query ->
          query.documents
            .mapNotNull { doc ->
              doc.toObject(
                AccessRequest::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            }
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.LIST, accessRequestsCollection().path)
          }
          throw error
        }
    )
  }

  suspend fun submitAccessRequest(houseId: String, residentName: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login Google."))
    val ref = accessRequestRef(uid)
    return try {
      val email =
        auth.currentUser?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
          ?: throw IllegalStateException("Email Google terverifikasi tidak ditemukan.")
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid." }
      val cleanName = residentName.trim().take(40)
      require(cleanName.length in 2..40) { "Nama penghuni minimal 2 karakter." }

      val existingSnap = ref.get().await()
      val createdAt = existingSnap.getTimestamp("createdAt")
      ref
        .set(
          mapOf(
            "userId" to uid,
            "requesterEmail" to email,
            "requesterName" to cleanName,
            "requestedHouseId" to houseId,
            "status" to "pending",
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun cancelMyAccessRequest(): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login Google."))
    val ref = accessRequestRef(uid)
    return try {
      val snap = ref.get().await()
      if (snap.exists()) {
        ref.delete().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun approveAccessRequest(
    request: AccessRequest,
    targetHouseId: String,
    useRequesterName: Boolean = false,
  ): Result<Unit> {
    val reqUid = request.userId.ifBlank { request.id }
    val reqRef = accessRequestRef(reqUid)
    return try {
      val reviewerUid = requireUserId()
      require(reqUid.isNotBlank()) { "Pengenal pengguna pemohon tidak valid." }
      require(targetHouseId in BlokD1Directory.houseIds) { "Nomor rumah tujuan tidak valid." }

      db.runTransaction { tx ->
          val ledgerSnap = tx.get(ledgerRef)
          val reqSnap = tx.get(reqRef)
          if (!ledgerSnap.exists()) throw IllegalStateException("Dokumen kas belum tersedia.")
          if (!reqSnap.exists()) throw IllegalStateException("Permintaan akses sudah dibatalkan pemohon.")

          val currentOwners = parseStringMap(ledgerSnap.get("houseOwnerUids")).toMutableMap()
          val currentOwnerEmails = parseStringMap(ledgerSnap.get("houseOwnerEmails")).toMutableMap()
          val currentResidents = parseStringMap(ledgerSnap.get("residents")).toMutableMap()
          if (currentResidents.isEmpty()) currentResidents.putAll(BlokD1Directory.defaultResidentMap)

          val treasurerUid = ledgerSnap.getString("treasurerUid").orEmpty()
          val backupUids =
            (ledgerSnap.get("backupTreasurerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
          val currentMembers =
            (ledgerSnap.get("memberUids") as? List<*>)?.filterIsInstance<String>()?.toMutableSet()
              ?: mutableSetOf()

          // Remove reqUid from any previous house so 1 Google account maps to 1 approved house
          val previousHouseOfRequester =
            currentOwners.entries.firstOrNull { it.value == reqUid && it.key != targetHouseId }?.key
          if (previousHouseOfRequester != null) {
            currentOwners.remove(previousHouseOfRequester)
            currentOwnerEmails.remove(previousHouseOfRequester)
          }

          val displacedOwnerUid = currentOwners[targetHouseId].orEmpty()
          currentOwners[targetHouseId] = reqUid
          val cleanEmail = request.requesterEmail.trim().lowercase()
          if (cleanEmail.isNotBlank()) {
            currentOwnerEmails[targetHouseId] = cleanEmail
          }

          if (displacedOwnerUid.isNotBlank() &&
            displacedOwnerUid != reqUid &&
            displacedOwnerUid != treasurerUid &&
            displacedOwnerUid !in backupUids &&
            displacedOwnerUid !in currentOwners.values
          ) {
            currentMembers.remove(displacedOwnerUid)
          }
          currentMembers.add(reqUid)

          val ledgerUpdates =
            mutableMapOf<String, Any>(
              "memberUids" to currentMembers.toList(),
              "houseOwnerUids" to currentOwners,
              "houseOwnerEmails" to currentOwnerEmails,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          val reqName = request.requesterName.trim()
          if (useRequesterName && reqName.length in 2..40) {
            currentResidents[targetHouseId] = reqName
            ledgerUpdates["residents"] = currentResidents
          }

          tx.update(ledgerRef, ledgerUpdates)
          tx.update(
            reqRef,
            mapOf(
              "status" to "approved",
              "approvedHouseId" to targetHouseId,
              "reviewNote" to "",
              "reviewedBy" to reviewerUid,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, reqRef.path)
      Result.failure(e)
    }
  }

  suspend fun rejectAccessRequest(request: AccessRequest, reason: String): Result<Unit> {
    val reqUid = request.userId.ifBlank { request.id }
    val reqRef = accessRequestRef(reqUid)
    return try {
      val reviewerUid = requireUserId()
      require(reqUid.isNotBlank()) { "Pengenal pemohon tidak valid." }
      reqRef
        .update(
          mapOf(
            "status" to "rejected",
            "approvedHouseId" to "",
            "reviewNote" to reason.trim().take(160),
            "reviewedBy" to reviewerUid,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
      Result.failure(e)
    }
  }

  fun observeLedgerConfig(): Flow<LedgerConfig?> = flow {
    val uid = requireUserId()
    val path = ledgerRef.path
    emitAll(
      ledgerRef
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null
          else
            snapshot.toObject(
              LedgerConfig::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeYearSummary(year: Int): Flow<YearlyLedgerSummary> = flow {
    val uid = requireUserId()
    val ref = yearRef(year)
    emitAll(
      ref
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) {
            YearlyLedgerSummary(id = year.toString(), year = year.toLong())
          } else {
            parseYearlySummary(snapshot, year)
          }
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.GET, ref.path)
          }
          throw error
        }
    )
  }

  fun observeMonthDoc(year: Int, month: Int): Flow<MonthlyTransactionsDoc> = flow {
    val uid = requireUserId()
    val ref = monthRef(year, month)
    val monthKey = BlokD1Directory.formatMonthKey(year, month)
    emitAll(
      ref
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) {
            MonthlyTransactionsDoc(
              id = monthKey,
              monthKey = monthKey,
              year = year.toLong(),
              month = month.toLong(),
            )
          } else {
            snapshot.toObject(
              MonthlyTransactionsDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: MonthlyTransactionsDoc(id = monthKey, monthKey = monthKey)
          }
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.GET, ref.path)
          }
          throw error
        }
    )
  }

  fun observeQrisImage(): Flow<String?> = flow {
    val uid = requireUserId()
    val ref = receiptRef(BlokD1Directory.QRIS_ASSET_ID)
    emitAll(
      ref
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null else snapshot.getString("imageBase64")
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.GET, ref.path)
          }
          throw error
        }
    )
  }

  fun observeAnnouncements(): Flow<List<BlockAnnouncement>> = flow {
    val uid = requireUserId()
    val col = announcementsCollection()
    emitAll(
      col
        .snapshots()
        .map { query ->
          query.documents
            .mapNotNull { doc ->
              doc.toObject(
                BlockAnnouncement::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            }
            .sortedWith(
              compareByDescending<BlockAnnouncement> { it.pinned }
                .thenByDescending { it.updatedAt?.seconds ?: 0L }
            )
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.LIST, col.path)
          }
          throw error
        }
    )
  }

  suspend fun fetchReceiptImage(assetId: String): Result<String?> {
    val ref = receiptRef(assetId)
    return try {
      requireUserId()
      val snap = ref.get().await()
      if (!snap.exists()) Result.success(null)
      else Result.success(snap.getString("imageBase64"))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, ref.path)
      Result.failure(e)
    }
  }

  private suspend fun upsertReceiptDoc(assetId: String, imageBase64: String, uid: String) {
    val ref = receiptRef(assetId)
    val existing = ref.get().await()
    val createdAt = existing.getTimestamp("createdAt")
    val payload =
      mapOf(
        "assetId" to assetId,
        "imageBase64" to imageBase64,
        "updatedBy" to uid,
        "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    ref.set(payload).await()
  }

  private suspend fun deleteReceiptDocIfPresent(assetId: String) {
    val ref = receiptRef(assetId)
    val snap = ref.get().await()
    if (snap.exists()) {
      ref.delete().await()
    }
  }

  suspend fun getUserSessionProfile(): UserSessionProfile? {
    val uid = auth.currentUser?.uid ?: return null
    return try {
      val snap = userRef(uid).get().await()
      if (!snap.exists()) null
      else
        snap.toObject(
          UserSessionProfile::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, userRef(uid).path)
      null
    }
  }

  suspend fun saveUserSessionProfile(role: String, houseId: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login"))
    val ref = userRef(uid)
    return try {
      require(role in listOf("warga", "bendahara")) { "Peran tidak valid" }
      val snap = ref.get().await()
      if (!snap.exists()) {
        ref
          .set(
            mapOf(
              "userId" to uid,
              "selectedRole" to role,
              "selectedHouseId" to houseId,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        ref
          .update(
            mapOf(
              "selectedRole" to role,
              "selectedHouseId" to houseId,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun setupOrUpdateTreasurerPin(newPin: String): Result<Unit> {
    val path = ledgerRef.path
    return try {
      val uid = requireUserId()
      val email = auth.currentUser?.email
      val displayName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Bendahara Blok D1"
      require(newPin.length == 6 && newPin.all { it.isDigit() }) {
        "PIN Bendahara harus terdiri dari 6 angka."
      }

      val snap = ledgerRef.get().await()
      val salt = PinSecurity.generateSalt()
      val hash = PinSecurity.hashPin(newPin, salt)

      if (!snap.exists()) {
        val payload =
          mapOf(
              "title" to BlokD1Directory.DEFAULT_LEDGER_TITLE,
              "monthlyFee" to BlokD1Directory.MONTHLY_FEE_IDR,
              "treasurerUid" to uid,
              "treasurerEmail" to email,
              "treasurerName" to displayName,
              "pinHash" to hash,
              "pinSalt" to salt,
              "pinConfigured" to true,
              "memberUids" to listOf(uid),
              "residents" to BlokD1Directory.defaultResidentMap,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        ledgerRef.set(payload).await()
      } else {
        val currentMembers =
          (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val updatedMembers = (currentMembers + uid).distinct()
        val existingTreasurerUid = snap.getString("treasurerUid").orEmpty()
        val updateMap =
          mutableMapOf<String, Any>(
            "pinHash" to hash,
            "pinSalt" to salt,
            "pinConfigured" to true,
            "memberUids" to updatedMembers,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (existingTreasurerUid.isBlank()) {
          updateMap["treasurerUid"] = uid
          if (!email.isNullOrBlank()) updateMap["treasurerEmail"] = email
          if (snap.getString("treasurerName").isNullOrBlank()) {
            updateMap["treasurerName"] = displayName
          }
        }
        ledgerRef.update(updateMap).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleHouseDues(
    year: Int,
    month: Int,
    houseId: String,
    residentName: String,
    markPaid: Boolean,
    monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  ): Result<Unit> {
    val yRef = yearRef(year)
    val mRef = monthRef(year, month)
    val monthKey = BlokD1Directory.formatMonthKey(year, month)
    return try {
      val uid = requireUserId()
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid" }
      require(month in 1..12) { "Bulan tidak valid" }

      db.runTransaction { tx ->
          val yearSnap = tx.get(yRef)
          val monthSnap = tx.get(mRef)

          val yearSummary =
            if (yearSnap.exists()) parseYearlySummary(yearSnap, year)
            else YearlyLedgerSummary(year = year.toLong())
          val yearCreatedAt = yearSnap.getTimestamp("createdAt")

          val monthDoc =
            if (monthSnap.exists()) {
              monthSnap.toObject(
                MonthlyTransactionsDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              ) ?: MonthlyTransactionsDoc(monthKey = monthKey, year = year.toLong(), month = month.toLong())
            } else {
              MonthlyTransactionsDoc(monthKey = monthKey, year = year.toLong(), month = month.toLong())
            }
          val monthCreatedAt = monthSnap.getTimestamp("createdAt")

          val currentMonths = yearSummary.duesMonths.toMutableMap()
          val houseMonths = currentMonths[houseId]?.map { it.toInt() }?.toMutableSet() ?: mutableSetOf()
          val currentTxs = monthDoc.parsedTransactions().toMutableList()
          val duesTxId = "dues_${year}_${month}_$houseId"

          if (markPaid) {
            if (!houseMonths.add(month)) {
              return@runTransaction
            }
            val newTx =
              CashTransaction(
                txId = duesTxId,
                type = TransactionType.DUES.name,
                category = "Iuran Warga",
                amount = monthlyFee,
                houseId = houseId,
                residentName = residentName,
                note = "Iuran ${BlokD1Directory.monthNamesFull[month - 1]} $year",
                hasReceipt = false,
                dateMillis = System.currentTimeMillis(),
                createdBy = uid,
              )
            currentTxs.removeAll { it.txId == duesTxId }
            currentTxs.add(0, newTx)
          } else {
            if (!houseMonths.remove(month)) {
              return@runTransaction
            }
            currentTxs.removeAll { it.txId == duesTxId }
          }

          if (houseMonths.isEmpty()) {
            currentMonths.remove(houseId)
          } else {
            currentMonths[houseId] = houseMonths.sorted().map { it.toLong() }
          }

          val updatedMonthIncome = yearSummary.monthlyIncome.toMutableMap()
          val updatedMonthExpense = yearSummary.monthlyExpense.toMutableMap()
          val monthIncomeSum =
            currentTxs
              .filter { it.parsedType != TransactionType.EXPENSE }
              .sumOf { it.amount }
          val monthExpenseSum =
            currentTxs
              .filter { it.parsedType == TransactionType.EXPENSE }
              .sumOf { it.amount }
          updatedMonthIncome[month.toString()] = monthIncomeSum
          updatedMonthExpense[month.toString()] = monthExpenseSum

          val totalDuesCount = currentMonths.values.sumOf { it.size.toLong() }
          val totalDuesIncome = totalDuesCount * monthlyFee

          val yearPayload =
            mutableMapOf<String, Any>(
              "year" to year.toLong(),
              "openingBalance" to yearSummary.openingBalance,
              "duesMonths" to currentMonths,
              "monthlyIncome" to updatedMonthIncome,
              "monthlyExpense" to updatedMonthExpense,
              "categoryExpenses" to yearSummary.categoryExpenses,
              "totalDuesIncome" to totalDuesIncome,
              "totalOtherIncome" to yearSummary.totalOtherIncome,
              "totalExpense" to yearSummary.totalExpense,
              "updatedBy" to uid,
              "createdAt" to (yearCreatedAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          tx.set(yRef, yearPayload)

          val monthPayload =
            mutableMapOf<String, Any>(
              "monthKey" to monthKey,
              "year" to year.toLong(),
              "month" to month.toLong(),
              "transactions" to currentTxs.map { it.toFirestoreMap() },
              "updatedBy" to uid,
              "createdAt" to (monthCreatedAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          tx.set(mRef, monthPayload)
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, yRef.path)
      Result.failure(e)
    }
  }

  suspend fun payMultipleMonthsDues(
    year: Int,
    months: List<Int>,
    houseId: String,
    residentName: String,
    monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  ): Result<Unit> {
    val validMonths = months.filter { it in 1..12 }.distinct().sorted()
    if (validMonths.isEmpty()) return Result.success(Unit)
    for (m in validMonths) {
      val res = toggleHouseDues(year, m, houseId, residentName, markPaid = true, monthlyFee = monthlyFee)
      if (res.isFailure) return res
    }
    return Result.success(Unit)
  }

  suspend fun addCashTransaction(
    year: Int,
    month: Int,
    type: TransactionType,
    category: String,
    amount: Long,
    note: String,
    dateMillis: Long,
    receiptBase64: String? = null,
  ): Result<Unit> {
    val yRef = yearRef(year)
    val mRef = monthRef(year, month)
    val monthKey = BlokD1Directory.formatMonthKey(year, month)
    return try {
      val uid = requireUserId()
      require(type != TransactionType.DUES) { "Gunakan menu Iuran untuk pembayaran iuran wajib." }
      require(amount > 0) { "Nominal transaksi harus lebih dari Rp 0." }
      require(category.isNotBlank()) { "Kategori wajib dipilih." }

      val txId = "tx_${UUID.randomUUID().toString().take(12)}"
      val cleanReceipt = receiptBase64?.takeIf { it.isNotBlank() }
      val hasReceipt = cleanReceipt != null
      if (cleanReceipt != null) {
        upsertReceiptDoc(txId, cleanReceipt, uid)
      }

      db.runTransaction { tx ->
          val yearSnap = tx.get(yRef)
          val monthSnap = tx.get(mRef)

          val yearSummary =
            if (yearSnap.exists()) parseYearlySummary(yearSnap, year)
            else YearlyLedgerSummary(year = year.toLong())
          val yearCreatedAt = yearSnap.getTimestamp("createdAt")

          val monthDoc =
            if (monthSnap.exists()) {
              monthSnap.toObject(
                MonthlyTransactionsDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              ) ?: MonthlyTransactionsDoc(monthKey = monthKey, year = year.toLong(), month = month.toLong())
            } else {
              MonthlyTransactionsDoc(monthKey = monthKey, year = year.toLong(), month = month.toLong())
            }
          val monthCreatedAt = monthSnap.getTimestamp("createdAt")

          val currentTxs = monthDoc.parsedTransactions().toMutableList()
          val newTx =
            CashTransaction(
              txId = txId,
              type = type.name,
              category = category.trim(),
              amount = amount,
              houseId = "",
              residentName = "",
              note = note.trim().take(120),
              hasReceipt = hasReceipt,
              dateMillis = dateMillis,
              createdBy = uid,
            )
          currentTxs.add(0, newTx)

          val updatedMonthIncome = yearSummary.monthlyIncome.toMutableMap()
          val updatedMonthExpense = yearSummary.monthlyExpense.toMutableMap()
          val updatedCategoryExpenses = yearSummary.categoryExpenses.toMutableMap()

          var totalOtherIncome = yearSummary.totalOtherIncome
          var totalExpense = yearSummary.totalExpense

          if (type == TransactionType.OTHER_INCOME) {
            totalOtherIncome += amount
          } else {
            totalExpense += amount
            updatedCategoryExpenses[category.trim()] =
              (updatedCategoryExpenses[category.trim()] ?: 0L) + amount
          }

          updatedMonthIncome[month.toString()] =
            currentTxs.filter { it.parsedType != TransactionType.EXPENSE }.sumOf { it.amount }
          updatedMonthExpense[month.toString()] =
            currentTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }

          val yearPayload =
            mapOf<String, Any>(
              "year" to year.toLong(),
              "openingBalance" to yearSummary.openingBalance,
              "duesMonths" to yearSummary.duesMonths,
              "monthlyIncome" to updatedMonthIncome,
              "monthlyExpense" to updatedMonthExpense,
              "categoryExpenses" to updatedCategoryExpenses,
              "totalDuesIncome" to yearSummary.totalDuesIncome,
              "totalOtherIncome" to totalOtherIncome,
              "totalExpense" to totalExpense,
              "updatedBy" to uid,
              "createdAt" to (yearCreatedAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          tx.set(yRef, yearPayload)

          val monthPayload =
            mapOf<String, Any>(
              "monthKey" to monthKey,
              "year" to year.toLong(),
              "month" to month.toLong(),
              "transactions" to currentTxs.map { it.toFirestoreMap() },
              "updatedBy" to uid,
              "createdAt" to (monthCreatedAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          tx.set(mRef, monthPayload)
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, mRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateOrDeleteCashTransaction(
    year: Int,
    month: Int,
    txId: String,
    updatedTx: CashTransaction?,
    newReceiptBase64: String? = null,
    removeReceipt: Boolean = false,
  ): Result<Unit> {
    val yRef = yearRef(year)
    val mRef = monthRef(year, month)
    val monthKey = BlokD1Directory.formatMonthKey(year, month)
    return try {
      val uid = requireUserId()

      var finalHasReceipt = updatedTx?.hasReceipt ?: false
      if (updatedTx == null || removeReceipt) {
        deleteReceiptDocIfPresent(txId)
        finalHasReceipt = false
      } else if (!newReceiptBase64.isNullOrBlank()) {
        upsertReceiptDoc(txId, newReceiptBase64, uid)
        finalHasReceipt = true
      }

      db.runTransaction { tx ->
          val yearSnap = tx.get(yRef)
          val monthSnap = tx.get(mRef)
          if (!monthSnap.exists()) return@runTransaction

          val yearSummary =
            if (yearSnap.exists()) parseYearlySummary(yearSnap, year)
            else YearlyLedgerSummary(year = year.toLong())
          val yearCreatedAt = yearSnap.getTimestamp("createdAt")
          val monthCreatedAt = monthSnap.getTimestamp("createdAt")

          val monthDoc =
            monthSnap.toObject(
              MonthlyTransactionsDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return@runTransaction
          val currentTxs = monthDoc.parsedTransactions().toMutableList()
          val existingIndex = currentTxs.indexOfFirst { it.txId == txId }
          if (existingIndex < 0) return@runTransaction
          val oldTx = currentTxs[existingIndex]

          if (oldTx.parsedType == TransactionType.DUES) {
            throw IllegalStateException("Transaksi iuran wajib diubah melalui daftar Iuran Warga.")
          }

          var totalOtherIncome = yearSummary.totalOtherIncome
          var totalExpense = yearSummary.totalExpense
          val updatedCategoryExpenses = yearSummary.categoryExpenses.toMutableMap()

          if (oldTx.parsedType == TransactionType.OTHER_INCOME) {
            totalOtherIncome = (totalOtherIncome - oldTx.amount).coerceAtLeast(0L)
          } else {
            totalExpense = (totalExpense - oldTx.amount).coerceAtLeast(0L)
            val prevCat = (updatedCategoryExpenses[oldTx.category] ?: 0L) - oldTx.amount
            if (prevCat <= 0L) updatedCategoryExpenses.remove(oldTx.category)
            else updatedCategoryExpenses[oldTx.category] = prevCat
          }

          if (updatedTx == null) {
            currentTxs.removeAt(existingIndex)
          } else {
            require(updatedTx.amount > 0L) { "Nominal harus lebih dari Rp 0." }
            val resolvedTx = updatedTx.copy(hasReceipt = finalHasReceipt)
            currentTxs[existingIndex] = resolvedTx
            if (resolvedTx.parsedType == TransactionType.OTHER_INCOME) {
              totalOtherIncome += resolvedTx.amount
            } else {
              totalExpense += resolvedTx.amount
              updatedCategoryExpenses[resolvedTx.category] =
                (updatedCategoryExpenses[resolvedTx.category] ?: 0L) + resolvedTx.amount
            }
          }

          val updatedMonthIncome = yearSummary.monthlyIncome.toMutableMap()
          val updatedMonthExpense = yearSummary.monthlyExpense.toMutableMap()
          updatedMonthIncome[month.toString()] =
            currentTxs.filter { it.parsedType != TransactionType.EXPENSE }.sumOf { it.amount }
          updatedMonthExpense[month.toString()] =
            currentTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }

          val yearPayload =
            mapOf<String, Any>(
              "year" to year.toLong(),
              "openingBalance" to yearSummary.openingBalance,
              "duesMonths" to yearSummary.duesMonths,
              "monthlyIncome" to updatedMonthIncome,
              "monthlyExpense" to updatedMonthExpense,
              "categoryExpenses" to updatedCategoryExpenses,
              "totalDuesIncome" to yearSummary.totalDuesIncome,
              "totalOtherIncome" to totalOtherIncome,
              "totalExpense" to totalExpense,
              "updatedBy" to uid,
              "createdAt" to (yearCreatedAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          tx.set(yRef, yearPayload)

          val monthPayload =
            mapOf<String, Any>(
              "monthKey" to monthKey,
              "year" to year.toLong(),
              "month" to month.toLong(),
              "transactions" to currentTxs.map { it.toFirestoreMap() },
              "updatedBy" to uid,
              "createdAt" to (monthCreatedAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          tx.set(mRef, monthPayload)
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, mRef.path)
      Result.failure(e)
    }
  }

  suspend fun fetchPreviousYearEndingBalance(targetYear: Int): Result<Long?> {
    val prevRef = yearRef(targetYear - 1)
    return try {
      requireUserId()
      val snap = prevRef.get().await()
      if (!snap.exists()) {
        Result.success(null)
      } else {
        val prev = parseYearlySummary(snap, targetYear - 1)
        Result.success(prev.currentBalance)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, prevRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateOpeningBalance(year: Int, amount: Long): Result<Unit> {
    val yRef = yearRef(year)
    return try {
      val uid = requireUserId()
      require(amount >= 0L) { "Saldo awal tidak boleh negatif." }
      db.runTransaction { tx ->
          val snap = tx.get(yRef)
          val existing =
            if (snap.exists()) parseYearlySummary(snap, year)
            else YearlyLedgerSummary(year = year.toLong())
          val createdAt = snap.getTimestamp("createdAt")
          tx.set(
            yRef,
            mapOf(
              "year" to year.toLong(),
              "openingBalance" to amount,
              "duesMonths" to existing.duesMonths,
              "monthlyIncome" to existing.monthlyIncome,
              "monthlyExpense" to existing.monthlyExpense,
              "categoryExpenses" to existing.categoryExpenses,
              "totalDuesIncome" to existing.totalDuesIncome,
              "totalOtherIncome" to existing.totalOtherIncome,
              "totalExpense" to existing.totalExpense,
              "updatedBy" to uid,
              "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, yRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateMonthlyFee(newFee: Long): Result<Unit> {
    return try {
      requireUserId()
      require(newFee in 1_000L..10_000_000L) { "Nominal iuran harus Rp 1.000 s/d Rp 10.000.000." }
      ledgerRef
        .update(
          mapOf(
            "monthlyFee" to newFee,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ledgerRef.path)
      Result.failure(e)
    }
  }

  suspend fun updatePaymentInfo(
    info: PaymentInfo,
    newQrisBase64: String? = null,
    removeQris: Boolean = false,
  ): Result<Unit> {
    return try {
      val uid = requireUserId()
      var hasQris = info.hasQris
      if (removeQris) {
        deleteReceiptDocIfPresent(BlokD1Directory.QRIS_ASSET_ID)
        hasQris = false
      } else if (!newQrisBase64.isNullOrBlank()) {
        upsertReceiptDoc(BlokD1Directory.QRIS_ASSET_ID, newQrisBase64, uid)
        hasQris = true
      }

      val finalInfo = info.copy(hasQris = hasQris)
      ledgerRef
        .update(
          mapOf(
            "paymentInfo" to finalInfo.toFirestoreMap(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ledgerRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateAppUpdateInfo(info: AppUpdateInfo): Result<Unit> {
    return try {
      requireUserId()
      val cleanVersionName = info.latestVersionName.trim().take(24)
      require(info.latestVersionCode in 1L..100_000L) { "Kode build harus antara 1 s/d 100.000." }
      require(cleanVersionName.isNotBlank()) { "Nama versi terbaru wajib diisi." }
      require(info.isValidHttpsUrl()) { "Tautan unduhan wajib diawali https:// atau kosongkan." }

      val cleanInfo =
        info.copy(
          latestVersionName = cleanVersionName,
          downloadUrl = info.downloadUrl.trim().take(300),
          releaseNotes = info.releaseNotes.trim().take(300),
          updatedAtMillis = System.currentTimeMillis(),
        )
      ledgerRef
        .update(
          mapOf(
            "appUpdate" to cleanInfo.toFirestoreMap(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ledgerRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateTreasurerManagement(
    treasurerName: String,
    backupEmails: List<String>,
    claimPrimaryForSelf: Boolean,
  ): Result<Unit> {
    return try {
      val uid = requireUserId()
      val cleanName = treasurerName.trim().take(60)
      require(cleanName.length >= 2) { "Nama penanda tangan minimal 2 karakter." }
      val normalizedEmails =
        backupEmails
          .map { it.trim().lowercase() }
          .filter { it.isNotBlank() }
          .distinct()
      require(normalizedEmails.size <= 5) { "Maksimal 5 akun Bendahara cadangan." }
      require(normalizedEmails.all { it.contains("@") && it.contains(".") }) {
        "Format email Bendahara cadangan tidak valid."
      }

      val updateMap =
        mutableMapOf<String, Any>(
          "treasurerName" to cleanName,
          "backupTreasurerEmails" to normalizedEmails,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (claimPrimaryForSelf) {
        updateMap["treasurerUid"] = uid
        auth.currentUser?.email?.let { updateMap["treasurerEmail"] = it }
      }
      ledgerRef.update(updateMap).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ledgerRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateResidentContact(
    houseId: String,
    newName: String,
    newPhone: String,
    resetOwnerLock: Boolean = false,
  ): Result<Unit> {
    return try {
      val reviewerUid = requireUserId()
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid." }
      val trimmedName = newName.trim()
      require(trimmedName.length in 2..40) { "Nama warga harus 2–40 karakter." }
      val cleanPhone = PhoneFormat.sanitizeInput(newPhone)
      require(PhoneFormat.isValidOrBlank(cleanPhone)) {
        "Nomor telepon harus 8–15 digit angka atau kosongkan."
      }

      val snap = ledgerRef.get().await()
      val currentResidents = parseStringMap(snap.get("residents")).toMutableMap()
      if (currentResidents.isEmpty()) currentResidents.putAll(BlokD1Directory.defaultResidentMap)
      currentResidents[houseId] = trimmedName

      val currentPhones = parseStringMap(snap.get("residentPhones")).toMutableMap()
      if (cleanPhone.isBlank()) currentPhones.remove(houseId) else currentPhones[houseId] = cleanPhone

      val currentOwners = parseStringMap(snap.get("houseOwnerUids")).toMutableMap()
      val currentOwnerEmails = parseStringMap(snap.get("houseOwnerEmails")).toMutableMap()
      val removedUid = currentOwners[houseId].orEmpty()

      val updatePayload =
        mutableMapOf<String, Any>(
          "residents" to currentResidents,
          "residentPhones" to currentPhones,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (resetOwnerLock) {
        currentOwners.remove(houseId)
        currentOwnerEmails.remove(houseId)
        updatePayload["houseOwnerUids"] = currentOwners
        updatePayload["houseOwnerEmails"] = currentOwnerEmails

        val treasurerUid = snap.getString("treasurerUid").orEmpty()
        val backupUids =
          (snap.get("backupTreasurerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val currentMembers =
          (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>()?.toMutableSet()
            ?: mutableSetOf()
        if (removedUid.isNotBlank() &&
          removedUid != treasurerUid &&
          removedUid !in backupUids &&
          removedUid !in currentOwners.values
        ) {
          currentMembers.remove(removedUid)
          updatePayload["memberUids"] = currentMembers.toList()
        }
      }

      ledgerRef.update(updatePayload).await()

      if (resetOwnerLock && removedUid.isNotBlank()) {
        val reqSnap = accessRequestRef(removedUid).get().await()
        if (reqSnap.exists()) {
          accessRequestRef(removedUid)
            .update(
              mapOf(
                "status" to "rejected",
                "approvedHouseId" to "",
                "reviewNote" to "Akses rumah $houseId dicabut oleh Bendahara.",
                "reviewedBy" to reviewerUid,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ledgerRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateSelfHousePhone(houseId: String, newPhone: String): Result<Unit> {
    return try {
      val uid = requireUserId()
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid." }
      val cleanPhone = PhoneFormat.sanitizeInput(newPhone)
      require(PhoneFormat.isValidOrBlank(cleanPhone)) {
        "Nomor telepon harus 8–15 digit angka atau kosongkan."
      }

      val snap = ledgerRef.get().await()
      val currentOwners = parseStringMap(snap.get("houseOwnerUids"))
      val existingOwner = currentOwners[houseId].orEmpty()
      if (existingOwner.isBlank() || existingOwner != uid) {
        throw IllegalStateException(
          "Hanya pemilik email rumah $houseId yang telah disetujui Bendahara yang dapat mengubah nomor HP ini."
        )
      }

      val currentPhones = parseStringMap(snap.get("residentPhones")).toMutableMap()
      if (cleanPhone.isBlank()) currentPhones.remove(houseId) else currentPhones[houseId] = cleanPhone

      ledgerRef
        .update(
          mapOf(
            "residentPhones" to currentPhones,
            "phoneEditHouseId" to houseId,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ledgerRef.path)
      Result.failure(e)
    }
  }

  suspend fun saveAnnouncement(
    id: String?,
    title: String,
    body: String,
    category: String,
    pinned: Boolean,
    authorName: String,
  ): Result<Unit> {
    val targetId = id?.takeIf { it.isNotBlank() } ?: "ann_${UUID.randomUUID().toString().take(12)}"
    val ref = announcementRef(targetId)
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim().take(80)
      val cleanBody = body.trim().take(500)
      require(cleanTitle.length >= 2) { "Judul pengumuman minimal 2 karakter." }
      require(cleanBody.length >= 2) { "Isi pengumuman minimal 2 karakter." }
      require(category in BlokD1Directory.announcementCategories) { "Kategori pengumuman tidak valid." }

      val snap = ref.get().await()
      val createdAt = snap.getTimestamp("createdAt")
      ref
        .set(
          mapOf(
            "id" to targetId,
            "title" to cleanTitle,
            "body" to cleanBody,
            "category" to category,
            "pinned" to pinned,
            "authorName" to authorName.trim().ifBlank { "Bendahara" }.take(60),
            "updatedBy" to uid,
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun deleteAnnouncement(id: String): Result<Unit> {
    val ref = announcementRef(id)
    return try {
      requireUserId()
      ref.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun applySpreadsheetMigration(bundle: SpreadsheetMigrationBundle): Result<Unit> {
    if (bundle.years.isEmpty()) {
      return Result.failure(IllegalArgumentException("Tidak ada data tahun untuk dimigrasi."))
    }
    val firstYearRef = yearRef(bundle.years.first().year)
    return try {
      val uid = requireUserId()
      require(bundle.monthlyFee in 1_000L..10_000_000L) { "Tarif iuran tidak valid." }
      require(bundle.residents.size in 1..30) { "Jumlah data rumah tidak valid." }
      bundle.years.forEach { yr ->
        require(yr.year in 2020..2100) { "Tahun kas tidak valid: ${yr.year}." }
        require(yr.openingBalance >= 0L) { "Saldo awal tahun ${yr.year} tidak boleh negatif." }
      }

      data class YearSnapshots(
        val importData: SpreadsheetYearImport,
        val yearSnap: DocumentSnapshot,
        val monthSnaps: List<Pair<Int, DocumentSnapshot>>,
      )

      val (ledgerSnap, allYearSnaps) =
        coroutineScope {
          val ledgerDef = async { ledgerRef.get().await() }
          val yearDefs =
            bundle.years.map { yr ->
              async {
                val ySnap = yearRef(yr.year).get().await()
                val mSnaps = (1..12).map { m -> async { m to monthRef(yr.year, m).get().await() } }.awaitAll()
                YearSnapshots(yr, ySnap, mSnaps)
              }
            }
          ledgerDef.await() to yearDefs.awaitAll()
        }

      if (!ledgerSnap.exists()) {
        throw IllegalStateException("Dokumen utama Kas Blok D1 belum tersedia.")
      }

      val writeOps = mutableListOf<com.google.firebase.firestore.WriteBatch.() -> Unit>()

      // Preserve owner locks, memberUids, PIN, backup treasurers, paymentInfo, and appUpdate
      writeOps.add {
        update(
          ledgerRef,
          mapOf(
            "residents" to bundle.residents,
            "residentPhones" to bundle.residentPhones,
            "monthlyFee" to bundle.monthlyFee,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      for ((yearImport, yearSnap, monthSnaps) in allYearSnaps) {
        val y = yearImport.year
        val effectiveFee = (yearImport.explicitMonthlyFee ?: bundle.monthlyFee).coerceIn(1_000L, 10_000_000L)
        val yearCreatedAt = yearSnap.getTimestamp("createdAt")

        val normalizedDuesMonths = mutableMapOf<String, List<Long>>()
        for (houseId in BlokD1Directory.houseIds) {
          val months = yearImport.duesMonths[houseId]?.filter { it in 1..12 }?.distinct()?.sorted().orEmpty()
          if (months.isNotEmpty()) {
            normalizedDuesMonths[houseId] = months.map { it.toLong() }
          }
        }

        val monthlyIncome = mutableMapOf<String, Long>()
        val monthlyExpense = mutableMapOf<String, Long>()
        val categoryExpenses = mutableMapOf<String, Long>()
        var totalDuesCount = 0
        var totalOtherIncome = 0L
        var totalExpense = 0L

        for ((month, monthSnap) in monthSnaps) {
          val monthKey = BlokD1Directory.formatMonthKey(y, month)
          val monthCreatedAt = monthSnap.getTimestamp("createdAt")
          val combinedTxs = mutableListOf<CashTransaction>()

          val duesCal =
            java.util.Calendar.getInstance().apply {
              set(java.util.Calendar.YEAR, y)
              set(java.util.Calendar.MONTH, month - 1)
              set(java.util.Calendar.DAY_OF_MONTH, 10)
              set(java.util.Calendar.HOUR_OF_DAY, 9)
              set(java.util.Calendar.MINUTE, 0)
              set(java.util.Calendar.SECOND, 0)
              set(java.util.Calendar.MILLISECOND, 0)
            }
          val duesMillis = duesCal.timeInMillis

          for (houseId in BlokD1Directory.houseIds) {
            if (month in yearImport.duesMonths[houseId].orEmpty()) {
              totalDuesCount++
              val paidDateMillis = yearImport.duesPaidDates["${houseId}_$month"] ?: duesMillis
              combinedTxs.add(
                CashTransaction(
                  txId = "dues_${y}_${month}_$houseId",
                  type = TransactionType.DUES.name,
                  category = "Iuran Warga",
                  amount = effectiveFee,
                  houseId = houseId,
                  residentName = bundle.residents[houseId] ?: houseId,
                  note = "Iuran ${BlokD1Directory.monthNamesFull[month - 1]} $y",
                  hasReceipt = false,
                  dateMillis = paidDateMillis,
                  createdBy = uid,
                )
              )
            }
          }

          val extras = yearImport.extraTransactionsByMonth[month].orEmpty()
          for (extra in extras) {
            val cleanTx = extra.copy(createdBy = uid)
            combinedTxs.add(cleanTx)
            if (cleanTx.parsedType == TransactionType.OTHER_INCOME) {
              totalOtherIncome += cleanTx.amount
            } else if (cleanTx.parsedType == TransactionType.EXPENSE) {
              totalExpense += cleanTx.amount
              val cat =
                if (categoryExpenses.size >= 19 && cleanTx.category !in categoryExpenses) "Lainnya"
                else cleanTx.category
              categoryExpenses[cat] = (categoryExpenses[cat] ?: 0L) + cleanTx.amount
            }
          }

          require(combinedTxs.size <= 250) {
            "Bulan ${BlokD1Directory.monthNamesFull[month - 1]} $y melebihi batas maksimal 250 mutasi."
          }

          val sortedTxs = combinedTxs.sortedByDescending { it.dateMillis }
          val mIncome = sortedTxs.filter { it.parsedType != TransactionType.EXPENSE }.sumOf { it.amount }
          val mExpense = sortedTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
          if (mIncome > 0L) monthlyIncome[month.toString()] = mIncome
          if (mExpense > 0L) monthlyExpense[month.toString()] = mExpense

          val mRef = monthRef(y, month)
          val txMaps = sortedTxs.map { it.toFirestoreMap() }
          writeOps.add {
            set(
              mRef,
              mapOf(
                "monthKey" to monthKey,
                "year" to y.toLong(),
                "month" to month.toLong(),
                "transactions" to txMaps,
                "updatedBy" to uid,
                "createdAt" to (monthCreatedAt ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }

        val totalDuesIncome = totalDuesCount.toLong() * effectiveFee
        val yRef = yearRef(y)
        writeOps.add {
          set(
            yRef,
            mapOf(
              "year" to y.toLong(),
              "openingBalance" to yearImport.openingBalance,
              "duesMonths" to normalizedDuesMonths,
              "monthlyIncome" to monthlyIncome,
              "monthlyExpense" to monthlyExpense,
              "categoryExpenses" to categoryExpenses,
              "totalDuesIncome" to totalDuesIncome,
              "totalOtherIncome" to totalOtherIncome,
              "totalExpense" to totalExpense,
              "updatedBy" to uid,
              "createdAt" to (yearCreatedAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }

      for (chunk in writeOps.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { op -> batch.op() }
        batch.commit().await()
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, firstYearRef.path)
      Result.failure(e)
    }
  }

  private fun parseStringMap(raw: Any?): Map<String, String> =
    (raw as? Map<*, *>)
      ?.entries
      ?.mapNotNull { (k, v) ->
        val ks = k as? String
        val vs = v as? String
        if (ks != null && vs != null) ks to vs else null
      }
      ?.toMap() ?: emptyMap()

  private fun parseYearlySummary(snapshot: DocumentSnapshot, fallbackYear: Int): YearlyLedgerSummary {
    val data = snapshot.data ?: return YearlyLedgerSummary(year = fallbackYear.toLong())

    val rawDues = data["duesMonths"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
    val duesMonths =
      rawDues.entries
        .mapNotNull { (k, v) ->
          val key = k as? String ?: return@mapNotNull null
          val list = (v as? List<*>)?.mapNotNull { (it as? Number)?.toLong() } ?: emptyList()
          key to list
        }
        .toMap()

    fun parseLongMap(key: String): Map<String, Long> {
      val raw = data[key] as? Map<*, *> ?: return emptyMap()
      return raw.entries
        .mapNotNull { (k, v) ->
          val ks = k as? String ?: return@mapNotNull null
          val lv = (v as? Number)?.toLong() ?: 0L
          ks to lv
        }
        .toMap()
    }

    return YearlyLedgerSummary(
      id = snapshot.id,
      year = (data["year"] as? Number)?.toLong() ?: fallbackYear.toLong(),
      openingBalance = (data["openingBalance"] as? Number)?.toLong() ?: 0L,
      duesMonths = duesMonths,
      monthlyIncome = parseLongMap("monthlyIncome"),
      monthlyExpense = parseLongMap("monthlyExpense"),
      categoryExpenses = parseLongMap("categoryExpenses"),
      totalDuesIncome = (data["totalDuesIncome"] as? Number)?.toLong() ?: 0L,
      totalOtherIncome = (data["totalOtherIncome"] as? Number)?.toLong() ?: 0L,
      totalExpense = (data["totalExpense"] as? Number)?.toLong() ?: 0L,
      updatedBy = data["updatedBy"] as? String ?: "",
      createdAt = snapshot.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
      updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    )
  }
}
