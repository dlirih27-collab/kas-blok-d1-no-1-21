package com.example.data

import android.content.Context
import com.example.R
import com.example.util.AccessRequestNotifier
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

  private fun tenantsCollection() = ledgerRef.collection("tenants")

  private fun tenantRef(id: String) = tenantsCollection().document(id)

  private fun userRef(uid: String) = db.collection("users").document(uid)

  private fun accessRequestsCollection() = db.collection("accessRequests")

  private fun accessRequestRef(uid: String) = accessRequestsCollection().document(uid)

  private fun houseRegistrationsCollection() = db.collection("houseRegistrations")

  private fun houseRegistrationRef(regId: String) = houseRegistrationsCollection().document(regId)

  private fun notificationMetaRef() = db.collection("appMeta").document("notifications")

  private fun publicSummaryMetaRef() = db.collection("appMeta").document("publicSummary")

  suspend fun checkOrBootstrapLedgerAccess(): Result<AccessCheckResult> {
    val path = ledgerRef.path
    return try {
      val uid = requireUserId()
      val myReg =
        runCatching {
            val regSnap = houseRegistrationRef(uid).get().await()
            if (!regSnap.exists()) null
            else
              regSnap.toObject(
                HouseRegistration::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
          }
          .getOrNull()

      val existingSnapshot =
        try {
          ledgerRef.get().await()
        } catch (e: FirebaseFirestoreException) {
          if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return if (myReg?.isBlocked == true) {
              Result.success(AccessCheckResult.Blocked(myReg))
            } else {
              Result.success(
                AccessCheckResult.NeedsHouseSelection(
                  prefillName = myReg?.residentName.orEmpty()
                )
              )
            }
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
            "residentPhones" to BlokD1Directory.defaultResidentPhoneMap,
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
        Result.success(AccessCheckResult.Granted(parsed, myReg))
      } else {
        val parsed =
          existingSnapshot.toObject(
            LedgerConfig::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ) ?: LedgerConfig()
        val isTreasurer = parsed.isUserAuthorizedTreasurer(uid, auth.currentUser?.email)
        if (!isTreasurer) {
          if (myReg?.isBlocked == true) {
            return Result.success(AccessCheckResult.Blocked(myReg))
          }
          val hasActiveReg = myReg?.isActive == true && myReg.houseId in BlokD1Directory.houseIds
          val legacyOwnedHouse = parsed.ownedHouseIdFor(uid)
          if (!hasActiveReg && legacyOwnedHouse == null) {
            return Result.success(AccessCheckResult.NeedsHouseSelection())
          }
        }
        Result.success(AccessCheckResult.Granted(parsed, myReg))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  fun observeMyHouseRegistration(): Flow<HouseRegistration?> = flow {
    val uid = requireUserId()
    val ref = houseRegistrationRef(uid)
    emitAll(
      ref
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null
          else
            snapshot.toObject(
              HouseRegistration::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.GET, ref.path)
          }
          emit(null)
        }
    )
  }

  fun observeAllHouseRegistrations(): Flow<List<HouseRegistration>> = flow {
    val uid = requireUserId()
    val col = houseRegistrationsCollection()
    emitAll(
      col
        .snapshots()
        .map { query ->
          query.documents
            .mapNotNull { doc ->
              doc.toObject(
                HouseRegistration::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            }
            .sortedWith(
              compareBy<HouseRegistration> { it.houseId }
                .thenBy { it.status != "active" }
                .thenBy { it.residentName.lowercase() }
                .thenBy { it.email.lowercase() }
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

  suspend fun registerMyHouse(houseId: String, residentName: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login Google."))
    val ref = houseRegistrationRef(uid)
    return try {
      val email =
        auth.currentUser?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
          ?: throw IllegalStateException("Email Google terverifikasi tidak ditemukan.")
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid." }
      val cleanName = residentName.trim().take(40)
      require(cleanName.length in 2..40) { "Nama penghuni minimal 2 karakter." }

      val existingSnap = ref.get().await()
      if (existingSnap.exists() && existingSnap.getString("status") == "blocked") {
        return Result.failure(
          IllegalStateException(
            "Akun email Anda diblokir oleh Bendahara. Hubungi Bendahara untuk membuka kembali akses."
          )
        )
      }

      val createdAt = existingSnap.getTimestamp("createdAt")
      val existingNote = if (existingSnap.exists()) existingSnap.getString("note").orEmpty() else ""

      ref
        .set(
          mapOf(
            "userId" to uid,
            "email" to email,
            "residentName" to cleanName,
            "houseId" to houseId,
            "status" to "active",
            "note" to existingNote,
            "updatedBy" to uid,
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      runCatching { saveUserSessionProfile("warga", houseId) }
      runCatching {
        val notifCfg = fetchNotificationSettingsOnce()
        if (notifCfg.ntfyEnabled && AccessRequestNotifier.isValidNtfyTopic(notifCfg.ntfyTopic)) {
          AccessRequestNotifier.sendRegistrationNtfyNotification(
            topicInput = notifCfg.ntfyTopic,
            houseId = houseId,
            residentName = cleanName,
            email = email,
          )
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun saveHouseRegistrationByTreasurer(
    docId: String?,
    email: String,
    houseId: String,
    residentName: String,
    status: String,
    note: String,
  ): Result<Unit> {
    val targetId =
      docId?.trim()?.takeIf { it.isNotBlank() }
        ?: "manual_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val ref = houseRegistrationRef(targetId)
    return try {
      val treasurerUid = requireUserId()
      val cleanEmail = email.trim().lowercase().take(160)
      require(cleanEmail.length in 3..160 && cleanEmail.contains("@") && cleanEmail.contains(".")) {
        "Format email Google tidak valid."
      }
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid." }
      val cleanName = residentName.trim().take(40)
      require(cleanName.length in 2..40) { "Nama penghuni harus 2–40 karakter." }
      val cleanStatus = if (status == "blocked") "blocked" else "active"
      val cleanNote = note.trim().take(200)

      val existingSnap = ref.get().await()
      val createdAt = existingSnap.getTimestamp("createdAt")
      val effectiveUserId =
        if (existingSnap.exists()) {
          existingSnap.getString("userId")?.takeIf { it.isNotBlank() } ?: targetId
        } else {
          targetId
        }

      ref
        .set(
          mapOf(
            "userId" to effectiveUserId,
            "email" to cleanEmail,
            "residentName" to cleanName,
            "houseId" to houseId,
            "status" to cleanStatus,
            "note" to cleanNote,
            "updatedBy" to treasurerUid,
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      // Keep legacy ledger houseOwnerUids aligned if this userId was bound in legacy map
      runCatching {
        val ledgerSnap = ledgerRef.get().await()
        if (ledgerSnap.exists()) {
          val currentOwners = parseStringMap(ledgerSnap.get("houseOwnerUids")).toMutableMap()
          val currentOwnerEmails = parseStringMap(ledgerSnap.get("houseOwnerEmails")).toMutableMap()
          val treasurerOwner = ledgerSnap.getString("treasurerUid").orEmpty()
          val backupUids =
            (ledgerSnap.get("backupTreasurerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
          val currentMembers =
            (ledgerSnap.get("memberUids") as? List<*>)?.filterIsInstance<String>()?.toMutableSet()
              ?: mutableSetOf()
          val oldHouse = currentOwners.entries.firstOrNull { it.value == effectiveUserId }?.key
          var changed = false

          if (oldHouse != null && (cleanStatus == "blocked" || oldHouse != houseId)) {
            currentOwners.remove(oldHouse)
            currentOwnerEmails.remove(oldHouse)
            changed = true
          }
          if (cleanStatus == "blocked" &&
            effectiveUserId != treasurerOwner &&
            effectiveUserId !in backupUids &&
            effectiveUserId !in currentOwners.values &&
            currentMembers.remove(effectiveUserId)
          ) {
            changed = true
          }
          if (changed) {
            ledgerRef
              .update(
                mapOf(
                  "houseOwnerUids" to currentOwners,
                  "houseOwnerEmails" to currentOwnerEmails,
                  "memberUids" to currentMembers.toList(),
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              )
              .await()
          }
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun deleteHouseRegistrationByTreasurer(reg: HouseRegistration): Result<Unit> {
    val targetId = reg.effectiveId.trim()
    val ref = houseRegistrationRef(targetId)
    return try {
      requireUserId()
      require(targetId.isNotBlank()) { "ID pendaftaran tidak valid." }
      val snap = ref.get().await()
      if (snap.exists()) {
        ref.delete().await()
      }
      val uidToClean = reg.userId.ifBlank { targetId }
      runCatching {
        val ledgerSnap = ledgerRef.get().await()
        if (ledgerSnap.exists()) {
          val currentOwners = parseStringMap(ledgerSnap.get("houseOwnerUids")).toMutableMap()
          val currentOwnerEmails = parseStringMap(ledgerSnap.get("houseOwnerEmails")).toMutableMap()
          val treasurerOwner = ledgerSnap.getString("treasurerUid").orEmpty()
          val backupUids =
            (ledgerSnap.get("backupTreasurerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
          val currentMembers =
            (ledgerSnap.get("memberUids") as? List<*>)?.filterIsInstance<String>()?.toMutableSet()
              ?: mutableSetOf()
          val matchingHouses =
            currentOwners.entries.filter { it.value == uidToClean }.map { it.key }
          var changed = false
          matchingHouses.forEach { houseKey ->
            currentOwners.remove(houseKey)
            currentOwnerEmails.remove(houseKey)
            changed = true
          }
          if (uidToClean != treasurerOwner &&
            uidToClean !in backupUids &&
            uidToClean !in currentOwners.values &&
            currentMembers.remove(uidToClean)
          ) {
            changed = true
          }
          if (changed) {
            ledgerRef
              .update(
                mapOf(
                  "houseOwnerUids" to currentOwners,
                  "houseOwnerEmails" to currentOwnerEmails,
                  "memberUids" to currentMembers.toList(),
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              )
              .await()
          }
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, ref.path)
      Result.failure(e)
    }
  }

  suspend fun syncPublicSummary(year: Int, currentBalance: Long): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.success(Unit)
    val ref = publicSummaryMetaRef()
    return try {
      val clampedYear = year.coerceIn(2020, 2100)
      val clampedBalance = currentBalance.coerceIn(-1_000_000_000L, 100_000_000_000L)
      val existing = ref.get().await()
      if (existing.exists()) {
        val existingBalance = existing.getLong("currentBalance")
        val existingYear = existing.getLong("currentYear")?.toInt()
        if (existingBalance == clampedBalance && existingYear == clampedYear) {
          return Result.success(Unit)
        }
      }
      val createdAt = existing.getTimestamp("createdAt")
      ref
        .set(
          mapOf(
            "currentBalance" to clampedBalance,
            "currentYear" to clampedYear.toLong(),
            "updatedBy" to uid,
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Best-effort cache sync only
      Result.success(Unit)
    }
  }

  private suspend fun bestEffortSyncPublicSummaryForYear(year: Int) {
    runCatching {
      val currentCalYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
      val existingPublic = publicSummaryMetaRef().get().await()
      val existingPublicYear = existingPublic.getLong("currentYear")?.toInt()
      if (year == currentCalYear || !existingPublic.exists() || existingPublicYear == year) {
        val ySnap = yearRef(year).get().await()
        if (ySnap.exists()) {
          val parsed = parseYearlySummary(ySnap, year)
          syncPublicSummary(year, parsed.currentBalance)
        }
      }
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
      runCatching {
        val notifCfg = fetchNotificationSettingsOnce()
        if (notifCfg.ntfyEnabled && AccessRequestNotifier.isValidNtfyTopic(notifCfg.ntfyTopic)) {
          AccessRequestNotifier.sendNtfyNotification(notifCfg.ntfyTopic, houseId, cleanName)
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, ref.path)
      Result.failure(e)
    }
  }

  fun observeNotificationSettings(): Flow<NotificationSettings> = flow {
    val uid = requireUserId()
    val ref = notificationMetaRef()
    emitAll(
      ref
        .snapshots()
        .map { snap ->
          if (!snap.exists()) {
            NotificationSettings()
          } else {
            NotificationSettings(
              ntfyEnabled = snap.getBoolean("ntfyEnabled") ?: false,
              ntfyTopic = snap.getString("ntfyTopic").orEmpty(),
              updatedBy = snap.getString("updatedBy").orEmpty(),
            )
          }
        }
        .catch { error ->
          val root = unwrapFirestoreError(error) ?: throw error
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.GET, ref.path)
          }
          emit(NotificationSettings())
        }
    )
  }

  suspend fun fetchNotificationSettingsOnce(): NotificationSettings {
    return try {
      val snap = notificationMetaRef().get().await()
      if (!snap.exists()) {
        NotificationSettings()
      } else {
        NotificationSettings(
          ntfyEnabled = snap.getBoolean("ntfyEnabled") ?: false,
          ntfyTopic = snap.getString("ntfyTopic").orEmpty(),
          updatedBy = snap.getString("updatedBy").orEmpty(),
        )
      }
    } catch (_: Exception) {
      NotificationSettings()
    }
  }

  suspend fun updateNotificationSettings(enabled: Boolean, rawTopic: String): Result<Unit> {
    val ref = notificationMetaRef()
    return try {
      val uid = requireUserId()
      val cleanTopic = AccessRequestNotifier.normalizeNtfyTopic(rawTopic)
      if (enabled || cleanTopic.isNotEmpty()) {
        require(AccessRequestNotifier.isValidNtfyTopic(cleanTopic)) {
          "Topik ntfy wajib 8–64 karakter (huruf, angka, '-' atau '_')."
        }
      }
      val existing = ref.get().await()
      val createdAt = existing.getTimestamp("createdAt")
      val payload =
        mapOf(
          "ntfyEnabled" to enabled,
          "ntfyTopic" to cleanTopic,
          "updatedBy" to uid,
          "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ref.set(payload).await()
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
          val currentPhones = parseStringMap(ledgerSnap.get("residentPhones"))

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

          val previousOccupantName = currentResidents[targetHouseId].orEmpty().trim()
          val previousOccupantPhone = currentPhones[targetHouseId].orEmpty().trim()
          val previousOccupantEmail = currentOwnerEmails[targetHouseId].orEmpty().trim()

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
            if (previousOccupantName.length >= 2 &&
              !previousOccupantName.equals(reqName, ignoreCase = true)
            ) {
              val archivedId = newTenantRecordId()
              val nowMillis = System.currentTimeMillis()
              tx.set(
                tenantRef(archivedId),
                buildTenantPayload(
                  id = archivedId,
                  houseId = targetHouseId,
                  residentName = previousOccupantName,
                  phone = previousOccupantPhone,
                  previousEmail = previousOccupantEmail,
                  periodLabel = "Hingga ${formatShortDate(nowMillis)}",
                  status = "ended",
                  movedInMillis = 0L,
                  movedOutMillis = nowMillis,
                  note = "Tersimpan otomatis saat persetujuan warga baru ($reqName).",
                  updatedBy = reviewerUid,
                  existingCreatedAt = null,
                ),
              )
            }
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

  fun observeTenantHistory(): Flow<List<HouseTenantRecord>> = flow {
    val uid = requireUserId()
    val col = tenantsCollection()
    emitAll(
      col
        .snapshots()
        .map { query ->
          query.documents
            .mapNotNull { doc ->
              doc.toObject(
                HouseTenantRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            }
            .sortedWith(
              compareByDescending<HouseTenantRecord> { it.movedOutMillis }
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

      bestEffortSyncPublicSummaryForYear(year)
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
      bestEffortSyncPublicSummaryForYear(year)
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
      bestEffortSyncPublicSummaryForYear(year)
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
      bestEffortSyncPublicSummaryForYear(year)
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

      val cleanRepo = GithubReleaseChecker.normalizeRepo(info.githubRepo).take(100)
      if (info.githubRepo.isNotBlank()) {
        require(cleanRepo.isNotBlank()) {
          "Format repo GitHub harus pemilik/nama-repo (mis. warga/kas-blok-d1)."
        }
      }

      val cleanInfo =
        info.copy(
          latestVersionName = cleanVersionName,
          downloadUrl = info.downloadUrl.trim().take(300),
          releaseNotes = info.releaseNotes.trim().take(300),
          githubRepo = cleanRepo,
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

  suspend fun deleteCurrentUserAccountData(): Result<Unit> {
    return try {
      val uid = requireUserId()
      try {
        userRef(uid).delete().await()
      } catch (_: Exception) {
        // Ignore if user session doc does not exist yet
      }
      try {
        accessRequestRef(uid).delete().await()
      } catch (_: Exception) {
        // Ignore if access request doc does not exist
      }
      try {
        houseRegistrationRef(uid).delete().await()
      } catch (_: Exception) {
        // Ignore if house registration doc does not exist
      }
      val user = auth.currentUser
      if (user != null) {
        try {
          user.delete().await()
        } catch (authErr: Exception) {
          val msg = authErr.localizedMessage.orEmpty()
          if (msg.contains("recent", ignoreCase = true) ||
            msg.contains("REQUIRES_RECENT_LOGIN", ignoreCase = true)
          ) {
            return Result.failure(
              IllegalStateException(
                "Demi keamanan, silakan keluar akun Google lalu masuk kembali sebentar sebelum menghapus akun permanen."
              )
            )
          }
          auth.signOut()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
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
      val oldName = currentResidents[houseId].orEmpty().trim()
      currentResidents[houseId] = trimmedName

      val currentPhones = parseStringMap(snap.get("residentPhones")).toMutableMap()
      val oldPhone = currentPhones[houseId].orEmpty().trim()
      if (cleanPhone.isBlank()) currentPhones.remove(houseId) else currentPhones[houseId] = cleanPhone

      val currentOwners = parseStringMap(snap.get("houseOwnerUids")).toMutableMap()
      val currentOwnerEmails = parseStringMap(snap.get("houseOwnerEmails")).toMutableMap()
      val oldEmail = currentOwnerEmails[houseId].orEmpty().trim()
      val removedUid = currentOwners[houseId].orEmpty()

      // Preserve prior tenant name/phone automatically whenever occupant name or phone changes
      val nameChanged = oldName.length >= 2 && !oldName.equals(trimmedName, ignoreCase = true)
      val phoneReplaced = oldPhone.isNotBlank() && oldPhone != cleanPhone
      if ((nameChanged || phoneReplaced) && oldName.length >= 2) {
        val archiveId = newTenantRecordId()
        val nowMillis = System.currentTimeMillis()
        val autoNote =
          if (nameChanged) {
            "Tersimpan otomatis saat pengubahan nama warga (menjadi $trimmedName)."
          } else {
            "Nomor HP lama ($oldPhone) tersimpan otomatis saat pembaruan kontak."
          }
        tenantRef(archiveId)
          .set(
            buildTenantPayload(
              id = archiveId,
              houseId = houseId,
              residentName = oldName,
              phone = oldPhone,
              previousEmail = oldEmail,
              periodLabel = "Hingga ${formatShortDate(nowMillis)}",
              status = "ended",
              movedInMillis = 0L,
              movedOutMillis = nowMillis,
              note = autoNote,
              updatedBy = reviewerUid,
              existingCreatedAt = null,
            )
          )
          .await()
      }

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

  suspend fun switchHouseTenant(
    houseId: String,
    newName: String,
    newPhone: String,
    oldPeriodLabel: String,
    oldNote: String,
    resetOwnerLock: Boolean = true,
  ): Result<Unit> {
    return try {
      val reviewerUid = requireUserId()
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid." }
      val trimmedNewName = newName.trim().take(40)
      require(trimmedNewName.length in 2..40) { "Nama pengontrak baru harus 2–40 karakter." }
      val cleanNewPhone = PhoneFormat.sanitizeInput(newPhone)
      require(PhoneFormat.isValidOrBlank(cleanNewPhone)) {
        "Nomor telepon pengontrak baru harus 8–15 digit angka atau kosongkan."
      }

      val snap = ledgerRef.get().await()
      if (!snap.exists()) throw IllegalStateException("Dokumen kas belum tersedia.")

      val currentResidents = parseStringMap(snap.get("residents")).toMutableMap()
      if (currentResidents.isEmpty()) currentResidents.putAll(BlokD1Directory.defaultResidentMap)
      val oldName = currentResidents[houseId].orEmpty().trim()
      currentResidents[houseId] = trimmedNewName

      val currentPhones = parseStringMap(snap.get("residentPhones")).toMutableMap()
      val oldPhone = currentPhones[houseId].orEmpty().trim()
      if (cleanNewPhone.isBlank()) currentPhones.remove(houseId) else currentPhones[houseId] = cleanNewPhone

      val currentOwners = parseStringMap(snap.get("houseOwnerUids")).toMutableMap()
      val currentOwnerEmails = parseStringMap(snap.get("houseOwnerEmails")).toMutableMap()
      val oldEmail = currentOwnerEmails[houseId].orEmpty().trim()
      val removedUid = currentOwners[houseId].orEmpty()

      val nowMillis = System.currentTimeMillis()
      val archiveName = if (oldName.length >= 2) oldName else "Penghuni $houseId"
      val resolvedPeriod = oldPeriodLabel.trim().ifBlank { "Hingga ${formatShortDate(nowMillis)}" }.take(60)
      val resolvedNote = oldNote.trim().ifBlank { "Diganti pengontrak baru ($trimmedNewName)." }.take(200)
      val archiveId = newTenantRecordId()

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

      val batch = db.batch()
      batch.set(
        tenantRef(archiveId),
        buildTenantPayload(
          id = archiveId,
          houseId = houseId,
          residentName = archiveName,
          phone = oldPhone,
          previousEmail = oldEmail,
          periodLabel = resolvedPeriod,
          status = "ended",
          movedInMillis = 0L,
          movedOutMillis = nowMillis,
          note = resolvedNote,
          updatedBy = reviewerUid,
          existingCreatedAt = null,
        ),
      )
      batch.update(ledgerRef, updatePayload)
      batch.commit().await()

      if (resetOwnerLock && removedUid.isNotBlank()) {
        val reqSnap = accessRequestRef(removedUid).get().await()
        if (reqSnap.exists()) {
          accessRequestRef(removedUid)
            .update(
              mapOf(
                "status" to "rejected",
                "approvedHouseId" to "",
                "reviewNote" to "Rumah $houseId dialihkan ke pengontrak baru oleh Bendahara.",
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
      handleFirestoreError(e, OperationType.WRITE, tenantsCollection().path)
      Result.failure(e)
    }
  }

  suspend fun saveTenantHistoryRecord(
    id: String?,
    houseId: String,
    residentName: String,
    phone: String,
    periodLabel: String,
    note: String,
    previousEmail: String = "",
    movedOutMillis: Long = System.currentTimeMillis(),
  ): Result<Unit> {
    val targetId = id?.takeIf { it.isNotBlank() } ?: newTenantRecordId()
    val ref = tenantRef(targetId)
    return try {
      val uid = requireUserId()
      require(houseId in BlokD1Directory.houseIds) { "Nomor rumah tidak valid." }
      val cleanName = residentName.trim().take(40)
      require(cleanName.length in 2..40) { "Nama pengontrak harus 2–40 karakter." }
      val cleanPhone = PhoneFormat.sanitizeInput(phone)
      require(PhoneFormat.isValidOrBlank(cleanPhone)) {
        "Nomor telepon harus 8–15 digit angka atau kosongkan."
      }

      val snap = ref.get().await()
      val createdAt = snap.getTimestamp("createdAt")
      val existingMovedOut = snap.getLong("movedOutMillis")
      val existingMovedIn = snap.getLong("movedInMillis") ?: 0L
      val finalMovedOut =
        if (snap.exists() && existingMovedOut != null && existingMovedOut > 0L) existingMovedOut
        else movedOutMillis.coerceAtLeast(0L)

      ref
        .set(
          buildTenantPayload(
            id = targetId,
            houseId = houseId,
            residentName = cleanName,
            phone = cleanPhone,
            previousEmail = previousEmail.trim().take(160),
            periodLabel = periodLabel.trim().take(60),
            status = "ended",
            movedInMillis = existingMovedIn.coerceAtLeast(0L),
            movedOutMillis = finalMovedOut,
            note = note.trim().take(200),
            updatedBy = uid,
            existingCreatedAt = createdAt,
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

  suspend fun deleteTenantHistoryRecord(recordId: String): Result<Unit> {
    val ref = tenantRef(recordId)
    return try {
      requireUserId()
      require(recordId.isNotBlank()) { "ID riwayat tidak valid." }
      ref.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, ref.path)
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
      val regSnap = runCatching { houseRegistrationRef(uid).get().await() }.getOrNull()
      val isActiveRegistered =
        regSnap != null &&
          regSnap.exists() &&
          regSnap.getString("status") == "active" &&
          regSnap.getString("houseId") == houseId
      val isLegacyOwner = existingOwner.isNotBlank() && existingOwner == uid
      if (!isActiveRegistered && !isLegacyOwner) {
        throw IllegalStateException(
          "Hanya penghuni yang terdaftar di rumah $houseId yang dapat mengubah nomor HP ini."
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

  suspend fun syncDefaultDirectoryToCloud(): Result<BlokD1Directory.DirectorySyncPlan> {
    return try {
      val uid = requireUserId()
      val ledgerSnap = ledgerRef.get().await()
      if (!ledgerSnap.exists()) {
        throw IllegalStateException("Dokumen utama Kas Blok D1 belum tersedia.")
      }
      val prevResidents = parseStringMap(ledgerSnap.get("residents"))
      val prevPhones = parseStringMap(ledgerSnap.get("residentPhones"))
      val prevEmails = parseStringMap(ledgerSnap.get("houseOwnerEmails"))
      val currentConfig =
        LedgerConfig(
          residents = prevResidents,
          residentPhones = prevPhones,
          houseOwnerEmails = prevEmails,
        )
      val plan = BlokD1Directory.computeDirectorySyncPlan(currentConfig)
      if (plan.changedHousesCount == 0) {
        return Result.success(plan)
      }

      val batch = db.batch()
      val nowMillis = System.currentTimeMillis()
      for (houseId in BlokD1Directory.houseIds) {
        val oldName = prevResidents[houseId].orEmpty().trim()
        val newName = plan.updatedResidents[houseId].orEmpty().trim()
        val oldPhone = prevPhones[houseId].orEmpty().trim()
        val newPhone = plan.updatedPhones[houseId].orEmpty().trim()
        val unrelatedNameReplaced =
          oldName.length >= 2 &&
            newName.isNotBlank() &&
            !oldName.equals(newName, ignoreCase = true) &&
            !newName.contains(oldName, ignoreCase = true)
        val phoneReplaced = oldName.length >= 2 && oldPhone.isNotBlank() && oldPhone != newPhone
        if (unrelatedNameReplaced || phoneReplaced) {
          val archiveId = newTenantRecordId()
          batch.set(
            tenantRef(archiveId),
            buildTenantPayload(
              id = archiveId,
              houseId = houseId,
              residentName = oldName,
              phone = oldPhone,
              previousEmail = prevEmails[houseId].orEmpty().trim(),
              periodLabel = "Hingga ${formatShortDate(nowMillis)}",
              status = "ended",
              movedInMillis = 0L,
              movedOutMillis = nowMillis,
              note = "Tersimpan otomatis saat sinkronisasi direktori 21 kontak warga.",
              updatedBy = uid,
              existingCreatedAt = null,
            ),
          )
        }
      }

      batch.update(
        ledgerRef,
        mapOf(
          "residents" to plan.updatedResidents,
          "residentPhones" to plan.updatedPhones,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(plan)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, ledgerRef.path)
      Result.failure(e)
    }
  }

  suspend fun applySpreadsheetMigration(bundle: SpreadsheetMigrationBundle): Result<Unit> {
    if (!bundle.contactsOnly && bundle.years.isEmpty()) {
      return Result.failure(IllegalArgumentException("Tidak ada data tahun untuk dimigrasi."))
    }
    val logPath = if (bundle.contactsOnly) ledgerRef.path else yearRef(bundle.years.first().year).path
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
            if (bundle.contactsOnly) {
              emptyList()
            } else {
              bundle.years.map { yr ->
                async {
                  val ySnap = yearRef(yr.year).get().await()
                  val mSnaps = (1..12).map { m -> async { m to monthRef(yr.year, m).get().await() } }.awaitAll()
                  YearSnapshots(yr, ySnap, mSnaps)
                }
              }
            }
          ledgerDef.await() to yearDefs.awaitAll()
        }

      if (!ledgerSnap.exists()) {
        throw IllegalStateException("Dokumen utama Kas Blok D1 belum tersedia.")
      }

      val writeOps = mutableListOf<com.google.firebase.firestore.WriteBatch.() -> Unit>()

      // Preserve prior occupant name/phone in tenant history before overwriting residents/residentPhones
      val prevResidents = parseStringMap(ledgerSnap.get("residents"))
      val prevPhones = parseStringMap(ledgerSnap.get("residentPhones"))
      val prevEmails = parseStringMap(ledgerSnap.get("houseOwnerEmails"))
      val nowMillis = System.currentTimeMillis()
      for (houseId in BlokD1Directory.houseIds) {
        val oldName = prevResidents[houseId].orEmpty().trim()
        val newName = bundle.residents[houseId].orEmpty().trim()
        val oldPhone = prevPhones[houseId].orEmpty().trim()
        val newPhone = bundle.residentPhones[houseId].orEmpty().trim()
        val nameChanged =
          oldName.length >= 2 &&
            newName.isNotBlank() &&
            !oldName.equals(newName, ignoreCase = true) &&
            !(bundle.contactsOnly && newName.contains(oldName, ignoreCase = true))
        val phoneReplaced = oldName.length >= 2 && oldPhone.isNotBlank() && oldPhone != newPhone
        if (nameChanged || phoneReplaced) {
          val archiveId = newTenantRecordId()
          val archiveRef = tenantRef(archiveId)
          val payload =
            buildTenantPayload(
              id = archiveId,
              houseId = houseId,
              residentName = oldName,
              phone = oldPhone,
              previousEmail = prevEmails[houseId].orEmpty().trim(),
              periodLabel = "Hingga ${formatShortDate(nowMillis)}",
              status = "ended",
              movedInMillis = 0L,
              movedOutMillis = nowMillis,
              note = "Tersimpan otomatis saat impor data Spreadsheet (${bundle.sourceLabel}).",
              updatedBy = uid,
              existingCreatedAt = null,
            )
          writeOps.add { set(archiveRef, payload) }
        }
      }

      // Preserve owner locks, memberUids, PIN, backup treasurers, paymentInfo, and appUpdate
      val ledgerUpdates =
        mutableMapOf<String, Any>(
          "residents" to bundle.residents,
          "residentPhones" to bundle.residentPhones,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (!bundle.contactsOnly) {
        ledgerUpdates["monthlyFee"] = bundle.monthlyFee
      }
      writeOps.add { update(ledgerRef, ledgerUpdates) }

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

      if (!bundle.contactsOnly && bundle.years.isNotEmpty()) {
        val currentCalYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val syncYear =
          bundle.years.firstOrNull { it.year == currentCalYear }?.year
            ?: bundle.years.last().year
        bestEffortSyncPublicSummaryForYear(syncYear)
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, logPath)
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

  private fun newTenantRecordId(): String = "ten_${UUID.randomUUID().toString().take(12)}"

  private fun formatShortDate(epochMillis: Long): String {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = epochMillis }
    val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
    val month = BlokD1Directory.monthNamesShort[cal.get(java.util.Calendar.MONTH)]
    val year = cal.get(java.util.Calendar.YEAR)
    return "$day $month $year"
  }

  private fun buildTenantPayload(
    id: String,
    houseId: String,
    residentName: String,
    phone: String,
    previousEmail: String,
    periodLabel: String,
    status: String,
    movedInMillis: Long,
    movedOutMillis: Long,
    note: String,
    updatedBy: String,
    existingCreatedAt: com.google.firebase.Timestamp?,
  ): Map<String, Any> =
    mapOf(
      "id" to id,
      "houseId" to houseId,
      "residentName" to residentName.trim().take(40),
      "phone" to phone.trim().take(20),
      "previousEmail" to previousEmail.trim().take(160),
      "periodLabel" to periodLabel.trim().take(60),
      "status" to status,
      "movedInMillis" to movedInMillis.coerceAtLeast(0L),
      "movedOutMillis" to movedOutMillis.coerceAtLeast(0L),
      "note" to note.trim().take(200),
      "updatedBy" to updatedBy,
      "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}
