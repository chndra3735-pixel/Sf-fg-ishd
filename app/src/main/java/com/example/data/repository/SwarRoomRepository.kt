package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdminCoinGrantSummary
import com.example.data.model.AdminLevelUpdateSummary
import com.example.data.model.AdminTestResetSummary
import com.example.data.model.BlockedUserRecord
import com.example.data.model.Conversation
import com.example.data.model.CpLevelTierConfig
import com.example.data.model.CpRelationship
import com.example.data.model.DiamondExchangeResult
import com.example.data.model.DirectMessage
import com.example.data.model.EmailAccountLock
import com.example.data.model.EmojiCatalogItem
import com.example.data.model.GiftCatalogItem
import com.example.data.model.GiftEvent
import com.example.data.model.LevelRewardClaim
import com.example.data.model.LevelTierConfig
import com.example.data.model.MomentPost
import com.example.data.model.NumericIdLookup
import com.example.data.model.RechargeAgentRecord
import com.example.data.model.RechargeScreenshotReceipt
import com.google.firebase.firestore.SetOptions
import com.example.data.model.RocketLaunchEvent
import com.example.data.model.RocketTierConfig
import com.example.data.model.RoomKickLog
import com.example.data.model.RoomMessage
import com.example.data.model.RoomPresenceMember
import com.example.data.model.RoomRocketState
import com.example.data.model.RoomSeat
import com.example.data.model.SvipRechargeRecord
import com.example.data.model.SvipSystem
import com.example.data.model.SvipTierConfig
import com.example.data.model.SwarCatalogDefaults
import com.example.data.model.SwarUserIdentity
import com.example.data.model.UserActivityLog
import com.example.data.model.UserAuditProfile
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.data.model.WalletRechargeCatalog
import com.example.data.model.WalletRechargePack
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class RoomGiftEventsSnapshot(
  val events: List<GiftEvent>,
  val isFromCache: Boolean,
)

data class RoomMessagesSnapshot(
  val roomId: String = "",
  val messages: List<RoomMessage> = emptyList(),
  val pendingWriteIds: Set<String> = emptySet(),
  val isFromCache: Boolean = false,
)

data class RoomPresenceSnapshot(
  val roomId: String = "",
  val members: List<RoomPresenceMember> = emptyList(),
  val pendingWriteUserIds: Set<String> = emptySet(),
  val isFromCache: Boolean = false,
)

class SwarRoomRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    ),
    Firebase.auth,
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun currentCanonicalEmail(emailOverride: String = ""): String {
    val candidate = emailOverride.ifBlank { auth.currentUser?.email.orEmpty() }
    return SwarUserIdentity.normalizeEmail(candidate)
  }

  private fun canonicalNumericIdForCurrent(uid: String, emailOverride: String = ""): String {
    return SwarUserIdentity.numericIdForAccount(uid, currentCanonicalEmail(emailOverride))
  }

  // --- Canonical 1-Gmail = 1-Account Lock & Cross-UID Migration ---

  suspend fun ensureCanonicalEmailAccount(
    userEmail: String,
    isEmailVerified: Boolean,
    displayName: String,
    avatarUrl: String,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanEmail = SwarUserIdentity.normalizeEmail(userEmail)
    if (!isEmailVerified || !SwarUserIdentity.isValidNormalizedEmail(cleanEmail)) {
      return@runCatching SwarUserIdentity.numericIdForUid(uid)
    }

    val lockRef = db.collection("email_accounts").document(cleanEmail)
    val lockSnap = try {
      lockRef.get().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, lockRef.path)
      null
    }

    val canonicalId = SwarUserIdentity.numericIdForAccount(uid, cleanEmail)
    if (lockSnap == null || !lockSnap.exists()) {
      val lockPayload = mapOf(
        "normalizedEmail" to cleanEmail,
        "primaryUid" to uid,
        "activeUid" to uid,
        "knownUids" to listOf(uid),
        "numericId" to canonicalId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      try {
        lockRef.set(lockPayload).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, lockRef.path)
      }
      return@runCatching canonicalId
    }

    val lock = lockSnap.toObject(EmailAccountLock::class.java, ServerTimestampBehavior.ESTIMATE)
      ?: return@runCatching canonicalId
    val effectiveNumericId = lock.numericId.takeIf { it.length == 10 && it.all(Char::isDigit) }
      ?: canonicalId
    val prevActiveUid = lock.activeUid.trim()

    if (prevActiveUid.isNotBlank() && prevActiveUid != uid) {
      migrateAccountDataToCurrentUid(
        currentUid = uid,
        previousUid = prevActiveUid,
        cleanEmail = cleanEmail,
        canonicalNumericId = effectiveNumericId,
        fallbackDisplayName = displayName,
        fallbackAvatarUrl = avatarUrl,
      )
    }

    val mergedKnownUids = (lock.knownUids + listOfNotNull(prevActiveUid.takeIf { it.isNotBlank() }, uid))
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .distinct()
      .takeLast(20)

    if (lock.activeUid != uid || uid !in lock.knownUids) {
      try {
        lockRef.update(
          mapOf(
            "activeUid" to uid,
            "knownUids" to mergedKnownUids,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        ).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, lockRef.path)
      }
    }

    val staleUids = mergedKnownUids.filter { it != uid }
    cleanupStaleMigratedUidsForSelf(
      staleUids = staleUids,
      currentUid = uid,
      canonicalNumericId = effectiveNumericId,
    )

    effectiveNumericId
  }

  private suspend fun migrateAccountDataToCurrentUid(
    currentUid: String,
    previousUid: String,
    cleanEmail: String,
    canonicalNumericId: String,
    fallbackDisplayName: String,
    fallbackAvatarUrl: String,
  ) {
    val prevUserRef = db.collection("users").document(previousUid)
    val currUserRef = db.collection("users").document(currentUid)
    val prevUser = runCatching { prevUserRef.get().await() }.getOrNull()
      ?.takeIf { it.exists() }
      ?.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
    val currUser = runCatching { currUserRef.get().await() }.getOrNull()
      ?.takeIf { it.exists() }
      ?.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)

    if (prevUser != null) {
      if (currUser == null) {
        val mergedCoins = prevUser.coins.coerceIn(0L, 999_999_999_999L)
        val mergedHp = prevUser.hp.coerceIn(0L, 999_999_999_999L)
        val safeName = SwarUserIdentity.sanitizePublicDisplayName(
          prevUser.displayName.ifBlank { fallbackDisplayName },
          fallback = "Swar User",
        ).take(40)
        val safeHandle = prevUser.handle.ifBlank { "user_${currentUid.take(6)}" }.take(30)
        val userPayload = mutableMapOf<String, Any>(
          "userId" to currentUid,
          "displayName" to safeName,
          "handle" to safeHandle,
          "avatarUrl" to prevUser.avatarUrl.ifBlank { fallbackAvatarUrl }.take(600),
          "bio" to prevUser.bio.take(160),
          "gender" to if (prevUser.gender in listOf("male", "female", "other")) prevUser.gender else "male",
          "clubTag" to prevUser.clubTag.ifBlank { "SWAR" }.take(16),
          "coins" to mergedCoins,
          "hp" to mergedHp,
          "equippedFrameLevel" to prevUser.equippedFrameLevel.coerceIn(-1L, 120L),
          "equippedTypingLevel" to prevUser.equippedTypingLevel.coerceIn(-1L, 120L),
          "equippedEntryVideoLevel" to prevUser.equippedEntryVideoLevel.coerceIn(-1L, 120L),
          "equippedCpFrameLevel" to prevUser.equippedCpFrameLevel.coerceIn(-1L, 20L),
          "equippedCpTypingLevel" to prevUser.equippedCpTypingLevel.coerceIn(-1L, 20L),
          "equippedCpEntryVideoLevel" to prevUser.equippedCpEntryVideoLevel.coerceIn(-1L, 20L),
          "equippedCpCollisionLevel" to prevUser.equippedCpCollisionLevel.coerceIn(-1L, 20L),
          "equippedRocketFrameLevel" to prevUser.equippedRocketFrameLevel.coerceIn(0L, 5L),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (prevUser.awardedRocketFrames.isNotEmpty()) {
          userPayload["awardedRocketFrames"] = prevUser.awardedRocketFrames
        }
        runCatching { currUserRef.set(userPayload).await() }
      } else {
        val mergedCoins = maxOf(currUser.coins, prevUser.coins).coerceIn(0L, 999_999_999_999L)
        val mergedHp = maxOf(currUser.hp, prevUser.hp).coerceIn(0L, 999_999_999_999L)
        val mergedRocketFrames = (prevUser.awardedRocketFrames + currUser.awardedRocketFrames)
        val updates = mutableMapOf<String, Any>(
          "coins" to mergedCoins,
          "hp" to mergedHp,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (mergedRocketFrames.isNotEmpty()) {
          updates["awardedRocketFrames"] = mergedRocketFrames
        }
        runCatching { currUserRef.update(updates).await() }
      }
    }

    // Migrate audit profile BEFORE updating email_accounts.activeUid so isBlockedByAdmin rule check passes
    val prevAuditRef = db.collection("user_audit_profiles").document(previousUid)
    val currAuditRef = db.collection("user_audit_profiles").document(currentUid)
    val prevAudit = runCatching { prevAuditRef.get().await() }.getOrNull()
      ?.takeIf { it.exists() }
      ?.toObject(UserAuditProfile::class.java, ServerTimestampBehavior.ESTIMATE)
    val currAudit = runCatching { currAuditRef.get().await() }.getOrNull()
      ?.takeIf { it.exists() }
      ?.toObject(UserAuditProfile::class.java, ServerTimestampBehavior.ESTIMATE)

    if (prevAudit != null) {
      val mergedDob = currAudit?.dobIso?.ifBlank { prevAudit.dobIso } ?: prevAudit.dobIso
      val mergedAge = AuditDateLocationHelper.calculateAgeYears(mergedDob)
        .takeIf { it > 0 }?.toLong()?.coerceIn(0L, 130L)
        ?: maxOf(currAudit?.ageYears ?: 0L, prevAudit.ageYears).coerceIn(0L, 130L)
      val usePrevLocation = currAudit == null || currAudit.locationStatus != "captured" || currAudit.locationLabel.isBlank()
      val mergedLocLabel = if (usePrevLocation) prevAudit.locationLabel else currAudit!!.locationLabel
      val mergedLocLat = if (usePrevLocation) prevAudit.locationLat else currAudit!!.locationLat
      val mergedLocLng = if (usePrevLocation) prevAudit.locationLng else currAudit!!.locationLng
      val mergedLocStatus = if (usePrevLocation) prevAudit.locationStatus else currAudit!!.locationStatus
      val mergedTerms = (currAudit?.termsAccepted == true) || prevAudit.termsAccepted
      val mergedOnboarding = (currAudit?.onboardingCompleted == true) || prevAudit.onboardingCompleted
      val safeName = prevAudit.displayName
        .ifBlank { currAudit?.displayName.orEmpty() }
        .ifBlank { fallbackDisplayName }
        .trim().take(40).ifBlank { "Swar User" }
      val safeAvatar = prevAudit.avatarUrl
        .ifBlank { currAudit?.avatarUrl.orEmpty() }
        .ifBlank { fallbackAvatarUrl }
        .trim().take(600)

      if (currAudit == null) {
        val auditPayload = mapOf(
          "userId" to currentUid,
          "numericId" to canonicalNumericId.take(20),
          "userEmail" to cleanEmail.take(120),
          "displayName" to safeName,
          "avatarUrl" to safeAvatar,
          "dobIso" to mergedDob.take(20),
          "ageYears" to mergedAge,
          "locationLabel" to mergedLocLabel.take(240),
          "locationLat" to mergedLocLat.coerceIn(-90.0, 90.0),
          "locationLng" to mergedLocLng.coerceIn(-180.0, 180.0),
          "locationStatus" to if (mergedLocStatus in listOf("pending", "captured", "denied", "unavailable")) mergedLocStatus else "unavailable",
          "termsAccepted" to mergedTerms,
          "onboardingCompleted" to mergedOnboarding,
          "isBlockedByAdmin" to prevAudit.isBlockedByAdmin,
          "firstLoginAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        runCatching { currAuditRef.set(auditPayload).await() }
      } else {
        val auditUpdates = mapOf(
          "numericId" to canonicalNumericId.take(20),
          "userEmail" to cleanEmail.take(120),
          "displayName" to safeName,
          "avatarUrl" to safeAvatar,
          "dobIso" to mergedDob.take(20),
          "ageYears" to mergedAge,
          "locationLabel" to mergedLocLabel.take(240),
          "locationLat" to mergedLocLat.coerceIn(-90.0, 90.0),
          "locationLng" to mergedLocLng.coerceIn(-180.0, 180.0),
          "locationStatus" to if (mergedLocStatus in listOf("pending", "captured", "denied", "unavailable")) mergedLocStatus else "unavailable",
          "termsAccepted" to mergedTerms,
          "onboardingCompleted" to mergedOnboarding,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        runCatching { currAuditRef.update(auditUpdates).await() }
      }
    }
  }

  private suspend fun cleanupStaleMigratedUidsForSelf(
    staleUids: List<String>,
    currentUid: String,
    canonicalNumericId: String,
  ) {
    for (staleUid in staleUids) {
      if (staleUid.isBlank() || staleUid == currentUid) continue
      val legacyId = SwarUserIdentity.numericIdForUid(staleUid)
      if (legacyId != canonicalNumericId) {
        runCatching {
          val legacyLookupRef = db.collection("numeric_id_lookup").document(legacyId)
          val legacySnap = legacyLookupRef.get().await()
          if (legacySnap.exists() && legacySnap.getString("userId") == staleUid) {
            legacyLookupRef.delete().await()
          }
        }
      }
      runCatching {
        val staleAuditRef = db.collection("user_audit_profiles").document(staleUid)
        if (staleAuditRef.get().await().exists()) {
          staleAuditRef.delete().await()
        }
      }
      runCatching {
        val staleUserRef = db.collection("users").document(staleUid)
        if (staleUserRef.get().await().exists()) {
          staleUserRef.delete().await()
        }
      }
    }
  }

  suspend fun consolidateDuplicateEmailAccountsAsAdmin(): Result<Int> = runCatching {
    val adminUid = requireUserId()
    val auditSnap = db.collection("user_audit_profiles").get().await()
    val profiles = auditSnap.toObjects(UserAuditProfile::class.java, ServerTimestampBehavior.ESTIMATE)
      .filter { it.userId.isNotBlank() }

    val existingLocksSnap = runCatching { db.collection("email_accounts").get().await() }.getOrNull()
    val existingLocks = existingLocksSnap
      ?.toObjects(EmailAccountLock::class.java, ServerTimestampBehavior.ESTIMATE)
      ?.associateBy { SwarUserIdentity.normalizeEmail(it.normalizedEmail.ifBlank { it.id }) }
      ?: emptyMap()

    val groupedByEmail = profiles
      .mapNotNull { prof ->
        val normEmail = SwarUserIdentity.normalizeEmail(prof.userEmail)
        if (SwarUserIdentity.isValidNormalizedEmail(normEmail)) normEmail to prof else null
      }
      .groupBy({ it.first }, { it.second })

    var mergedCount = 0
    for ((email, group) in groupedByEmail) {
      val lock = existingLocks[email]
      val canonicalNumericId = lock?.numericId?.takeIf { it.length == 10 && it.all(Char::isDigit) }
        ?: SwarUserIdentity.numericIdForAccount(group.first().userId, email)

      val needsLockWrite = lock == null ||
        lock.numericId != canonicalNumericId ||
        group.any { it.userId !in lock.knownUids }
      val needsProfileDedup = group.size > 1 ||
        group.any { it.numericId != canonicalNumericId || SwarUserIdentity.normalizeEmail(it.userEmail) != email }

      if (!needsLockWrite && !needsProfileDedup) continue

      val primaryCandidate = group.firstOrNull { it.userId == adminUid }
        ?: group.firstOrNull { lock != null && it.userId == lock.activeUid }
        ?: group.sortedWith(
          compareByDescending<UserAuditProfile> { it.onboardingCompleted }
            .thenByDescending { it.locationStatus == "captured" }
            .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            .thenByDescending { it.firstLoginAt?.toDate()?.time ?: 0L }
        ).first()

      val targetUid = primaryCandidate.userId
      val allGroupUids = (lock?.knownUids.orEmpty() + group.map { it.userId } + targetUid)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .takeLast(20)

      // Merge user wallet stats across group into targetUid
      val userDocs = group.mapNotNull { p ->
        runCatching { db.collection("users").document(p.userId).get().await() }.getOrNull()
          ?.takeIf { it.exists() }
          ?.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
      }
      if (userDocs.size > 1) {
        val targetUserDoc = userDocs.firstOrNull { it.userId == targetUid }
        val maxCoins = userDocs.maxOf { it.coins }.coerceIn(0L, 999_999_999_999L)
        val maxHp = userDocs.maxOf { it.hp }.coerceIn(0L, 999_999_999_999L)
        if (targetUserDoc != null && (maxCoins > targetUserDoc.coins || maxHp > targetUserDoc.hp)) {
          runCatching {
            db.collection("users").document(targetUid).update(
              mapOf(
                "coins" to maxCoins,
                "hp" to maxHp,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            ).await()
          }
        }
      }

      // Merge audit profile attributes into primaryCandidate
      val bestProfile = group.firstOrNull { it.onboardingCompleted && it.locationStatus == "captured" }
        ?: primaryCandidate
      val mergedDob = group.firstOrNull { AuditDateLocationHelper.calculateAgeYears(it.dobIso) >= 18 }?.dobIso
        ?: primaryCandidate.dobIso.ifBlank { bestProfile.dobIso }
      val mergedAge = AuditDateLocationHelper.calculateAgeYears(mergedDob)
        .takeIf { it > 0 }?.toLong()?.coerceIn(0L, 130L)
        ?: group.maxOf { it.ageYears }.coerceIn(0L, 130L)
      val locSource = group.firstOrNull { it.locationStatus == "captured" && it.locationLabel.isNotBlank() }
        ?: primaryCandidate
      val anyBlocked = group.any { it.isBlockedByAdmin }
      val anyTerms = group.any { it.termsAccepted }
      val anyOnboarding = group.any { it.onboardingCompleted }
      val safeName = primaryCandidate.displayName.ifBlank { bestProfile.displayName }.trim().take(40).ifBlank { "Swar User" }
      val safeAvatar = primaryCandidate.avatarUrl.ifBlank { bestProfile.avatarUrl }.trim().take(600)

      runCatching {
        db.collection("user_audit_profiles").document(targetUid).update(
          mapOf(
            "numericId" to canonicalNumericId.take(20),
            "userEmail" to email.take(120),
            "displayName" to safeName,
            "avatarUrl" to safeAvatar,
            "dobIso" to mergedDob.take(20),
            "ageYears" to mergedAge,
            "locationLabel" to locSource.locationLabel.take(240),
            "locationLat" to locSource.locationLat.coerceIn(-90.0, 90.0),
            "locationLng" to locSource.locationLng.coerceIn(-180.0, 180.0),
            "locationStatus" to if (locSource.locationStatus in listOf("pending", "captured", "denied", "unavailable")) locSource.locationStatus else "unavailable",
            "termsAccepted" to anyTerms,
            "onboardingCompleted" to anyOnboarding,
            "isBlockedByAdmin" to anyBlocked,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        ).await()
      }

      // Lock email_accounts/{email}
      val lockRef = db.collection("email_accounts").document(email)
      if (lock == null) {
        runCatching {
          lockRef.set(
            mapOf(
              "normalizedEmail" to email,
              "primaryUid" to targetUid,
              "activeUid" to targetUid,
              "knownUids" to allGroupUids,
              "numericId" to canonicalNumericId,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          ).await()
        }
      } else {
        runCatching {
          lockRef.update(
            mapOf(
              "activeUid" to targetUid,
              "knownUids" to allGroupUids,
              "numericId" to canonicalNumericId,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          ).await()
        }
      }

      // Sync canonical numeric_id_lookup
      runCatching {
        db.collection("numeric_id_lookup").document(canonicalNumericId).set(
          mapOf(
            "userId" to targetUid,
            "numericId" to canonicalNumericId,
            "displayName" to safeName,
            "avatarUrl" to safeAvatar,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        ).await()
      }

      // Delete duplicate audit, user, and legacy lookup docs
      for (dupProfile in group) {
        val dupUid = dupProfile.userId
        if (dupUid == targetUid) continue
        val legacyUidNumeric = SwarUserIdentity.numericIdForUid(dupUid)
        if (legacyUidNumeric != canonicalNumericId) {
          deleteSingleDocIfPresent(db.collection("numeric_id_lookup").document(legacyUidNumeric))
        }
        val dupLookups = runCatching {
          db.collection("numeric_id_lookup").whereEqualTo("userId", dupUid).get().await()
        }.getOrNull()
        dupLookups?.documents?.forEach { doc ->
          if (doc.id != canonicalNumericId) {
            runCatching { doc.reference.delete().await() }
          }
        }
        deleteSingleDocIfPresent(db.collection("user_audit_profiles").document(dupUid))
        deleteSingleDocIfPresent(db.collection("users").document(dupUid))
        mergedCount++
      }

      val targetLegacyNumeric = SwarUserIdentity.numericIdForUid(targetUid)
      if (targetLegacyNumeric != canonicalNumericId) {
        val legacySnap = runCatching { db.collection("numeric_id_lookup").document(targetLegacyNumeric).get().await() }.getOrNull()
        if (legacySnap != null && legacySnap.exists() && legacySnap.getString("userId") == targetUid) {
          runCatching { legacySnap.reference.delete().await() }
        }
      }
    }

    mergedCount
  }

  // --- User Profile ---

  fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
    val docRef = db.collection("users").document(uid)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error -> handleFlowError(error, OperationType.GET, docRef.path, uid); throw error }
    )
  }

  suspend fun ensureUserProfile(
    displayName: String,
    avatarUrl: String,
  ): Result<UserProfile> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    val existing = docRef.get().await()
    if (existing.exists()) {
      val profile = existing.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
      if (profile != null) return@runCatching profile
    }
    val safeName = SwarUserIdentity.sanitizePublicDisplayName(displayName, fallback = "Swar User").take(40)
    val safeHandle = safeName.lowercase().replace(Regex("[^a-z0-9_]"), "_").take(20).ifBlank { "user_${uid.take(6)}" }
    val payload = mapOf(
      "userId" to uid,
      "displayName" to safeName,
      "handle" to safeHandle,
      "avatarUrl" to avatarUrl.take(600),
      "bio" to "SwarRoom पर लाइव बातचीत और संगीत!",
      "gender" to "male",
      "clubTag" to "SWAR",
      "coins" to 1500L,
      "hp" to 0L,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
      docRef.get().await().toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
        ?: UserProfile(id = uid, userId = uid, displayName = safeName, handle = safeHandle, avatarUrl = avatarUrl)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun updateUserProfile(
    displayName: String,
    handle: String,
    bio: String,
    gender: String,
    clubTag: String,
    avatarUrl: String? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    val updates = mutableMapOf<String, Any>(
      "displayName" to SwarUserIdentity.sanitizePublicDisplayName(displayName, fallback = "Swar User").take(40),
      "handle" to handle.trim().take(30).ifBlank { "swar_${uid.take(6)}" },
      "bio" to bio.trim().take(160),
      "gender" to if (gender in listOf("male", "female", "other")) gender else "other",
      "clubTag" to clubTag.trim().take(16).ifBlank { "SWAR" },
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (avatarUrl != null) {
      updates["avatarUrl"] = avatarUrl.take(600)
    }
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun updateEquippedCosmetics(
    frameLevel: Long? = null,
    typingLevel: Long? = null,
    entryVideoLevel: Long? = null,
    cpFrameLevel: Long? = null,
    cpTypingLevel: Long? = null,
    cpEntryVideoLevel: Long? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    val updates = mutableMapOf<String, Any>(
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (frameLevel != null) {
      updates["equippedFrameLevel"] = frameLevel.coerceIn(-1L, 120L)
      updates["equippedRocketFrameLevel"] = 0L
    }
    if (typingLevel != null) {
      updates["equippedTypingLevel"] = typingLevel.coerceIn(-1L, 120L)
    }
    if (entryVideoLevel != null) {
      updates["equippedEntryVideoLevel"] = entryVideoLevel.coerceIn(-1L, 120L)
    }
    if (cpFrameLevel != null) {
      updates["equippedCpFrameLevel"] = cpFrameLevel.coerceIn(-1L, 20L)
    }
    if (cpTypingLevel != null) {
      updates["equippedCpTypingLevel"] = cpTypingLevel.coerceIn(-1L, 20L)
    }
    if (cpEntryVideoLevel != null) {
      updates["equippedCpEntryVideoLevel"] = cpEntryVideoLevel.coerceIn(-1L, 20L)
    }
    if (updates.size <= 1) return@runCatching
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun getUserProfile(uid: String): UserProfile? {
    val docRef = db.collection("users").document(uid)
    return try {
      docRef.get().await().toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      null
    }
  }

  // --- Voice Rooms ---

  fun observePublicRooms(): Flow<List<VoiceRoom>> = flow {
    val uid = requireUserId()
    val query = db.collection("rooms").whereEqualTo("isPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(VoiceRoom::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rooms", uid); throw error }
    )
  }

  fun observeRoom(roomId: String): Flow<VoiceRoom?> = flow {
    val uid = requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(VoiceRoom::class.java, ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error -> handleFlowError(error, OperationType.GET, docRef.path, uid); throw error }
    )
  }

  suspend fun getRoom(roomId: String): VoiceRoom? {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    return try {
      docRef.get().await().toObject(VoiceRoom::class.java, ServerTimestampBehavior.ESTIMATE)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      null
    }
  }

  suspend fun createRoom(
    title: String,
    category: String,
    backgroundTheme: String,
    clubTag: String,
    welcomeNotice: String,
    coverUrl: String,
    seatCount: Int,
    hostProfile: UserProfile,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val roomId = "room_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val roomRef = db.collection("rooms").document(roomId)
    val validatedSeats = seatCount.coerceIn(1, 22)
    val roomCode = (100000..999999).random().toString()
    val safeTheme = if (backgroundTheme in listOf("stadium", "aurora", "neon", "sunset", "custom")) backgroundTheme else "stadium"

    val batch = db.batch()
    val roomPayload = mapOf(
      "ownerId" to uid,
      "ownerName" to SwarUserIdentity.sanitizePublicDisplayName(hostProfile.displayName, fallback = "Host").take(40),
      "ownerAvatarUrl" to hostProfile.avatarUrl.take(600),
      "title" to title.trim().take(60).ifBlank { "लाइव वॉइस रूम" },
      "roomCode" to roomCode,
      "category" to category.trim().take(24).ifBlank { "लोकप्रिय" },
      "coverUrl" to coverUrl.take(600),
      "backgroundTheme" to safeTheme,
      "themeBackgroundUrl" to "",
      "clubTag" to clubTag.trim().take(16).ifBlank { hostProfile.clubTag.ifBlank { "SWAR" } },
      "welcomeNotice" to welcomeNotice.trim().take(200).ifBlank {
        "SwarRoom में आपका स्वागत है। कृपया एक दूसरे का सम्मान करें और सभ्य तरीके से चैट करें।"
      },
      "seatCount" to validatedSeats.toLong(),
      "managerUids" to emptyList<String>(),
      "isPinLocked" to false,
      "roomPin" to "",
      "listenerCount" to 1L,
      "isLive" to true,
      "isPublic" to true,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    batch.set(roomRef, roomPayload)

    for (index in 0 until validatedSeats) {
      val seatRef = roomRef.collection("seats").document("seat_$index")
      val isHostSeat = index == 0
      val seatPayload = mapOf(
        "roomId" to roomId,
        "roomOwnerId" to uid,
        "isRoomPublic" to true,
        "seatIndex" to index.toLong(),
        "occupantUid" to if (isHostSeat) uid else "",
        "occupantName" to if (isHostSeat) {
          SwarUserIdentity.sanitizePublicDisplayName(hostProfile.displayName, fallback = "Host").take(40)
        } else {
          ""
        },
        "occupantAvatarUrl" to if (isHostSeat) hostProfile.avatarUrl.take(600) else "",
        "isLocked" to false,
        "isMuted" to false,
        "isSpeaking" to false,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      batch.set(seatRef, seatPayload)
    }

    try {
      batch.commit().await()
      sendRoomSystemMessage(
        roomId = roomId,
        roomOwnerId = uid,
        isRoomPublic = true,
        senderName = SwarUserIdentity.sanitizePublicDisplayName(hostProfile.displayName, fallback = "Host"),
        senderAvatarUrl = hostProfile.avatarUrl,
        text = "${SwarUserIdentity.sanitizePublicDisplayName(hostProfile.displayName, fallback = "Host")} का कमरे में स्वागत है",
        messageType = "join",
        badgeTag = clubTag.ifBlank { "HOST" },
      )
      roomId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, roomRef.path)
      throw e
    }
  }

  suspend fun ensureMinimumSeats(room: VoiceRoom, targetSeatCount: Int = 22): Result<Unit> = runCatching {
    val uid = requireUserId()
    if (room.ownerId != uid) return@runCatching
    val seatsCollection = db.collection("rooms").document(room.id).collection("seats")
    val existing = seatsCollection.whereEqualTo("isRoomPublic", room.isPublic).get().await()
    val existingIndices = existing.documents
      .mapNotNull { it.getLong("seatIndex")?.toInt() }
      .toSet()
    val missingIndices = (0 until targetSeatCount).filter { it !in existingIndices }
    if (missingIndices.isEmpty()) return@runCatching
    val batch = db.batch()
    missingIndices.forEach { index ->
      val seatRef = seatsCollection.document("seat_$index")
      val seatPayload = mapOf(
        "roomId" to room.id,
        "roomOwnerId" to room.ownerId,
        "isRoomPublic" to room.isPublic,
        "seatIndex" to index.toLong(),
        "occupantUid" to "",
        "occupantName" to "",
        "occupantAvatarUrl" to "",
        "isLocked" to false,
        "isMuted" to false,
        "isSpeaking" to false,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      batch.set(seatRef, seatPayload)
    }
    try {
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "rooms/${room.id}/seats")
      throw e
    }
  }

  suspend fun updateRoomSettings(
    roomId: String,
    title: String,
    backgroundTheme: String,
    welcomeNotice: String,
    coverUrl: String? = null,
    themeBackgroundUrl: String? = null,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    val safeTheme = if (backgroundTheme in listOf("stadium", "aurora", "neon", "sunset", "custom")) {
      backgroundTheme
    } else {
      "stadium"
    }
    val updates = mutableMapOf<String, Any>(
      "title" to title.trim().take(60).ifBlank { "लाइव वॉइस रूम" },
      "backgroundTheme" to safeTheme,
      "welcomeNotice" to welcomeNotice.trim().take(200),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (coverUrl != null) {
      updates["coverUrl"] = coverUrl.trim().take(600)
    }
    if (themeBackgroundUrl != null) {
      updates["themeBackgroundUrl"] = themeBackgroundUrl.trim().take(800)
    }
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun updateRoomIdentity(
    roomId: String,
    title: String,
    welcomeNotice: String,
    coverUrl: String? = null,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    val updates = mutableMapOf<String, Any>(
      "title" to title.trim().take(60).ifBlank { "लाइव वॉइस रूम" },
      "welcomeNotice" to welcomeNotice.trim().take(200),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (coverUrl != null) {
      updates["coverUrl"] = coverUrl.trim().take(600)
    }
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun updateRoomTheme(
    roomId: String,
    backgroundTheme: String,
    themeBackgroundUrl: String,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    val safeTheme = if (backgroundTheme in listOf("stadium", "aurora", "neon", "sunset", "custom")) {
      backgroundTheme
    } else {
      "stadium"
    }
    val updates = mapOf(
      "backgroundTheme" to safeTheme,
      "themeBackgroundUrl" to themeBackgroundUrl.trim().take(800),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun updateRoomManagers(
    roomId: String,
    managerUids: List<String>,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    val sanitized = managerUids
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .distinct()
      .take(5)
    try {
      docRef.update(
        mapOf(
          "managerUids" to sanitized,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun updateRoomPinLock(
    roomId: String,
    isPinLocked: Boolean,
    roomPin: String,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    val cleanPin = roomPin.filter { it.isDigit() }.take(8)
    require(!isPinLocked || cleanPin.length in 4..8) {
      "रूम लॉक करने के लिए 4 से 8 अंकों का पिन कोड डालें।"
    }
    try {
      docRef.update(
        mapOf(
          "isPinLocked" to isPinLocked,
          "roomPin" to if (isPinLocked) cleanPin else "",
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun resizeRoomSeats(
    room: VoiceRoom,
    newSeatCount: Int,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(room.ownerId == uid) { "केवल रूम होस्ट ही सीटों की संख्या बदल सकते हैं।" }
    val safeCount = newSeatCount.coerceIn(1, 22)
    val roomRef = db.collection("rooms").document(room.id)
    val seatsCollection = roomRef.collection("seats")
    val existing = seatsCollection.whereEqualTo("isRoomPublic", room.isPublic).get().await()
    val existingIndices = existing.documents
      .mapNotNull { it.getLong("seatIndex")?.toInt() }
      .toSet()

    val batch = db.batch()
    batch.update(
      roomRef,
      mapOf(
        "seatCount" to safeCount.toLong(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    )

    for (index in 0 until safeCount) {
      if (index !in existingIndices) {
        val seatRef = seatsCollection.document("seat_$index")
        val seatPayload = mapOf(
          "roomId" to room.id,
          "roomOwnerId" to room.ownerId,
          "isRoomPublic" to room.isPublic,
          "seatIndex" to index.toLong(),
          "occupantUid" to "",
          "occupantName" to "",
          "occupantAvatarUrl" to "",
          "isLocked" to false,
          "isMuted" to false,
          "isSpeaking" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        batch.set(seatRef, seatPayload)
      }
    }

    existing.documents.forEach { doc ->
      val idx = doc.getLong("seatIndex")?.toInt() ?: 0
      if (idx >= safeCount) {
        batch.delete(doc.reference)
      }
    }

    try {
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
      throw e
    }
  }

  suspend fun upsertNumericIdLookup(
    displayName: String,
    avatarUrl: String,
    userEmail: String = "",
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val numericId = canonicalNumericIdForCurrent(uid, userEmail)
    val docRef = db.collection("numeric_id_lookup").document(numericId)
    val payload = mapOf(
      "userId" to uid,
      "numericId" to numericId,
      "displayName" to displayName.trim().take(40).ifBlank { "Swar User" },
      "avatarUrl" to avatarUrl.trim().take(600),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
      val legacyUidNumeric = SwarUserIdentity.numericIdForUid(uid)
      if (legacyUidNumeric != numericId) {
        runCatching {
          val legacyRef = db.collection("numeric_id_lookup").document(legacyUidNumeric)
          val legacySnap = legacyRef.get().await()
          if (legacySnap.exists() && legacySnap.getString("userId") == uid) {
            legacyRef.delete().await()
          }
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  suspend fun findUserByNumericId(numericId: String): NumericIdLookup? {
    requireUserId()
    val cleanId = numericId.filter { it.isDigit() }
    if (cleanId.length != 10) return null
    val docRef = db.collection("numeric_id_lookup").document(cleanId)
    return try {
      val snap = docRef.get().await()
      if (snap.exists()) snap.toObject(NumericIdLookup::class.java, ServerTimestampBehavior.ESTIMATE)
      else null
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      null
    }
  }

  fun observeRoomKickLogs(roomId: String): Flow<List<RoomKickLog>> = flow {
    val uid = requireUserId()
    val query = db.collection("rooms").document(roomId).collection("kick_logs")
      .whereEqualTo("isRoomPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(RoomKickLog::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.kickedAtMs }
            .take(80)
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rooms/$roomId/kick_logs", uid); throw error }
    )
  }

  suspend fun createRoomKickLog(
    room: VoiceRoom,
    actor: UserProfile,
    actorRole: String,
    targetUid: String,
    targetName: String,
    targetAvatarUrl: String,
    reason: String = "रूम से बाहर किया गया",
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanTarget = targetUid.trim()
    require(cleanTarget.isNotBlank() && cleanTarget != room.ownerId) {
      "रूम ओनर को किक आउट नहीं किया जा सकता।"
    }
    if (isAdminUid(cleanTarget)) {
      throw IllegalStateException("सुपर एडमिन को किसी भी रूम से किक आउट नहीं किया जा सकता।")
    }
    val safeRole = if (actorRole == "manager") "manager" else "owner"
    val logId = "kick_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = db.collection("rooms").document(room.id).collection("kick_logs").document(logId)
    val payload = mapOf(
      "roomId" to room.id,
      "roomOwnerId" to room.ownerId,
      "isRoomPublic" to room.isPublic,
      "actorUid" to uid,
      "actorNumericId" to canonicalNumericIdForCurrent(uid).take(20),
      "actorName" to actor.displayName.trim().take(40).ifBlank { "Admin" },
      "actorAvatarUrl" to actor.avatarUrl.trim().take(600),
      "actorRole" to safeRole,
      "targetUid" to targetUid.trim().take(128),
      "targetNumericId" to SwarUserIdentity.numericIdForUid(targetUid).take(20),
      "targetName" to targetName.trim().take(40).ifBlank { "Member" },
      "targetAvatarUrl" to targetAvatarUrl.trim().take(600),
      "reason" to reason.trim().take(200),
      "kickedAtMs" to System.currentTimeMillis(),
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun isUserKickedFromRoom(
    roomId: String,
    targetUid: String = "",
  ): Boolean {
    val uid = targetUid.trim().ifBlank { requireUserId() }
    if (roomId.isBlank() || uid.isBlank()) return false
    val colRef = db.collection("rooms").document(roomId).collection("kick_logs")
    return try {
      val snap = colRef
        .whereEqualTo("targetUid", uid)
        .limit(1)
        .get()
        .await()
      !snap.isEmpty
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, colRef.path)
      false
    }
  }

  suspend fun removeUserFromRoomKickList(
    roomId: String,
    logId: String,
    targetUid: String,
  ): Result<Int> = runCatching {
    requireUserId()
    val kickCol = db.collection("rooms").document(roomId).collection("kick_logs")
    val refsToDelete = LinkedHashMap<String, DocumentReference>()
    if (logId.isNotBlank()) {
      val specificRef = kickCol.document(logId)
      val snap = try {
        specificRef.get().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        null
      }
      if (snap?.exists() == true) {
        refsToDelete[specificRef.id] = specificRef
      }
    }
    if (targetUid.isNotBlank()) {
      val matching = try {
        kickCol.whereEqualTo("targetUid", targetUid).get().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, kickCol.path)
        throw e
      }
      matching.documents.forEach { doc ->
        refsToDelete[doc.id] = doc.reference
      }
    }
    if (refsToDelete.isEmpty()) return@runCatching 0
    deleteRefsInBatches(refsToDelete.values.toList(), kickCol.path)
  }

  // --- Cloud Cross-Room & Direct Inbox User Blocks ---

  fun observeMyBlockedUsers(): Flow<List<BlockedUserRecord>> = flow {
    val uid = requireUserId()
    val query = db.collection("user_blocks").whereEqualTo("blockerUid", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(BlockedUserRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "user_blocks", uid); throw error }
    )
  }

  fun observeUsersBlockingMe(): Flow<Set<String>> = flow {
    val uid = requireUserId()
    val query = db.collection("user_blocks").whereEqualTo("blockedUid", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(BlockedUserRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            .mapNotNull { it.blockerUid.trim().takeIf(String::isNotBlank) }
            .toSet()
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "user_blocks", uid); throw error }
    )
  }

  suspend fun blockUser(
    blockedUid: String,
    blockedName: String,
    blockedAvatarUrl: String,
    blockedNumericId: String = "",
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanTarget = blockedUid.trim().take(128)
    require(cleanTarget.isNotBlank() && cleanTarget != uid) { "Invalid block target" }
    val blockId = "${uid}_${cleanTarget}"
    val docRef = db.collection("user_blocks").document(blockId)
    val safeName = blockedName.trim().take(40).ifBlank { "यूज़र" }
    val safeAvatar = blockedAvatarUrl.trim().take(600)
    val safeNumeric = blockedNumericId.trim().ifBlank {
      SwarUserIdentity.numericIdForUid(cleanTarget)
    }.take(20)
    try {
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(
          mapOf(
            "blockedName" to safeName,
            "blockedAvatarUrl" to safeAvatar,
            "blockedNumericId" to safeNumeric,
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "blockerUid" to uid,
            "blockedUid" to cleanTarget,
            "blockedName" to safeName,
            "blockedAvatarUrl" to safeAvatar,
            "blockedNumericId" to safeNumeric,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  suspend fun unblockUser(blockedUid: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanTarget = blockedUid.trim().take(128)
    if (cleanTarget.isBlank() || cleanTarget == uid) return@runCatching
    val docRef = db.collection("user_blocks").document("${uid}_${cleanTarget}")
    try {
      val snap = docRef.get().await()
      if (snap.exists()) {
        docRef.delete().await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  suspend fun isBlockedBetween(uidA: String, uidB: String): Boolean {
    val cleanA = uidA.trim().take(128)
    val cleanB = uidB.trim().take(128)
    if (cleanA.isBlank() || cleanB.isBlank() || cleanA == cleanB) return false
    return try {
      val forward = db.collection("user_blocks").document("${cleanA}_${cleanB}").get().await()
      if (forward.exists()) return true
      val reverse = db.collection("user_blocks").document("${cleanB}_${cleanA}").get().await()
      reverse.exists()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      false
    }
  }

  suspend fun adjustListenerCount(roomId: String, delta: Long): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(docRef)
        if (!snap.exists()) return@runTransaction
        val current = snap.getLong("listenerCount") ?: 1L
        val next = (current + delta).coerceIn(0L, 9999L)
        tx.update(docRef, mapOf("listenerCount" to next, "updatedAt" to FieldValue.serverTimestamp()))
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun syncRoomListenerCount(roomId: String, exactCount: Long): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    val clamped = exactCount.coerceIn(0L, 9999L)
    try {
      docRef.update(
        mapOf(
          "listenerCount" to clamped,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun deleteRoom(roomId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("rooms").document(roomId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  // --- Room Seats ---

  fun observeRoomSeats(roomId: String): Flow<List<RoomSeat>> = flow {
    val uid = requireUserId()
    val query = db.collection("rooms").document(roomId).collection("seats")
      .whereEqualTo("isRoomPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(RoomSeat::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.seatIndex }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rooms/$roomId/seats", uid); throw error }
    )
  }

  suspend fun claimSeat(roomId: String, seatIndex: Int, profile: UserProfile): Result<Unit> = runCatching {
    val uid = requireUserId()
    val seatRef = db.collection("rooms").document(roomId).collection("seats").document("seat_$seatIndex")
    try {
      seatRef.update(
        mapOf(
          "occupantUid" to uid,
          "occupantName" to profile.displayName.take(40).ifBlank { "Speaker" },
          "occupantAvatarUrl" to profile.avatarUrl.take(600),
          "isMuted" to false,
          "isSpeaking" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
      throw e
    }
  }

  suspend fun moveToSeat(
    roomId: String,
    vacateSeatIndices: List<Int>,
    targetSeatIndex: Int,
    profile: UserProfile,
    preserveMuted: Boolean = false,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val seatsCollection = db.collection("rooms").document(roomId).collection("seats")
    val batch = db.batch()
    val emptyUpdates = mapOf(
      "occupantUid" to "",
      "occupantName" to "",
      "occupantAvatarUrl" to "",
      "isMuted" to false,
      "isSpeaking" to false,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    vacateSeatIndices
      .distinct()
      .filter { it != targetSeatIndex }
      .forEach { oldIdx ->
        batch.update(seatsCollection.document("seat_$oldIdx"), emptyUpdates)
      }
    val targetUpdates = mutableMapOf<String, Any>(
      "occupantUid" to uid,
      "occupantName" to profile.displayName.take(40).ifBlank { "Speaker" },
      "occupantAvatarUrl" to profile.avatarUrl.take(600),
      "isSpeaking" to false,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (!preserveMuted) {
      targetUpdates["isMuted"] = false
    }
    batch.update(seatsCollection.document("seat_$targetSeatIndex"), targetUpdates)
    try {
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/seats/seat_$targetSeatIndex")
      throw e
    }
  }

  suspend fun leaveSeat(roomId: String, seatIndex: Int): Result<Unit> = runCatching {
    requireUserId()
    val seatRef = db.collection("rooms").document(roomId).collection("seats").document("seat_$seatIndex")
    try {
      seatRef.update(
        mapOf(
          "occupantUid" to "",
          "occupantName" to "",
          "occupantAvatarUrl" to "",
          "isMuted" to false,
          "isSpeaking" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
      throw e
    }
  }

  suspend fun updateSeatAudioState(
    roomId: String,
    seatIndex: Int,
    isMuted: Boolean,
    isSpeaking: Boolean,
  ): Result<Unit> = runCatching {
    requireUserId()
    val seatRef = db.collection("rooms").document(roomId).collection("seats").document("seat_$seatIndex")
    try {
      seatRef.update(
        mapOf(
          "isMuted" to isMuted,
          "isSpeaking" to isSpeaking,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
      throw e
    }
  }

  suspend fun toggleSeatLock(roomId: String, seatIndex: Int, lock: Boolean): Result<Unit> = runCatching {
    requireUserId()
    val seatRef = db.collection("rooms").document(roomId).collection("seats").document("seat_$seatIndex")
    try {
      val updates = mutableMapOf<String, Any>(
        "isLocked" to lock,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (lock) {
        updates["occupantUid"] = ""
        updates["occupantName"] = ""
        updates["occupantAvatarUrl"] = ""
        updates["isSpeaking"] = false
      }
      seatRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
      throw e
    }
  }

  suspend fun vacateUserSeatsInRoom(
    roomId: String,
    seatIndexHint: Int? = null,
    targetUid: String? = null,
  ): Result<Int> = runCatching {
    val uid = targetUid?.takeIf { it.isNotBlank() } ?: requireUserId()
    val seatsCollection = db.collection("rooms").document(roomId).collection("seats")
    val emptyUpdates = mapOf(
      "occupantUid" to "",
      "occupantName" to "",
      "occupantAvatarUrl" to "",
      "isMuted" to false,
      "isSpeaking" to false,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    var vacatedCount = 0
    try {
      val matching = seatsCollection
        .whereEqualTo("isRoomPublic", true)
        .whereEqualTo("occupantUid", uid)
        .get()
        .await()
      if (!matching.isEmpty) {
        val batch = db.batch()
        matching.documents.forEach { doc ->
          batch.update(doc.reference, emptyUpdates)
          vacatedCount++
        }
        batch.commit().await()
      } else if (seatIndexHint != null) {
        val seatRef = seatsCollection.document("seat_$seatIndexHint")
        val snap = seatRef.get().await()
        if (snap.exists() && snap.getString("occupantUid") == uid) {
          seatRef.update(emptyUpdates).await()
          vacatedCount++
        }
      }
      vacatedCount
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/seats")
      throw e
    }
  }

  suspend fun updateUserSeatProfile(
    roomId: String,
    displayName: String,
    avatarUrl: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val safeName = SwarUserIdentity.sanitizePublicDisplayName(displayName, fallback = "Swar User").take(40)
    val safeAvatar = avatarUrl.take(600)
    val roomRef = db.collection("rooms").document(roomId)
    try {
      val roomSnap = roomRef.get().await()
      if (roomSnap.exists() && roomSnap.getString("ownerId") == uid) {
        roomRef.update(
          mapOf(
            "ownerName" to safeName,
            "ownerAvatarUrl" to safeAvatar,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      val matchingSeats = roomRef.collection("seats")
        .whereEqualTo("isRoomPublic", true)
        .whereEqualTo("occupantUid", uid)
        .get()
        .await()
      if (!matchingSeats.isEmpty) {
        val batch = db.batch()
        matchingSeats.documents.forEach { doc ->
          batch.update(
            doc.reference,
            mapOf(
              "occupantName" to safeName,
              "occupantAvatarUrl" to safeAvatar,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
      throw e
    }
  }

  // --- Real-Time Room Text Messages ---

  fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> =
    observeRoomMessagesSnapshot(roomId).map { it.messages }

  fun observeRoomMessagesSnapshot(roomId: String): Flow<RoomMessagesSnapshot> = flow {
    val uid = requireUserId()
    val query = db.collection("rooms").document(roomId).collection("messages")
      .whereEqualTo("isRoomPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          val pendingIds = snapshot.documents
            .asSequence()
            .filter { it.metadata.hasPendingWrites() }
            .map { it.id }
            .toSet()
          val list = snapshot.toObjects(RoomMessage::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
          RoomMessagesSnapshot(
            roomId = roomId,
            messages = list,
            pendingWriteIds = pendingIds,
            isFromCache = snapshot.metadata.isFromCache,
          )
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rooms/$roomId/messages", uid); throw error }
    )
  }

  suspend fun sendRoomMessage(
    room: VoiceRoom,
    sender: UserProfile,
    text: String,
    messageType: String = "text",
    emojiId: String = "",
    emojiImageUrl: String = "",
    emojiSymbol: String = "",
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanText = text.trim().take(500)
    require(cleanText.isNotEmpty()) { "Message cannot be empty" }
    val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val msgRef = db.collection("rooms").document(room.id).collection("messages").document(msgId)
    val payload = buildMap<String, Any> {
      put("roomId", room.id)
      put("roomOwnerId", room.ownerId)
      put("isRoomPublic", room.isPublic)
      put("senderUid", uid)
      put("senderName", sender.displayName.take(40).ifBlank { "User" })
      put("senderAvatarUrl", sender.avatarUrl.take(600))
      put("text", cleanText)
      put("messageType", if (messageType in listOf("text", "join", "gift", "emoji")) messageType else "text")
      put("badgeTag", sender.clubTag.take(24))
      put("createdAt", FieldValue.serverTimestamp())
      val cleanEmojiId = emojiId.trim().take(128)
      val cleanEmojiImageUrl = emojiImageUrl.trim().take(800)
      val cleanEmojiSymbol = emojiSymbol.trim().take(16)
      if (cleanEmojiId.isNotEmpty()) put("emojiId", cleanEmojiId)
      if (cleanEmojiImageUrl.isNotEmpty()) put("emojiImageUrl", cleanEmojiImageUrl)
      if (cleanEmojiSymbol.isNotEmpty()) put("emojiSymbol", cleanEmojiSymbol)
    }
    try {
      msgRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, msgRef.path)
      throw e
    }
  }

  suspend fun sendRoomSystemMessage(
    roomId: String,
    roomOwnerId: String,
    isRoomPublic: Boolean,
    senderName: String,
    senderAvatarUrl: String,
    text: String,
    messageType: String,
    badgeTag: String,
  ) {
    val uid = requireUserId()
    val msgId = "sys_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val msgRef = db.collection("rooms").document(roomId).collection("messages").document(msgId)
    val payload = mapOf(
      "roomId" to roomId,
      "roomOwnerId" to roomOwnerId,
      "isRoomPublic" to isRoomPublic,
      "senderUid" to uid,
      "senderName" to senderName.take(40).ifBlank { "User" },
      "senderAvatarUrl" to senderAvatarUrl.take(600),
      "text" to text.trim().take(500).ifBlank { "Joined room" },
      "messageType" to if (messageType in listOf("text", "join", "gift", "emoji")) messageType else "join",
      "badgeTag" to badgeTag.take(24),
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      msgRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, msgRef.path)
    }
  }

  suspend fun deleteUserJoinMessagesInRoom(
    roomId: String,
    targetUid: String? = null,
  ): Result<Int> = runCatching {
    val uid = targetUid?.takeIf { it.isNotBlank() } ?: requireUserId()
    val msgCollection = db.collection("rooms").document(roomId).collection("messages")
    val matching = msgCollection
      .whereEqualTo("isRoomPublic", true)
      .whereEqualTo("senderUid", uid)
      .get()
      .await()
    val joinDocs = matching.documents.filter { it.getString("messageType") == "join" }
    if (joinDocs.isEmpty()) return@runCatching 0
    val batch = db.batch()
    joinDocs.forEach { doc -> batch.delete(doc.reference) }
    batch.commit().await()
    joinDocs.size
  }

  // --- Live Room Presence & Seat Heartbeats ---

  fun observeRoomPresence(roomId: String): Flow<List<RoomPresenceMember>> =
    observeRoomPresenceSnapshot(roomId).map { it.members }

  fun observeRoomPresenceSnapshot(roomId: String): Flow<RoomPresenceSnapshot> = flow {
    val uid = requireUserId()
    val query = db.collection("rooms").document(roomId).collection("presence")
      .whereEqualTo("isRoomPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          val pendingUids = snapshot.documents
            .asSequence()
            .filter { it.metadata.hasPendingWrites() }
            .map { it.id }
            .toSet()
          val list = snapshot.toObjects(RoomPresenceMember::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.joinedAt ?: Timestamp(0, 0) }
          RoomPresenceSnapshot(
            roomId = roomId,
            members = list,
            pendingWriteUserIds = pendingUids,
            isFromCache = snapshot.metadata.isFromCache,
          )
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rooms/$roomId/presence", uid); throw error }
    )
  }

  suspend fun upsertRoomPresence(
    room: VoiceRoom,
    profile: UserProfile,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val presenceRef = db.collection("rooms").document(room.id).collection("presence").document(uid)
    val safeName = profile.displayName.trim().take(40).ifBlank { "Swar User" }
    val safeAvatar = profile.avatarUrl.take(600)
    val safeClub = profile.clubTag.take(24)
    try {
      val existing = presenceRef.get().await()
      if (existing.exists()) {
        presenceRef.update(
          mapOf(
            "displayName" to safeName,
            "avatarUrl" to safeAvatar,
            "clubTag" to safeClub,
            "lastSeenAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        presenceRef.set(
          mapOf(
            "userId" to uid,
            "roomId" to room.id,
            "roomOwnerId" to room.ownerId,
            "isRoomPublic" to room.isPublic,
            "displayName" to safeName,
            "avatarUrl" to safeAvatar,
            "clubTag" to safeClub,
            "joinedAt" to FieldValue.serverTimestamp(),
            "lastSeenAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, presenceRef.path)
      throw e
    }
  }

  suspend fun touchRoomPresenceHeartbeat(
    roomId: String,
    profile: UserProfile,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val presenceRef = db.collection("rooms").document(roomId).collection("presence").document(uid)
    try {
      presenceRef.update(
        mapOf(
          "displayName" to profile.displayName.trim().take(40).ifBlank { "Swar User" },
          "avatarUrl" to profile.avatarUrl.take(600),
          "clubTag" to profile.clubTag.take(24),
          "lastSeenAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      val room = getRoom(roomId)
      if (room != null) {
        upsertRoomPresence(room, profile).getOrThrow()
      } else {
        throw e
      }
    }
  }

  suspend fun touchSeatHeartbeat(roomId: String, seatIndex: Int): Result<Unit> = runCatching {
    requireUserId()
    val seatRef = db.collection("rooms").document(roomId).collection("seats").document("seat_$seatIndex")
    seatRef.update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
  }

  suspend fun removeRoomPresence(
    roomId: String,
    targetUid: String? = null,
  ): Result<Unit> = runCatching {
    val uid = targetUid?.takeIf { it.isNotBlank() } ?: requireUserId()
    val presenceRef = db.collection("rooms").document(roomId).collection("presence").document(uid)
    try {
      presenceRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, presenceRef.path)
      throw e
    }
  }

  // --- 1-on-1 Direct Messaging ---

  fun observeConversations(): Flow<List<Conversation>> = flow {
    val uid = requireUserId()
    val query = db.collection("conversations").whereArrayContains("participantUids", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(Conversation::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "conversations", uid); throw error }
    )
  }

  fun observeDirectMessages(conversationId: String): Flow<List<DirectMessage>> = flow {
    val uid = requireUserId()
    val query = db.collection("conversations").document(conversationId)
      .collection("messages")
      .whereArrayContains("participantUids", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(DirectMessage::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          handleFlowError(error, OperationType.LIST, "conversations/$conversationId/messages", uid)
          throw error
        }
    )
  }

  suspend fun startOrGetConversation(
    currentUser: UserProfile,
    otherUid: String,
    otherName: String,
    otherAvatarUrl: String,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val sortedUids = listOf(uid, otherUid).sorted()
    val convoId = "${sortedUids[0]}_${sortedUids[1]}"
    val docRef = db.collection("conversations").document(convoId)
    val existing = docRef.get().await()
    if (!existing.exists()) {
      val payload = mapOf(
        "participantUids" to sortedUids,
        "participantNames" to mapOf(
          uid to currentUser.displayName.take(40).ifBlank { "Me" },
          otherUid to otherName.take(40).ifBlank { "Friend" },
        ),
        "participantAvatars" to mapOf(
          uid to currentUser.avatarUrl.take(600),
          otherUid to otherAvatarUrl.take(600),
        ),
        "lastMessage" to "नई बातचीत शुरू हुई",
        "lastSenderUid" to uid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      try {
        docRef.set(payload).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, docRef.path)
        throw e
      }
    }
    convoId
  }

  suspend fun sendDirectMessage(
    conversationId: String,
    participantUids: List<String>,
    senderName: String,
    text: String,
    mediaUrl: String = "",
    mediaType: String = "text",
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanMediaUrl = mediaUrl.trim().take(800)
    val safeMediaType = if (mediaType == "image" && cleanMediaUrl.isNotBlank()) "image" else "text"
    val cleanText = text.trim().take(1000).ifBlank {
      if (safeMediaType == "image") "📷 फोटो / DP भेजा" else ""
    }
    require(cleanText.isNotEmpty()) { "Message cannot be empty" }
    val msgId = "dm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val convoRef = db.collection("conversations").document(conversationId)
    val msgRef = convoRef.collection("messages").document(msgId)

    val batch = db.batch()
    batch.set(
      msgRef,
      mapOf(
        "conversationId" to conversationId,
        "participantUids" to participantUids,
        "senderUid" to uid,
        "senderName" to senderName.take(40).ifBlank { "User" },
        "text" to cleanText,
        "mediaUrl" to cleanMediaUrl,
        "mediaType" to safeMediaType,
        "createdAt" to FieldValue.serverTimestamp(),
      ),
    )
    batch.update(
      convoRef,
      mapOf(
        "lastMessage" to cleanText.take(500),
        "lastSenderUid" to uid,
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    )
    try {
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, msgRef.path)
      throw e
    }
  }

  // --- Community Video & Image Moments (Media stored in Supabase Storage) ---

  fun observeMoments(): Flow<List<MomentPost>> = flow {
    val uid = requireUserId()
    val query = db.collection("moments").whereEqualTo("isPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(MomentPost::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "moments", uid); throw error }
    )
  }

  suspend fun createMomentPost(
    author: UserProfile,
    caption: String,
    mediaUrl: String,
    mediaType: String,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val momentId = "mom_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = db.collection("moments").document(momentId)
    val payload = mapOf(
      "authorUid" to uid,
      "authorName" to author.displayName.take(40).ifBlank { "Creator" },
      "authorAvatarUrl" to author.avatarUrl.take(600),
      "caption" to caption.trim().take(300),
      "mediaUrl" to mediaUrl.take(800),
      "mediaType" to if (mediaType == "video") "video" else "image",
      "isPublic" to true,
      "likesCount" to 0L,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
      momentId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun likeMoment(momentId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("moments").document(momentId)
    try {
      docRef.update(
        mapOf(
          "likesCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun deleteMoment(momentId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("moments").document(momentId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  // --- Admin-Managed Emoji & Gift Catalogs + Global Gift Events ---

  fun observeEmojiCatalog(): Flow<List<EmojiCatalogItem>> = flow {
    val uid = requireUserId()
    val query = db.collection("emoji_catalog").whereEqualTo("isActive", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(EmojiCatalogItem::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "emoji_catalog", uid); throw error }
    )
  }

  suspend fun addEmojiToCatalog(
    label: String,
    category: String,
    symbol: String,
    imageUrl: String,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanLabel = label.trim().take(30).ifBlank { "कस्टम इमोजी" }
    val cleanSymbol = symbol.trim().take(16)
    val cleanImage = imageUrl.trim().take(800)
    require(cleanSymbol.isNotEmpty() || cleanImage.isNotEmpty()) {
      "इमोजी चिह्न या इमेज में से कम से कम एक आवश्यक है।"
    }
    val emojiId = "emo_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = db.collection("emoji_catalog").document(emojiId)
    val payload = mapOf(
      "createdByUid" to uid,
      "label" to cleanLabel,
      "category" to category.trim().take(24).ifBlank { "ट्रेंडिंग" },
      "symbol" to cleanSymbol,
      "imageUrl" to cleanImage,
      "isActive" to true,
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
      emojiId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun updateEmojiInCatalog(
    emojiId: String,
    label: String,
    category: String,
    symbol: String,
    imageUrl: String,
  ): Result<Unit> = runCatching {
    requireUserId()
    val cleanLabel = label.trim().take(30).ifBlank { "कस्टम इमोजी" }
    val cleanSymbol = symbol.trim().take(16)
    val cleanImage = imageUrl.trim().take(800)
    require(cleanSymbol.isNotEmpty() || cleanImage.isNotEmpty()) {
      "इमोजी चिह्न या इमेज में से कम से कम एक आवश्यक है।"
    }
    val docRef = db.collection("emoji_catalog").document(emojiId)
    val updates = mapOf(
      "label" to cleanLabel,
      "category" to category.trim().take(24).ifBlank { "ट्रेंडिंग" },
      "symbol" to cleanSymbol,
      "imageUrl" to cleanImage,
      "isActive" to true,
    )
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun deleteEmojiFromCatalog(emojiId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("emoji_catalog").document(emojiId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  fun observeGiftCatalog(): Flow<List<GiftCatalogItem>> = flow {
    val uid = requireUserId()
    val query = db.collection("gift_catalog").whereEqualTo("isActive", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(GiftCatalogItem::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "gift_catalog", uid); throw error }
    )
  }

  suspend fun addGiftToCatalog(
    name: String,
    category: String,
    emoji: String,
    thumbnailUrl: String,
    mediaUrl: String,
    mediaType: String,
    coinCost: Long,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val giftId = "gift_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = db.collection("gift_catalog").document(giftId)
    val safeMediaType = if (mediaType in listOf("emoji", "image", "video")) mediaType else "emoji"
    val safeCost = coinCost.coerceIn(1L, 99_999_999L)
    val payload = mapOf(
      "createdByUid" to uid,
      "name" to name.trim().take(40).ifBlank { "स्पेशल गिफ्ट" },
      "category" to category.trim().take(24).ifBlank { "हॉट" },
      "emoji" to emoji.trim().take(16).ifBlank { "🎁" },
      "thumbnailUrl" to thumbnailUrl.trim().take(800),
      "mediaUrl" to mediaUrl.trim().take(800),
      "mediaType" to safeMediaType,
      "coinCost" to safeCost,
      "isActive" to true,
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
      giftId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun updateGiftInCatalog(
    giftId: String,
    name: String,
    category: String,
    emoji: String,
    thumbnailUrl: String,
    mediaUrl: String,
    mediaType: String,
    coinCost: Long,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("gift_catalog").document(giftId)
    val safeMediaType = if (mediaType in listOf("emoji", "image", "video")) mediaType else "emoji"
    val safeCost = coinCost.coerceIn(1L, 99_999_999L)
    val updates = mapOf(
      "name" to name.trim().take(40).ifBlank { "स्पेशल गिफ्ट" },
      "category" to category.trim().take(24).ifBlank { "हॉट" },
      "emoji" to emoji.trim().take(16).ifBlank { "🎁" },
      "thumbnailUrl" to thumbnailUrl.trim().take(800),
      "mediaUrl" to mediaUrl.trim().take(800),
      "mediaType" to safeMediaType,
      "coinCost" to safeCost,
      "isActive" to true,
    )
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun deleteGiftFromCatalog(
    giftId: String,
    mediaUrls: List<String> = emptyList(),
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("gift_catalog").document(giftId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }

    // Real-time delete all public gift_events referencing this deleted giftId or mediaUrl
    val urlSet = mediaUrls.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    runCatching {
      val snapshot = db.collection("gift_events")
        .whereEqualTo("isPublic", true)
        .get()
        .await()
      val matchingRefs = snapshot.documents.filter { doc ->
        val evtGiftId = doc.getString("giftId").orEmpty()
        val evtMediaUrl = doc.getString("giftMediaUrl").orEmpty().trim()
        evtGiftId == giftId || (evtMediaUrl.isNotBlank() && evtMediaUrl in urlSet)
      }.map { it.reference }
      matchingRefs.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { batch.delete(it) }
        batch.commit().await()
      }
    }
  }

  fun observeGlobalGiftEvents(): Flow<List<GiftEvent>> = flow {
    val uid = requireUserId()
    val query = db.collection("gift_events").whereEqualTo("isPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          val fallbackNow = Timestamp.now()
          snapshot.toObjects(GiftEvent::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: fallbackNow }
            .take(80)
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "gift_events", uid); throw error }
    )
  }

  fun observeRoomGiftEvents(roomId: String): Flow<RoomGiftEventsSnapshot> = flow {
    val uid = requireUserId()
    val query = db.collection("gift_events")
      .whereEqualTo("roomId", roomId)
      .whereEqualTo("isPublic", true)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          val fallbackNow = Timestamp.now()
          val items = snapshot.toObjects(GiftEvent::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: fallbackNow }
            .take(100)
          RoomGiftEventsSnapshot(
            events = items,
            isFromCache = snapshot.metadata.isFromCache,
          )
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "gift_events", uid); throw error }
    )
  }

  fun observeReceivedGiftsForUser(targetUid: String): Flow<List<GiftEvent>> = flow {
    val uid = requireUserId()
    val cleanTarget = targetUid.trim()
    if (cleanTarget.isBlank() || cleanTarget.equals("all", ignoreCase = true)) {
      emit(emptyList())
      return@flow
    }
    val query = db.collection("gift_events")
      .whereEqualTo("isPublic", true)
      .whereEqualTo("recipientUid", cleanTarget)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          val fallbackNow = Timestamp.now()
          SwarCatalogDefaults.filterReceivedGiftsForUser(
            targetUid = cleanTarget,
            events = snapshot.toObjects(GiftEvent::class.java, ServerTimestampBehavior.ESTIMATE),
          ).sortedByDescending { it.createdAt ?: fallbackNow }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "gift_events", uid); throw error }
    )
  }

  suspend fun fetchReceivedGiftsForUser(targetUid: String): List<GiftEvent> {
    if (auth.currentUser?.uid.isNullOrBlank()) return emptyList()
    val cleanTarget = targetUid.trim()
    if (cleanTarget.isBlank() || cleanTarget.equals("all", ignoreCase = true)) return emptyList()
    return try {
      val snap = db.collection("gift_events")
        .whereEqualTo("isPublic", true)
        .whereEqualTo("recipientUid", cleanTarget)
        .get()
        .await()
      val fallbackNow = Timestamp.now()
      SwarCatalogDefaults.filterReceivedGiftsForUser(
        targetUid = cleanTarget,
        events = snap.toObjects(GiftEvent::class.java, ServerTimestampBehavior.ESTIMATE),
      ).sortedByDescending { it.createdAt ?: fallbackNow }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, "gift_events")
      emptyList()
    }
  }

  suspend fun sendGiftTransaction(
    room: VoiceRoom,
    sender: UserProfile,
    recipientUid: String,
    recipientName: String,
    gift: GiftCatalogItem,
    quantity: Int,
    nowMs: Long = System.currentTimeMillis(),
  ): Result<GiftEvent> = runCatching {
    val uid = requireUserId()
    val safeQty = quantity.coerceIn(1, 99)
    val totalCost = (gift.coinCost * safeQty).coerceIn(0L, 99_999_999L)
    val userRef = db.collection("users").document(uid)
    val rocketRef = db.collection("room_rockets").document(room.id)
    val eventId = "evt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val eventRef = db.collection("gift_events").document(eventId)
    val msgId = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val msgRef = db.collection("rooms").document(room.id).collection("messages").document(msgId)
    val launchId = "rkt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val launchRef = db.collection("rocket_launches").document(launchId)

    val safeGiftName = gift.name.take(40).ifBlank { "गिफ्ट" }
    val safeGiftEmoji = gift.emoji.take(16).ifBlank { "🎁" }
    val safeRecipientName = recipientName.trim().take(40).ifBlank { "सभी सदस्य" }
    val safeSenderName = sender.displayName.trim().take(40).ifBlank { "User" }
    val safeMediaUrl = gift.mediaUrl.ifBlank { gift.thumbnailUrl }.take(800)
    val safeMediaType = when {
      gift.mediaType == "video" && safeMediaUrl.isNotBlank() -> "video"
      gift.mediaType == "image" && safeMediaUrl.isNotBlank() -> "image"
      else -> "emoji"
    }

    val eventPayload = mapOf(
      "roomId" to room.id,
      "roomTitle" to room.title.take(60).ifBlank { "लाइव रूम" },
      "senderUid" to uid,
      "senderName" to safeSenderName,
      "senderAvatarUrl" to sender.avatarUrl.take(600),
      "recipientUid" to recipientUid.take(128),
      "recipientName" to safeRecipientName,
      "giftId" to gift.id.take(128).ifBlank { "builtin_gift" },
      "giftName" to safeGiftName,
      "giftEmoji" to safeGiftEmoji,
      "giftMediaUrl" to safeMediaUrl,
      "giftMediaType" to safeMediaType,
      "coinCost" to totalCost,
      "quantity" to safeQty.toLong(),
      "isPublic" to true,
      "createdAt" to FieldValue.serverTimestamp(),
    )

    val qtySuffix = if (safeQty > 1) " x$safeQty" else ""
    val msgPayload = mapOf(
      "roomId" to room.id,
      "roomOwnerId" to room.ownerId,
      "isRoomPublic" to room.isPublic,
      "senderUid" to uid,
      "senderName" to safeSenderName,
      "senderAvatarUrl" to sender.avatarUrl.take(600),
      "text" to "$safeRecipientName को $safeGiftEmoji $safeGiftName$qtySuffix भेजा!",
      "messageType" to "gift",
      "badgeTag" to "🎁 GIFT",
      "createdAt" to FieldValue.serverTimestamp(),
    )

    val cpPairRef = if (recipientUid.isNotBlank() && recipientUid != uid) {
      db.collection("cp_links").document(SwarUserIdentity.cpPairId(uid, recipientUid))
    } else {
      null
    }
    val distinctRecipientUid = recipientUid.trim()
      .takeIf { it.isNotBlank() && !it.equals("all", ignoreCase = true) && it != uid }
    val recipientRef = distinctRecipientUid?.let { db.collection("users").document(it) }
    val isLuckyCpGift = SwarCatalogDefaults.isCpLuckyGiftCategory(gift.category)

    var awardedDiamondsForEvent = 0L
    var systemCutForEvent = totalCost

    try {
      db.runTransaction { tx ->
        val userSnap = tx.get(userRef)
        val recipientSnap = recipientRef?.let { tx.get(it) }
        val cpSnap = cpPairRef?.let { tx.get(it) }
        val rocketSnap = tx.get(rocketRef)
        val hasAcceptedCpPair = cpPairRef != null &&
          cpSnap != null &&
          cpSnap.exists() &&
          cpSnap.getString("status") == "accepted"

        if (isLuckyCpGift && !hasAcceptedCpPair) {
          throw IllegalStateException(
            "यह लकी गिफ्ट केवल जुड़ी हुई CP जोड़ी एक-दूसरे को भेज सकती है! पहले प्रोफ़ाइल में CP जोड़ें और अपने CP पार्टनर को चुनें।"
          )
        }

        val currentCoins = (userSnap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val currentHp = (userSnap.getLong("hp") ?: 0L).coerceAtLeast(0L)
        if (currentCoins < totalCost) {
          throw IllegalStateException("कॉइंस कम हैं! इस गिफ्ट के लिए $totalCost कॉइंस चाहिए।")
        }

        val existingRocket = if (rocketSnap.exists()) {
          rocketSnap.toObject(RoomRocketState::class.java)
        } else {
          null
        }
        val currentCycleStartMs = SwarUserIdentity.currentRocketCycleStartMs(nowMs)
        val rocketCycleExpired = SwarUserIdentity.isRocketCycleExpired(existingRocket, nowMs)
        val activeRocketLevel = if (rocketCycleExpired) {
          1
        } else {
          (existingRocket?.rocketLevel ?: 1).coerceIn(1, 5)
        }
        val activeSpec = SwarUserIdentity.rocketTierSpec(activeRocketLevel)
        val prevRocketCoins = if (rocketCycleExpired) {
          0L
        } else {
          (existingRocket?.currentCoins ?: 0L).coerceAtLeast(0L)
        }
        val updatedContributors = if (rocketCycleExpired) {
          mutableMapOf()
        } else {
          (existingRocket?.contributors ?: emptyMap()).toMutableMap()
        }
        val updatedNames = if (rocketCycleExpired) {
          mutableMapOf()
        } else {
          (existingRocket?.contributorNames ?: emptyMap()).toMutableMap()
        }
        val updatedAvatars = if (rocketCycleExpired) {
          mutableMapOf()
        } else {
          (existingRocket?.contributorAvatars ?: emptyMap()).toMutableMap()
        }

        if (totalCost > 0L) {
          updatedContributors[uid] = (updatedContributors[uid] ?: 0L) + totalCost
          updatedNames[uid] = safeSenderName
          updatedAvatars[uid] = sender.avatarUrl.take(600)
          if (updatedContributors.size > 90) {
            val topKeep = updatedContributors.entries
              .sortedByDescending { it.value }
              .take(90)
              .map { it.key }
              .toSet()
            updatedContributors.keys.retainAll(topKeep)
            updatedNames.keys.retainAll(topKeep)
            updatedAvatars.keys.retainAll(topKeep)
          }
        }

        val nextRocketCoins = (prevRocketCoins + totalCost).coerceAtLeast(0L)
        val triggeredLaunch = totalCost > 0L && nextRocketCoins >= activeSpec.targetCoins

        val winners = if (triggeredLaunch) {
          SwarUserIdentity.computeRocketTop3Distribution(
            contributors = updatedContributors,
            names = updatedNames,
            avatars = updatedAvatars,
            rocketLevel = activeRocketLevel,
          )
        } else {
          emptyList()
        }
        val tierFrameUrl = if (triggeredLaunch && winners.isNotEmpty()) {
          val rocketTierCfgSnap = tx.get(
            db.collection("rocket_tier_configs").document(activeRocketLevel.toString())
          )
          rocketTierCfgSnap.getString("avatarFrameUrl")?.trim().orEmpty().take(800)
        } else {
          ""
        }
        val progression = SwarUserIdentity.computeGiftProgressionDelta(
          giftCategory = gift.category,
          totalCost = totalCost,
          hasAcceptedCpPair = hasAcceptedCpPair,
        )
        val senderWinnerShare = winners.firstOrNull { it.uid == uid }
        val finalUserCoins = (currentCoins - totalCost + (senderWinnerShare?.rewardCoins ?: 0L))
          .coerceIn(0L, 999_999_999_999L)
        val finalUserHp = (currentHp + progression.senderIdHpDelta + (senderWinnerShare?.rewardHp ?: 0L))
          .coerceIn(0L, 999_999_999_999L)

        val userUpdates = mutableMapOf<String, Any>(
          "coins" to finalUserCoins,
          "hp" to finalUserHp,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (triggeredLaunch && senderWinnerShare != null && tierFrameUrl.isNotBlank()) {
          val existingAwardedFrames = (userSnap.get("awardedRocketFrames") as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
              val key = k?.toString()
              val value = v?.toString()?.trim()
              if (!key.isNullOrBlank() && !value.isNullOrBlank()) key to value.take(800) else null
            }
            ?.toMap()
            ?.toMutableMap()
            ?: mutableMapOf()
          existingAwardedFrames[activeRocketLevel.toString()] = tierFrameUrl
          userUpdates["awardedRocketFrames"] = existingAwardedFrames
          userUpdates["equippedRocketFrameLevel"] = activeRocketLevel.toLong()
        }

        val diamondSplit = SwarUserIdentity.computeGiftDiamondSplit(
          totalCost = totalCost,
          hasDistinctRecipient = recipientRef != null && recipientSnap != null && recipientSnap.exists(),
        )
        awardedDiamondsForEvent = diamondSplit.recipientDiamonds
        systemCutForEvent = diamondSplit.systemCutCoins

        val eventPayloadWithSplit = eventPayload + mapOf(
          "diamondsAwarded" to diamondSplit.recipientDiamonds,
          "systemCutCoins" to diamondSplit.systemCutCoins,
        )

        tx.update(userRef, userUpdates)
        if (diamondSplit.recipientDiamonds > 0L &&
          recipientRef != null &&
          recipientSnap != null &&
          recipientSnap.exists()
        ) {
          val prevRecipientDiamonds = (recipientSnap.getLong("diamonds") ?: 0L).coerceAtLeast(0L)
          val nextRecipientDiamonds = (prevRecipientDiamonds + diamondSplit.recipientDiamonds)
            .coerceAtMost(999_999_999_999L)
          tx.update(
            recipientRef,
            mapOf(
              "diamonds" to nextRecipientDiamonds,
              "lastDiamondGiftEventId" to eventId,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        tx.set(eventRef, eventPayloadWithSplit)
        tx.set(msgRef, msgPayload)
        if (progression.cpXpDelta > 0L && hasAcceptedCpPair && cpPairRef != null && cpSnap != null) {
          val prevXp = cpSnap.getLong("cpXp") ?: 0L
          val prevGifts = cpSnap.getLong("totalGiftsCount") ?: 0L
          tx.update(
            cpPairRef,
            mapOf(
              "cpXp" to (prevXp + progression.cpXpDelta).coerceAtMost(999_999_999L),
              "totalGiftsCount" to (prevGifts + safeQty.toLong()).coerceAtMost(99_999_999L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }

        if (triggeredLaunch && winners.isNotEmpty()) {
          val nextLevel = SwarUserIdentity.nextRocketLevel(activeRocketLevel)
          val nextSpec = SwarUserIdentity.rocketTierSpec(nextLevel)
          val carryOverCoins = (nextRocketCoins - activeSpec.targetCoins)
            .coerceIn(0L, (nextSpec.targetCoins - 1L).coerceAtLeast(0L))
          val nextContributors = if (carryOverCoins > 0L) mapOf(uid to carryOverCoins) else emptyMap()
          val nextNames = if (carryOverCoins > 0L) mapOf(uid to safeSenderName) else emptyMap()
          val nextAvatars = if (carryOverCoins > 0L) mapOf(uid to sender.avatarUrl.take(600)) else emptyMap()

          val launchPayload = mapOf(
            "roomId" to room.id,
            "roomTitle" to room.title.take(60).ifBlank { "लाइव रूम" },
            "launcherUid" to uid,
            "rocketLevel" to activeRocketLevel.toLong(),
            "targetCoins" to activeSpec.targetCoins,
            "totalRewardCoins" to activeSpec.rewardCoins,
            "totalRewardHp" to activeSpec.rewardHp,
            "winnerUids" to winners.map { it.uid },
            "winnerNames" to winners.associate { it.uid to it.displayName.take(40) },
            "winnerAvatars" to winners.associate { it.uid to it.avatarUrl.take(600) },
            "winnerContributions" to winners.associate { it.uid to it.contributedCoins },
            "winnerRewardCoins" to winners.associate { it.uid to it.rewardCoins },
            "winnerRewardHp" to winners.associate { it.uid to it.rewardHp },
            "claimedUids" to if (senderWinnerShare != null) listOf(uid) else emptyList<String>(),
            "rewardFrameUrl" to tierFrameUrl,
            "createdAt" to FieldValue.serverTimestamp(),
          )
          tx.set(launchRef, launchPayload)

          val rocketNextFields = mapOf(
            "isRoomPublic" to room.isPublic,
            "rocketLevel" to nextLevel.toLong(),
            "currentCoins" to carryOverCoins,
            "targetCoins" to nextSpec.targetCoins,
            "contributors" to nextContributors,
            "contributorNames" to nextNames,
            "contributorAvatars" to nextAvatars,
            "lastLaunchId" to launchId,
            "cycleStartAtMs" to currentCycleStartMs,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          if (rocketSnap.exists()) {
            tx.update(rocketRef, rocketNextFields)
          } else {
            tx.set(
              rocketRef,
              rocketNextFields + mapOf(
                "roomId" to room.id,
                "roomOwnerId" to room.ownerId,
              ),
            )
          }
        } else if (totalCost > 0L) {
          val rocketProgressFields = mapOf(
            "isRoomPublic" to room.isPublic,
            "rocketLevel" to activeRocketLevel.toLong(),
            "currentCoins" to nextRocketCoins.coerceAtMost(999_999_999L),
            "targetCoins" to activeSpec.targetCoins,
            "contributors" to updatedContributors,
            "contributorNames" to updatedNames,
            "contributorAvatars" to updatedAvatars,
            "lastLaunchId" to (existingRocket?.lastLaunchId.orEmpty()),
            "cycleStartAtMs" to currentCycleStartMs,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          if (rocketSnap.exists()) {
            tx.update(rocketRef, rocketProgressFields)
          } else {
            tx.set(
              rocketRef,
              rocketProgressFields + mapOf(
                "roomId" to room.id,
                "roomOwnerId" to room.ownerId,
              ),
            )
          }
        }
      }.await()
      GiftEvent(
        id = eventId,
        roomId = room.id,
        roomTitle = room.title.take(60),
        senderUid = uid,
        senderName = safeSenderName,
        senderAvatarUrl = sender.avatarUrl,
        recipientUid = recipientUid,
        recipientName = safeRecipientName,
        giftId = gift.id.ifBlank { "builtin_gift" },
        giftName = safeGiftName,
        giftEmoji = safeGiftEmoji,
        giftMediaUrl = safeMediaUrl,
        giftMediaType = safeMediaType,
        coinCost = totalCost,
        quantity = safeQty.toLong(),
        diamondsAwarded = awardedDiamondsForEvent,
        systemCutCoins = systemCutForEvent,
        isPublic = true,
        createdAt = Timestamp.now(),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: IllegalStateException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, eventRef.path)
      throw e
    }
  }

  /**
   * Atomically converts the signed-in user's 💎 Diamonds into 🪙 Coins in the Store (1 💎 = 1 🪙).
   */
  suspend fun exchangeDiamondsToCoins(requestedDiamonds: Long): Result<DiamondExchangeResult> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    if (requestedDiamonds <= 0L) {
      throw IllegalStateException("बदलने के लिए कम से कम 1 💎 डायमंड दर्ज करें।")
    }
    try {
      db.runTransaction { tx ->
        val snap = tx.get(docRef)
        if (!snap.exists()) {
          throw IllegalStateException("प्रोफ़ाइल नहीं मिली।")
        }
        val currentDiamonds = (snap.getLong("diamonds") ?: 0L).coerceAtLeast(0L)
        val currentCoins = (snap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        if (currentDiamonds <= 0L) {
          throw IllegalStateException("आपके पास बदलने के लिए 💎 डायमंड उपलब्ध नहीं हैं।")
        }
        if (requestedDiamonds > currentDiamonds) {
          throw IllegalStateException(
            "पर्याप्त डायमंड नहीं हैं! उपलब्ध: ${SwarUserIdentity.formatIndianNumber(currentDiamonds)} 💎"
          )
        }
        val result = SwarUserIdentity.computeDiamondToCoinExchange(
          currentDiamonds = currentDiamonds,
          currentCoins = currentCoins,
          requestedDiamonds = requestedDiamonds,
        )
        if (result.exchangedDiamonds <= 0L) {
          throw IllegalStateException("बदलने के लिए मान्य डायमंड संख्या दर्ज करें।")
        }
        tx.update(
          docRef,
          mapOf(
            "diamonds" to result.remainingDiamonds,
            "coins" to result.nextCoins,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        result
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: IllegalStateException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun claimBonusCoins(amount: Long = 500L): Result<Long> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    val safeBonus = amount.coerceIn(1L, 50000L)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(docRef)
        val current = (snap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val next = (current + safeBonus).coerceAtMost(999_999_999_999L)
        tx.update(
          docRef,
          mapOf(
            "coins" to next,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        next
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun applyLuckyGameCoinDelta(delta: Long): Result<Long> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(docRef)
        val current = (snap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        if (delta == 0L) return@runTransaction current
        if (delta < 0L && current < -delta) {
          throw IllegalStateException("पर्याप्त कॉइन नहीं हैं।")
        }
        val next = (current + delta).coerceIn(0L, 999_999_999_999L)
        tx.update(
          docRef,
          mapOf(
            "coins" to next,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        next
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun rechargeWalletPack(pack: WalletRechargePack): Result<Long> = runCatching {
    val uid = requireUserId()
    val verifiedPack = WalletRechargeCatalog.findById(pack.id) ?: pack
    require(verifiedPack.coins in 1L..WalletRechargeCatalog.MAX_WALLET_COINS) {
      "अमान्य रिचार्ज पैक चयनित है।"
    }
    val docRef = db.collection("users").document(uid)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(docRef)
        val current = (snap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val next = WalletRechargeCatalog.nextCoinsBalance(current, verifiedPack)
        tx.update(
          docRef,
          mapOf(
            "coins" to next,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        next
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  // --- Admin-Managed Per-Level Configurations, Coin Rewards & Room Entry Video ---

  fun observeLevelConfigs(): Flow<Map<Int, LevelTierConfig>> = flow {
    val uid = requireUserId()
    val colRef = db.collection("level_configs")
    emitAll(
      colRef.snapshots()
        .map { snapshot ->
          snapshot.toObjects(LevelTierConfig::class.java, ServerTimestampBehavior.ESTIMATE)
            .associateBy { it.badgeLevel.toInt() }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "level_configs", uid); throw error }
    )
  }

  suspend fun upsertLevelConfig(
    badgeLevel: Int,
    entryVideoUrl: String,
    avatarFrameUrl: String,
    rewardCoins: Long,
    profileBadgeUrl: String,
    typingBannerUrl: String = "",
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(badgeLevel in VALID_TIER_LEVELS) { "अमान्य स्तर चयनित है।" }
    val docRef = db.collection("level_configs").document(badgeLevel.toString())
    val payload = mapOf(
      "badgeLevel" to badgeLevel.toLong(),
      "entryVideoUrl" to entryVideoUrl.trim().take(800),
      "avatarFrameUrl" to avatarFrameUrl.trim().take(800),
      "rewardCoins" to rewardCoins.coerceIn(0L, 999999L),
      "profileBadgeUrl" to profileBadgeUrl.trim().take(800),
      "typingBannerUrl" to typingBannerUrl.trim().take(800),
      "updatedByUid" to uid,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  // --- Admin-Managed 20-Level CP Cards (Frame, Entry Video, Typing Banner, Badge, Seat Heart Collision, Coins) ---

  fun observeCpLevelConfigs(): Flow<Map<Int, CpLevelTierConfig>> = flow {
    val uid = requireUserId()
    val colRef = db.collection("cp_level_configs")
    emitAll(
      colRef.snapshots()
        .map { snapshot ->
          snapshot.toObjects(CpLevelTierConfig::class.java, ServerTimestampBehavior.ESTIMATE)
            .associateBy { it.cpLevel.toInt() }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "cp_level_configs", uid); throw error }
    )
  }

  suspend fun upsertCpLevelConfig(
    cpLevel: Int,
    entryVideoUrl: String,
    avatarFrameUrl: String,
    typingBannerUrl: String,
    badgeUrl: String,
    seatCollisionUrl: String,
    collisionStyle: String,
    rewardCoins: Long,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(cpLevel in VALID_CP_TIER_LEVELS) { "अमान्य CP स्तर चयनित है (1-20)।" }
    val safeStyle = if (collisionStyle in VALID_COLLISION_STYLES) collisionStyle else "heart_clash"
    val docRef = db.collection("cp_level_configs").document(cpLevel.toString())
    val payload = mapOf(
      "cpLevel" to cpLevel.toLong(),
      "entryVideoUrl" to entryVideoUrl.trim().take(800),
      "avatarFrameUrl" to avatarFrameUrl.trim().take(800),
      "typingBannerUrl" to typingBannerUrl.trim().take(800),
      "badgeUrl" to badgeUrl.trim().take(800),
      "seatCollisionUrl" to seatCollisionUrl.trim().take(800),
      "collisionStyle" to safeStyle,
      "rewardCoins" to rewardCoins.coerceIn(0L, 999999L),
      "updatedByUid" to uid,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  // --- Admin-Managed SVIP 1..5 Frame & Badge ("ब्याज") Configs ---

  fun observeSvipConfigs(): Flow<Map<Int, SvipTierConfig>> = flow {
    val uid = requireUserId()
    val colRef = db.collection("svip_configs")
    emitAll(
      colRef.snapshots()
        .map { snapshot ->
          snapshot.toObjects(SvipTierConfig::class.java, ServerTimestampBehavior.ESTIMATE)
            .associateBy { it.svipLevel.toInt() }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "svip_configs", uid); throw error }
    )
  }

  suspend fun upsertSvipConfig(
    svipLevel: Int,
    avatarFrameUrl: String,
    badgeUrl: String,
    rewardCoins: Long = 0L,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(svipLevel in 1..SvipSystem.MAX_SVIP_LEVEL) { "अमान्य SVIP स्तर चयनित है (1-5)।" }
    val docRef = db.collection("svip_configs").document(svipLevel.toString())
    val payload = mapOf(
      "svipLevel" to svipLevel.toLong(),
      "avatarFrameUrl" to avatarFrameUrl.trim().take(800),
      "badgeUrl" to badgeUrl.trim().take(800),
      "rewardCoins" to rewardCoins.coerceIn(0L, 999_999_999L),
      "updatedByUid" to uid,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  suspend fun updateEquippedCpCosmetics(
    cpFrameLevel: Long,
    cpTypingLevel: Long,
    cpEntryVideoLevel: Long,
    cpCollisionLevel: Long,
    clearRocketFrame: Boolean = false,
    clearBaseFrame: Boolean = false,
    clearBaseTyping: Boolean = false,
    clearBaseEntry: Boolean = false,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    val updates = mutableMapOf<String, Any>(
      "equippedCpFrameLevel" to cpFrameLevel.coerceIn(-1L, 20L),
      "equippedCpTypingLevel" to cpTypingLevel.coerceIn(-1L, 20L),
      "equippedCpEntryVideoLevel" to cpEntryVideoLevel.coerceIn(-1L, 20L),
      "equippedCpCollisionLevel" to cpCollisionLevel.coerceIn(-1L, 20L),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (clearRocketFrame) {
      updates["equippedRocketFrameLevel"] = 0L
    }
    if (clearBaseFrame) {
      updates["equippedFrameLevel"] = 0L
    }
    if (clearBaseTyping) {
      updates["equippedTypingLevel"] = 0L
    }
    if (clearBaseEntry) {
      updates["equippedEntryVideoLevel"] = 0L
    }
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  fun observeClaimedLevelTiers(): Flow<Set<Int>> = flow {
    val uid = requireUserId()
    val query = db.collection("level_claims").whereEqualTo("userId", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(LevelRewardClaim::class.java, ServerTimestampBehavior.ESTIMATE)
            .map { it.badgeLevel.toInt() }
            .toSet()
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "level_claims", uid); throw error }
    )
  }

  suspend fun claimLevelRewardCoins(
    badgeLevel: Int,
    rewardCoins: Long,
  ): Result<Long> = runCatching {
    val uid = requireUserId()
    require(badgeLevel in VALID_TIER_LEVELS) { "अमान्य स्तर चयनित है।" }
    val safeReward = rewardCoins.coerceIn(0L, 999999L)
    if (safeReward <= 0L) return@runCatching 0L
    val claimId = "${uid}_$badgeLevel"
    val claimRef = db.collection("level_claims").document(claimId)
    val userRef = db.collection("users").document(uid)
    try {
      db.runTransaction { tx ->
        val claimSnap = tx.get(claimRef)
        if (claimSnap.exists()) {
          return@runTransaction 0L
        }
        val userSnap = tx.get(userRef)
        val currentCoins = (userSnap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val nextCoins = (currentCoins + safeReward).coerceAtMost(999_999_999_999L)
        tx.update(
          userRef,
          mapOf(
            "coins" to nextCoins,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        tx.set(
          claimRef,
          mapOf(
            "userId" to uid,
            "badgeLevel" to badgeLevel.toLong(),
            "coinsGranted" to safeReward,
            "claimedAt" to FieldValue.serverTimestamp(),
          ),
        )
        safeReward
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, claimRef.path)
      throw e
    }
  }

  suspend fun broadcastRoomEntryVideo(
    room: VoiceRoom,
    sender: UserProfile,
    badgeLevel: Int,
    entryVideoUrl: String,
    entryGiftId: String = "entry_lv_$badgeLevel",
    entryTitle: String = "LV.$badgeLevel रॉयल एंट्री",
  ): Result<GiftEvent> = runCatching {
    val uid = requireUserId()
    val cleanUrl = entryVideoUrl.trim().take(800)
    require(cleanUrl.isNotBlank()) { "एंट्री वीडियो लिंक खाली है।" }
    val eventId = "ent_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val eventRef = db.collection("gift_events").document(eventId)
    val safeName = sender.displayName.trim().take(40).ifBlank { "Member" }
    val giftId = entryGiftId.trim().take(128).ifBlank { "entry_lv_$badgeLevel" }
    val giftName = entryTitle.trim().take(40).ifBlank { "LV.$badgeLevel रॉयल एंट्री" }
    val payload = mapOf(
      "roomId" to room.id,
      "roomTitle" to room.title.take(60).ifBlank { "लाइव रूम" },
      "senderUid" to uid,
      "senderName" to safeName,
      "senderAvatarUrl" to sender.avatarUrl.take(600),
      "recipientUid" to uid.take(128),
      "recipientName" to safeName,
      "giftId" to giftId,
      "giftName" to giftName,
      "giftEmoji" to "👑",
      "giftMediaUrl" to cleanUrl,
      "giftMediaType" to "video",
      "coinCost" to 0L,
      "quantity" to 1L,
      "isPublic" to true,
      "createdAt" to FieldValue.serverTimestamp(),
    )
    try {
      eventRef.set(payload).await()
      GiftEvent(
        id = eventId,
        roomId = room.id,
        roomTitle = room.title.take(60),
        senderUid = uid,
        senderName = safeName,
        senderAvatarUrl = sender.avatarUrl,
        recipientUid = uid,
        recipientName = safeName,
        giftId = giftId,
        giftName = giftName,
        giftEmoji = "👑",
        giftMediaUrl = cleanUrl,
        giftMediaType = "video",
        coinCost = 0L,
        quantity = 1L,
        isPublic = true,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, eventRef.path)
      throw e
    }
  }

  // --- Global GitHub Release App Update Configuration ---

  fun observeAppUpdateConfig(): Flow<com.example.data.model.AppUpdateConfig?> = flow {
    val uid = requireUserId()
    val docRef = db.collection("app_config").document("update")
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(com.example.data.model.AppUpdateConfig::class.java, ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error -> handleFlowError(error, OperationType.GET, docRef.path, uid); throw error }
    )
  }

  suspend fun saveAppUpdateConfig(githubRepoUrl: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("app_config").document("update")
    val payload = mapOf(
      "githubRepoUrl" to githubRepoUrl.trim().take(400),
      "updatedByUid" to uid,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  // --- First-Time Onboarding, Audit Profiles & 7-Month Activity Logs ---

  fun observeOwnAuditProfile(uid: String): Flow<UserAuditProfile?> = flow {
    val docRef = db.collection("user_audit_profiles").document(uid)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(UserAuditProfile::class.java, ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error -> handleFlowError(error, OperationType.GET, docRef.path, uid); throw error }
    )
  }

  suspend fun saveOnboardingAuditProfile(
    userEmail: String,
    displayName: String,
    avatarUrl: String,
    dobIso: String,
    locationLabel: String,
    locationLat: Double,
    locationLng: Double,
    locationStatus: String,
    termsAccepted: Boolean,
    onboardingCompleted: Boolean,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("user_audit_profiles").document(uid)
    val safeName = displayName.trim().take(40).ifBlank { "Swar User" }
    val safeEmail = currentCanonicalEmail(userEmail).ifBlank { userEmail.trim().take(120) }.take(120)
    val numericId = canonicalNumericIdForCurrent(uid, safeEmail).take(20)
    val safeAvatar = avatarUrl.trim().take(600)
    val cleanDob = dobIso.trim().take(20)
    val computedAge = AuditDateLocationHelper.calculateAgeYears(cleanDob).toLong().coerceIn(0L, 130L)
    val safeLocationStatus = if (locationStatus in listOf("pending", "captured", "denied", "unavailable")) {
      locationStatus
    } else {
      "unavailable"
    }
    val safeLat = locationLat.coerceIn(-90.0, 90.0)
    val safeLng = locationLng.coerceIn(-180.0, 180.0)
    val safeLabel = locationLabel.trim().take(240)

    try {
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(
          mapOf(
            "numericId" to numericId,
            "userEmail" to safeEmail,
            "displayName" to safeName,
            "avatarUrl" to safeAvatar,
            "dobIso" to cleanDob,
            "ageYears" to computedAge,
            "locationLabel" to safeLabel,
            "locationLat" to safeLat,
            "locationLng" to safeLng,
            "locationStatus" to safeLocationStatus,
            "termsAccepted" to termsAccepted,
            "onboardingCompleted" to onboardingCompleted,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        ).await()
      } else {
        docRef.set(
          mapOf(
            "userId" to uid,
            "numericId" to numericId,
            "userEmail" to safeEmail,
            "displayName" to safeName,
            "avatarUrl" to safeAvatar,
            "dobIso" to cleanDob,
            "ageYears" to computedAge,
            "locationLabel" to safeLabel,
            "locationLat" to safeLat,
            "locationLng" to safeLng,
            "locationStatus" to safeLocationStatus,
            "termsAccepted" to termsAccepted,
            "onboardingCompleted" to onboardingCompleted,
            "isBlockedByAdmin" to false,
            "firstLoginAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        ).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  suspend fun syncAuditProfileIdentity(
    userEmail: String,
    displayName: String,
    avatarUrl: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("user_audit_profiles").document(uid)
    val snap = docRef.get().await()
    if (!snap.exists()) return@runCatching
    val canonicalEmail = currentCanonicalEmail(userEmail).ifBlank { userEmail.trim().take(120) }.take(120)
    docRef.update(
      mapOf(
        "numericId" to canonicalNumericIdForCurrent(uid, canonicalEmail).take(20),
        "userEmail" to canonicalEmail,
        "displayName" to displayName.trim().take(40).ifBlank { "Swar User" },
        "avatarUrl" to avatarUrl.trim().take(600),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
  }

  suspend fun setUserBlockedByAdmin(
    targetUid: String,
    blocked: Boolean,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("user_audit_profiles").document(targetUid)
    try {
      docRef.update(
        mapOf(
          "isBlockedByAdmin" to blocked,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  private suspend fun resolveUserForAdminCoinAction(cleanId: String): NumericIdLookup {
    val lookupRef = db.collection("numeric_id_lookup").document(cleanId)
    val lookupSnap = try {
      lookupRef.get().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, lookupRef.path)
      null
    }
    val fromLookup = lookupSnap?.takeIf { it.exists() }
      ?.toObject(NumericIdLookup::class.java, ServerTimestampBehavior.ESTIMATE)
    if (fromLookup != null && fromLookup.userId.isNotBlank()) {
      return fromLookup
    }

    val auditQuery = db.collection("user_audit_profiles")
      .whereEqualTo("numericId", cleanId)
      .limit(1)
    val auditSnap = try {
      auditQuery.get().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, "user_audit_profiles")
      null
    }
    val auditDoc = auditSnap?.documents?.firstOrNull()
    val auditProfile = auditDoc?.toObject(UserAuditProfile::class.java, ServerTimestampBehavior.ESTIMATE)
    if (auditProfile != null && auditProfile.userId.isNotBlank()) {
      return NumericIdLookup(
        userId = auditProfile.userId,
        numericId = cleanId,
        displayName = auditProfile.displayName,
        avatarUrl = auditProfile.avatarUrl,
      )
    }

    throw IllegalStateException("10 अंकों की ID $cleanId वाला कोई सक्रिय यूज़र नहीं मिला।")
  }

  suspend fun fetchUserWalletPreviewByNumericId(numericId: String): Result<AdminCoinGrantSummary> = runCatching {
    requireUserId()
    val cleanId = numericId.filter { it.isDigit() }
    require(cleanId.length == 10) { "कृपया सही 10 अंकों की ID दर्ज करें।" }
    val target = resolveUserForAdminCoinAction(cleanId)
    val userRef = db.collection("users").document(target.userId)
    val snap = try {
      userRef.get().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, userRef.path)
      throw e
    }
    if (!snap.exists()) {
      throw IllegalStateException("इस यूज़र की वॉलेट प्रोफ़ाइल अभी सक्रिय नहीं है।")
    }
    val currentCoins = snap.getLong("coins") ?: 0L
    val currentHp = (snap.getLong("hp") ?: 0L).coerceAtLeast(0L)
    val currentLevel = SwarUserIdentity.levelForCoins(currentHp).level
    val settledSvip = SvipSystem.settleExpiredCycles(
      currentLevel = snap.getLong("svipLevel") ?: 0L,
      cycleRechargeInr = snap.getLong("svipCycleRechargeInr") ?: 0L,
      cycleStartMs = snap.getLong("svipCycleStartMs") ?: 0L,
      cycleEndMs = snap.getLong("svipCycleEndMs") ?: 0L,
      totalRechargeInr = snap.getLong("svipTotalRechargeInr") ?: 0L,
    )
    AdminCoinGrantSummary(
      targetUid = target.userId,
      numericId = cleanId,
      displayName = snap.getString("displayName")?.ifBlank { target.displayName } ?: target.displayName.ifBlank { "Swar User" },
      avatarUrl = snap.getString("avatarUrl")?.ifBlank { target.avatarUrl } ?: target.avatarUrl,
      previousCoins = currentCoins,
      addedCoins = 0L,
      newBalance = currentCoins,
      currentHp = currentHp,
      currentLevel = currentLevel,
      svipLevel = settledSvip.svipLevel.toInt(),
      svipCycleRechargeInr = settledSvip.cycleRechargeInr,
      addedInr = 0L,
    )
  }

  suspend fun addCoinsByNumericId(
    numericId: String,
    amountToAdd: Long,
  ): Result<AdminCoinGrantSummary> = runCatching {
    requireUserId()
    val cleanId = numericId.filter { it.isDigit() }
    require(cleanId.length == 10) { "कृपया सही 10 अंकों की ID दर्ज करें।" }
    require(amountToAdd in 1L..999_999_999_999L) { "कृपया 1 से अधिक सही कोइंस संख्या दर्ज करें।" }

    val target = resolveUserForAdminCoinAction(cleanId)
    val userRef = db.collection("users").document(target.userId)

    try {
      db.runTransaction { tx ->
        val userSnap = tx.get(userRef)
        if (!userSnap.exists()) {
          throw IllegalStateException("इस यूज़र की वॉलेट प्रोफ़ाइल अभी सक्रिय नहीं है।")
        }
        val prevCoins = (userSnap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val currentHp = (userSnap.getLong("hp") ?: 0L).coerceAtLeast(0L)
        val currentLevel = SwarUserIdentity.levelForCoins(currentHp).level
        val settledSvip = SvipSystem.settleExpiredCycles(
          currentLevel = userSnap.getLong("svipLevel") ?: 0L,
          cycleRechargeInr = userSnap.getLong("svipCycleRechargeInr") ?: 0L,
          cycleStartMs = userSnap.getLong("svipCycleStartMs") ?: 0L,
          cycleEndMs = userSnap.getLong("svipCycleEndMs") ?: 0L,
          totalRechargeInr = userSnap.getLong("svipTotalRechargeInr") ?: 0L,
        )
        val nextCoins = (prevCoins + amountToAdd).coerceIn(prevCoins, 999_999_999_999L)
        val actualAdded = (nextCoins - prevCoins).coerceAtLeast(0L)
        if (actualAdded <= 0L) {
          throw IllegalStateException("यह खाता अधिकतम कोइंस सीमा पर पहुँच चुका है।")
        }
        tx.update(
          userRef,
          mapOf(
            "coins" to nextCoins,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        AdminCoinGrantSummary(
          targetUid = target.userId,
          numericId = cleanId,
          displayName = userSnap.getString("displayName")?.ifBlank { target.displayName } ?: target.displayName.ifBlank { "Swar User" },
          avatarUrl = userSnap.getString("avatarUrl")?.ifBlank { target.avatarUrl } ?: target.avatarUrl,
          previousCoins = prevCoins,
          addedCoins = actualAdded,
          newBalance = nextCoins,
          currentHp = currentHp,
          currentLevel = currentLevel,
          svipLevel = settledSvip.svipLevel.toInt(),
          svipCycleRechargeInr = settledSvip.cycleRechargeInr,
          addedInr = 0L,
        )
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      throw e
    }
  }

  // --- SVIP Real-Money (₹) Recharge, 30-Day Cycle Settlement & Gold Coin Reward ---

  fun observeMySvipRecharges(): Flow<List<SvipRechargeRecord>> = flow {
    val uid = requireUserId()
    val query = db.collection("svip_recharges").whereEqualTo("userId", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(SvipRechargeRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "svip_recharges", uid); throw error }
    )
  }

  suspend fun recordInrRechargeByNumericId(
    numericId: String,
    amountInr: Long,
    bonusCoins: Long = 0L,
    note: String = "",
  ): Result<AdminCoinGrantSummary> = runCatching {
    val actorUid = requireUserId()
    val cleanId = numericId.filter { it.isDigit() }
    require(cleanId.length == 10) { "कृपया सही 10 अंकों की ID दर्ज करें।" }
    require(amountInr in 1L..99_999_999L) { "कृपया ₹1 से ₹9,99,99,999 के बीच सही रीचार्ज राशि दर्ज करें।" }
    val safeBonusCoins = bonusCoins.coerceIn(0L, 999_999_999_999L)
    val safeNote = note.trim().take(160)

    val target = resolveUserForAdminCoinAction(cleanId)
    val userRef = db.collection("users").document(target.userId)
    val rechargeId = "svip_${UUID.randomUUID().toString().replace("-", "").take(18)}"
    val rechargeRef = db.collection("svip_recharges").document(rechargeId)

    try {
      db.runTransaction { tx ->
        val userSnap = tx.get(userRef)
        if (!userSnap.exists()) {
          throw IllegalStateException("इस यूज़र की वॉलेट प्रोफ़ाइल अभी सक्रिय नहीं है।")
        }
        val prevLevel = (userSnap.getLong("svipLevel") ?: 0L).coerceIn(0L, SvipSystem.MAX_SVIP_LEVEL.toLong())
        val prevCycleInr = (userSnap.getLong("svipCycleRechargeInr") ?: 0L).coerceAtLeast(0L)
        val prevStartMs = (userSnap.getLong("svipCycleStartMs") ?: 0L).coerceAtLeast(0L)
        val prevEndMs = (userSnap.getLong("svipCycleEndMs") ?: 0L).coerceAtLeast(0L)
        val prevTotalInr = (userSnap.getLong("svipTotalRechargeInr") ?: 0L).coerceAtLeast(0L)
        val nowMs = System.currentTimeMillis()

        val transition = SvipSystem.applyInrRecharge(
          currentLevel = prevLevel,
          cycleRechargeInr = prevCycleInr,
          cycleStartMs = prevStartMs,
          cycleEndMs = prevEndMs,
          totalRechargeInr = prevTotalInr,
          addedInr = amountInr,
          nowMs = nowMs,
        )

        val safeCycleInr = transition.cycleRechargeInr.coerceIn(0L, 99_999_999L)
        val safeTotalInr = transition.totalRechargeInr.coerceIn(prevTotalInr, 999_999_999L)
        val prevCoins = (userSnap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val nextCoins = if (safeBonusCoins > 0L) {
          (prevCoins + safeBonusCoins).coerceIn(prevCoins, 999_999_999_999L)
        } else {
          prevCoins
        }
        val actualBonusAdded = (nextCoins - prevCoins).coerceAtLeast(0L)
        val currentHp = (userSnap.getLong("hp") ?: 0L).coerceAtLeast(0L)
        val currentUserLevel = SwarUserIdentity.levelForCoins(currentHp).level
        val displayName = (userSnap.getString("displayName")?.ifBlank { target.displayName } ?: target.displayName)
          .ifBlank { "Swar User" }
          .take(40)
        val avatarUrl = userSnap.getString("avatarUrl")?.ifBlank { target.avatarUrl } ?: target.avatarUrl

        val userUpdate = mutableMapOf<String, Any>(
          "svipLevel" to transition.svipLevel,
          "svipCycleRechargeInr" to safeCycleInr,
          "svipCycleStartMs" to transition.cycleStartMs,
          "svipCycleEndMs" to transition.cycleEndMs,
          "svipTotalRechargeInr" to safeTotalInr,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (actualBonusAdded > 0L) {
          userUpdate["coins"] = nextCoins
        }
        tx.update(userRef, userUpdate)

        val recordPayload = mapOf(
          "userId" to target.userId,
          "numericId" to cleanId.take(20),
          "displayName" to displayName,
          "amountInr" to amountInr,
          "bonusCoinsGranted" to actualBonusAdded,
          "previousSvipLevel" to prevLevel,
          "newSvipLevel" to transition.svipLevel,
          "cycleStartMs" to transition.cycleStartMs,
          "cycleEndMs" to transition.cycleEndMs,
          "actorUid" to actorUid,
          "note" to safeNote,
          "createdAt" to FieldValue.serverTimestamp(),
        )
        tx.set(rechargeRef, recordPayload)

        AdminCoinGrantSummary(
          targetUid = target.userId,
          numericId = cleanId,
          displayName = displayName,
          avatarUrl = avatarUrl,
          previousCoins = prevCoins,
          addedCoins = actualBonusAdded,
          newBalance = nextCoins,
          currentHp = currentHp,
          currentLevel = currentUserLevel,
          svipLevel = transition.svipLevel.toInt(),
          svipCycleRechargeInr = safeCycleInr,
          addedInr = amountInr,
        )
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      throw e
    }
  }

  suspend fun settleSvipCycleIfNeeded(
    uid: String,
    nowMs: Long = System.currentTimeMillis(),
  ): Result<Boolean> = runCatching {
    val activeUid = requireUserId()
    val targetUid = uid.trim().ifBlank { activeUid }
    require(targetUid == activeUid) { "केवल अपने खाते का SVIP चक्र अपडेट कर सकते हैं।" }
    val userRef = db.collection("users").document(targetUid)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(userRef)
        if (!snap.exists()) return@runTransaction false
        val transition = SvipSystem.settleExpiredCycles(
          currentLevel = snap.getLong("svipLevel") ?: 0L,
          cycleRechargeInr = snap.getLong("svipCycleRechargeInr") ?: 0L,
          cycleStartMs = snap.getLong("svipCycleStartMs") ?: 0L,
          cycleEndMs = snap.getLong("svipCycleEndMs") ?: 0L,
          totalRechargeInr = snap.getLong("svipTotalRechargeInr") ?: 0L,
          nowMs = nowMs,
        )
        if (!transition.wasChanged) return@runTransaction false
        tx.update(
          userRef,
          mapOf(
            "svipLevel" to transition.svipLevel,
            "svipCycleRechargeInr" to transition.cycleRechargeInr,
            "svipCycleStartMs" to transition.cycleStartMs,
            "svipCycleEndMs" to transition.cycleEndMs,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        true
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      throw e
    }
  }

  suspend fun claimSvipGoldReward(): Result<Long> = runCatching {
    val uid = requireUserId()
    // Ensure any expired 30-day cycle is settled first before evaluating active SVIP claim
    settleSvipCycleIfNeeded(uid).getOrThrow()

    val userRef = db.collection("users").document(uid)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(userRef)
        if (!snap.exists()) {
          throw IllegalStateException("प्रोफ़ाइल सक्रिय नहीं है।")
        }
        val activeLevel = (snap.getLong("svipLevel") ?: 0L).toInt()
        require(activeLevel in 1..SvipSystem.MAX_SVIP_LEVEL) {
          "कॉइन इनाम पाने के लिए कम से कम SVIP 1 अनलॉक होना ज़रूरी है।"
        }
        val configSnap = tx.get(db.collection("svip_configs").document(activeLevel.toString()))
        val configuredCoins = if (configSnap.exists()) {
          (configSnap.getLong("rewardCoins") ?: 0L).coerceIn(0L, 999_999_999L)
        } else {
          0L
        }
        val cycleStartMs = (snap.getLong("svipCycleStartMs") ?: 0L).coerceAtLeast(0L)
        val claimedLevel = (snap.getLong("svipClaimedRewardLevel") ?: 0L).toInt()
        val claimedCycleMs = (snap.getLong("svipClaimedRewardCycleMs") ?: 0L).coerceAtLeast(0L)
        require(claimedLevel != activeLevel || claimedCycleMs != cycleStartMs) {
          "इस सक्रिय SVIP $activeLevel चक्र का कॉइन इनाम पहले ही क्लेम किया जा चुका है।"
        }
        val rewardCoins = if (configuredCoins > 0L) configuredCoins else SvipSystem.rewardCoinsForLevel(activeLevel)
        require(rewardCoins > 0L) { "इस SVIP स्तर पर कोई कॉइन इनाम सेट नहीं है।" }
        val prevCoins = (snap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val nextCoins = (prevCoins + rewardCoins).coerceIn(prevCoins, 999_999_999_999L)
        tx.update(
          userRef,
          mapOf(
            "coins" to nextCoins,
            "svipClaimedRewardLevel" to activeLevel.toLong(),
            "svipClaimedRewardCycleMs" to cycleStartMs,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        rewardCoins
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      throw e
    }
  }

  suspend fun setUserLevelByNumericId(
    numericId: String,
    targetLevel: Int,
  ): Result<AdminLevelUpdateSummary> = runCatching {
    requireUserId()
    val cleanId = numericId.filter { it.isDigit() }
    require(cleanId.length == 10) { "कृपया सही 10 अंकों की ID दर्ज करें।" }
    val clampedLevel = targetLevel.coerceIn(1, 120)
    val targetHp = SwarUserIdentity.requiredHpForLevel(clampedLevel)

    val target = resolveUserForAdminCoinAction(cleanId)
    val userRef = db.collection("users").document(target.userId)

    try {
      db.runTransaction { tx ->
        val userSnap = tx.get(userRef)
        if (!userSnap.exists()) {
          throw IllegalStateException("इस यूज़र की प्रोफ़ाइल अभी सक्रिय नहीं है।")
        }
        val prevHp = (userSnap.getLong("hp") ?: 0L).coerceAtLeast(0L)
        val prevLevel = SwarUserIdentity.levelForCoins(prevHp).level
        tx.update(
          userRef,
          mapOf(
            "hp" to targetHp,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        AdminLevelUpdateSummary(
          targetUid = target.userId,
          numericId = cleanId,
          displayName = userSnap.getString("displayName")?.ifBlank { target.displayName } ?: target.displayName.ifBlank { "Swar User" },
          avatarUrl = userSnap.getString("avatarUrl")?.ifBlank { target.avatarUrl } ?: target.avatarUrl,
          previousHp = prevHp,
          previousLevel = prevLevel,
          newHp = targetHp,
          newLevel = clampedLevel,
        )
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      throw e
    }
  }

  suspend fun createActivityLog(
    userEmail: String,
    userName: String,
    userAvatarUrl: String,
    activityType: String,
    roomId: String = "",
    roomTitle: String = "",
    roomCode: String = "",
    conversationId: String = "",
    targetUid: String = "",
    targetNumericId: String = "",
    targetName: String = "",
    textContent: String = "",
    mediaUrl: String = "",
    enteredAtMs: Long = System.currentTimeMillis(),
    exitedAtMs: Long = 0L,
    durationSeconds: Long = 0L,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val safeType = if (activityType in listOf("room_visit", "room_chat", "inbox_chat", "inbox_media")) {
      activityType
    } else {
      "room_visit"
    }
    val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = db.collection("user_activity_logs").document(logId)
    val nowMs = System.currentTimeMillis()
    val safeEmail = currentCanonicalEmail(userEmail).ifBlank { userEmail.trim().take(120) }.take(120)
    val payload = mapOf(
      "userId" to uid,
      "numericId" to canonicalNumericIdForCurrent(uid, safeEmail).take(20),
      "userEmail" to safeEmail,
      "userName" to userName.trim().take(40).ifBlank { "Swar User" },
      "userAvatarUrl" to userAvatarUrl.trim().take(600),
      "activityType" to safeType,
      "roomId" to roomId.take(128),
      "roomTitle" to roomTitle.trim().take(60),
      "roomCode" to roomCode.trim().take(16),
      "conversationId" to conversationId.take(260),
      "targetUid" to targetUid.take(128),
      "targetNumericId" to targetNumericId.take(20),
      "targetName" to targetName.trim().take(40),
      "textContent" to textContent.trim().take(1000),
      "mediaUrl" to mediaUrl.trim().take(800),
      "dateKey" to AuditDateLocationHelper.dateKeyFromMillis(enteredAtMs.takeIf { it > 0L } ?: nowMs),
      "enteredAtMs" to enteredAtMs.coerceAtLeast(0L),
      "exitedAtMs" to exitedAtMs.coerceAtLeast(0L),
      "durationSeconds" to durationSeconds.coerceIn(0L, 8640000L),
      "createdAt" to FieldValue.serverTimestamp(),
      "expiresAt" to AuditDateLocationHelper.sevenMonthsExpiryTimestamp(nowMs),
    )
    try {
      docRef.set(payload).await()
      logId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun updateRoomVisitDuration(
    logId: String,
    exitedAtMs: Long,
    durationSeconds: Long,
  ): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("user_activity_logs").document(logId)
    try {
      docRef.update(
        mapOf(
          "exitedAtMs" to exitedAtMs.coerceAtLeast(0L),
          "durationSeconds" to durationSeconds.coerceIn(0L, 8640000L),
        ),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  fun observeAllAuditProfilesAsAdmin(): Flow<List<UserAuditProfile>> = flow {
    val uid = requireUserId()
    val colRef = db.collection("user_audit_profiles")
    emitAll(
      colRef.snapshots()
        .map { snapshot ->
          snapshot.toObjects(UserAuditProfile::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.firstLoginAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "user_audit_profiles", uid); throw error }
    )
  }

  fun observeAllActivityLogsAsAdmin(): Flow<List<UserActivityLog>> = flow {
    val uid = requireUserId()
    val colRef = db.collection("user_activity_logs")
    emitAll(
      colRef.snapshots()
        .map { snapshot ->
          val nowMs = System.currentTimeMillis()
          snapshot.toObjects(UserActivityLog::class.java, ServerTimestampBehavior.ESTIMATE)
            .filter { AuditDateLocationHelper.isWithinSevenMonths(it.expiresAt, it.createdAt, nowMs) }
            .sortedByDescending {
              maxOf(it.enteredAtMs, it.createdAt?.toDate()?.time ?: 0L)
            }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "user_activity_logs", uid); throw error }
    )
  }

  suspend fun purgeExpiredActivityLogs(): Result<Int> = runCatching {
    requireUserId()
    val now = Timestamp.now()
    val expiredSnapshot = db.collection("user_activity_logs")
      .whereLessThanOrEqualTo("expiresAt", now)
      .get()
      .await()
    if (expiredSnapshot.isEmpty) return@runCatching 0
    val refs = expiredSnapshot.documents.map { it.reference }
    refs.chunked(400).forEach { chunk ->
      val batch = db.batch()
      chunk.forEach { batch.delete(it) }
      batch.commit().await()
    }
    refs.size
  }

  // --- CP / Best-Friend Partner Linking & Progression ---

  fun observeMyCpLinks(): Flow<List<CpRelationship>> = flow {
    val uid = requireUserId()
    val query = db.collection("cp_links").whereArrayContains("memberUids", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(CpRelationship::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "cp_links", uid); throw error }
    )
  }

  fun observeAcceptedCpLinks(): Flow<List<CpRelationship>> = flow {
    val uid = requireUserId()
    val query = db.collection("cp_links").whereEqualTo("status", "accepted")
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(CpRelationship::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.cpXp }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "cp_links", uid); throw error }
    )
  }

  suspend fun sendCpRequest(
    senderProfile: UserProfile,
    recipientNumericId: String,
    bondTitle: String = "दोस्त",
  ): Result<CpRelationship> = runCatching {
    val uid = requireUserId()
    val cleanId = recipientNumericId.filter { it.isDigit() }
    require(cleanId.length == 10) { "कृपया सही 10-अंकों का ID नंबर दर्ज करें।" }
    val ownNumericId = canonicalNumericIdForCurrent(uid)
    require(cleanId != ownNumericId) { "आप अपनी खुद की ID पर CP अनुरोध नहीं भेज सकते।" }

    val target = findUserByNumericId(cleanId)
      ?: throw IllegalStateException("यह ID नंबर ($cleanId) अभी रजिस्टर नहीं मिला। सामने वाले से ऐप खोलकर अपनी ID सिंक करने को कहें।")
    val targetUid = target.userId.trim()
    require(targetUid.isNotBlank() && targetUid != uid) { "अमान्य यूज़र ID मिली।" }

    val acceptedSnap = db.collection("cp_links")
      .whereEqualTo("status", "accepted")
      .get()
      .await()
    val alreadyPaired = acceptedSnap.documents.any { doc ->
      val members = (doc.get("memberUids") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
      uid in members || targetUid in members
    }
    require(!alreadyPaired) { "आप या सामने वाला यूज़र पहले से किसी CP पार्टनर से जुड़े हुए हैं।" }

    val pairId = SwarUserIdentity.cpPairId(uid, targetUid)
    val docRef = db.collection("cp_links").document(pairId)
    val existing = docRef.get().await()
    if (existing.exists()) {
      val status = existing.getString("status").orEmpty()
      if (status == "accepted") {
        throw IllegalStateException("आप दोनों पहले से CP पार्टनर के रूप में जुड़े हैं!")
      }
      if (status == "pending") {
        val reqUid = existing.getString("requesterUid").orEmpty()
        if (reqUid == targetUid) {
          throw IllegalStateException("${target.displayName.ifBlank { "इस यूज़र" }} ने आपको पहले ही CP अनुरोध भेजा है — कृपया स्वीकार करें!")
        } else {
          throw IllegalStateException("CP अनुरोध पहले से भेजा जा चुका है। सामने वाले की स्वीकृति की प्रतीक्षा करें।")
        }
      }
    }

    val sortedUids = listOf(uid, targetUid).sorted()
    val senderName = senderProfile.displayName.trim().take(40).ifBlank { "Swar User" }
    val targetName = target.displayName.trim().take(40).ifBlank { "Swar Partner" }
    val cleanTitle = bondTitle.trim().take(40).ifBlank { "दोस्त" }

    val memberNumericIds = mapOf(
      sortedUids[0] to if (sortedUids[0] == uid) ownNumericId else cleanId,
      sortedUids[1] to if (sortedUids[1] == uid) ownNumericId else cleanId,
    )
    val memberNames = mapOf(
      sortedUids[0] to if (sortedUids[0] == uid) senderName else targetName,
      sortedUids[1] to if (sortedUids[1] == uid) senderName else targetName,
    )
    val memberAvatars = mapOf(
      sortedUids[0] to if (sortedUids[0] == uid) senderProfile.avatarUrl.take(600) else target.avatarUrl.take(600),
      sortedUids[1] to if (sortedUids[1] == uid) senderProfile.avatarUrl.take(600) else target.avatarUrl.take(600),
    )

    val payload = mapOf(
      "memberUids" to sortedUids,
      "memberNumericIds" to memberNumericIds,
      "memberNames" to memberNames,
      "memberAvatars" to memberAvatars,
      "requesterUid" to uid,
      "recipientUid" to targetUid,
      "status" to "pending",
      "cpXp" to 0L,
      "totalGiftsCount" to 0L,
      "bondTitle" to cleanTitle,
      "acceptedAtMs" to 0L,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

    try {
      docRef.set(payload).await()
      CpRelationship(
        id = pairId,
        memberUids = sortedUids,
        memberNumericIds = memberNumericIds,
        memberNames = memberNames,
        memberAvatars = memberAvatars,
        requesterUid = uid,
        recipientUid = targetUid,
        status = "pending",
        cpXp = 0L,
        totalGiftsCount = 0L,
        bondTitle = cleanTitle,
        acceptedAtMs = 0L,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun acceptCpRequest(
    pairId: String,
    accepterProfile: UserProfile,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("cp_links").document(pairId)
    val snap = docRef.get().await()
    require(snap.exists()) { "यह CP अनुरोध अब उपलब्ध नहीं है।" }
    val rel = snap.toObject(CpRelationship::class.java, ServerTimestampBehavior.ESTIMATE)
      ?: throw IllegalStateException("अनुरोध डेटा पढ़ा नहीं जा सका।")
    require(rel.status == "pending") { "यह अनुरोध पहले ही प्रोसेस हो चुका है।" }
    require(rel.recipientUid == uid) { "केवल प्राप्तकर्ता ही इस अनुरोध को स्वीकार कर सकता है।" }

    val otherUid = rel.partnerUidFor(uid)
    val acceptedSnap = db.collection("cp_links")
      .whereEqualTo("status", "accepted")
      .get()
      .await()
    val conflict = acceptedSnap.documents.any { doc ->
      doc.id != pairId && (doc.get("memberUids") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty().let { members ->
        uid in members || otherUid in members
      }
    }
    require(!conflict) { "आप या पार्टनर पहले से किसी अन्य CP जोड़ी में जुड़े हुए हैं।" }

    val updatedNames = rel.memberNames.toMutableMap().apply {
      put(uid, accepterProfile.displayName.trim().take(40).ifBlank { this[uid].orEmpty().ifBlank { "Partner" } })
    }
    val updatedAvatars = rel.memberAvatars.toMutableMap().apply {
      put(uid, accepterProfile.avatarUrl.take(600))
    }

    try {
      docRef.update(
        mapOf(
          "status" to "accepted",
          "acceptedAtMs" to System.currentTimeMillis().coerceAtLeast(1L),
          "memberNames" to updatedNames,
          "memberAvatars" to updatedAvatars,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun declineOrBreakCp(pairId: String): Result<Unit> = runCatching {
    requireUserId()
    val docRef = db.collection("cp_links").document(pairId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  // --- 5-Tier Room Rocket Observers & Top-3 Launch Reward Claim ---

  fun observeRoomRocket(roomId: String): Flow<RoomRocketState?> = flow {
    val uid = requireUserId()
    val docRef = db.collection("room_rockets").document(roomId)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(RoomRocketState::class.java, ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error -> handleFlowError(error, OperationType.GET, docRef.path, uid); throw error }
    )
  }

  /**
   * Resets an existing room rocket document back to LV.1 (0 coins, 0 contributors) if its
   * recorded 24-hour cycle ended at 06:00 AM IST before [nowMs].
   */
  suspend fun resetRoomRocketIfExpired(
    room: VoiceRoom,
    nowMs: Long = System.currentTimeMillis(),
  ): Result<Boolean> = runCatching {
    requireUserId()
    val rocketRef = db.collection("room_rockets").document(room.id)
    val currentCycleStartMs = SwarUserIdentity.currentRocketCycleStartMs(nowMs)
    val lv1Spec = SwarUserIdentity.rocketTierSpec(1)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(rocketRef)
        if (!snap.exists()) return@runTransaction false
        val existing = snap.toObject(RoomRocketState::class.java) ?: return@runTransaction false
        if (!SwarUserIdentity.isRocketCycleExpired(existing, nowMs)) return@runTransaction false
        tx.update(
          rocketRef,
          mapOf(
            "isRoomPublic" to room.isPublic,
            "rocketLevel" to 1L,
            "currentCoins" to 0L,
            "targetCoins" to lv1Spec.targetCoins,
            "contributors" to emptyMap<String, Long>(),
            "contributorNames" to emptyMap<String, String>(),
            "contributorAvatars" to emptyMap<String, String>(),
            "lastLaunchId" to existing.lastLaunchId,
            "cycleStartAtMs" to currentCycleStartMs,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        true
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, rocketRef.path)
      throw e
    }
  }

  fun observeRoomRocketLaunches(roomId: String): Flow<List<RocketLaunchEvent>> = flow {
    val uid = requireUserId()
    val query = db.collection("rocket_launches").whereEqualTo("roomId", roomId)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(RocketLaunchEvent::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rocket_launches", uid); throw error }
    )
  }

  fun observeMyWinningRocketLaunches(): Flow<List<RocketLaunchEvent>> = flow {
    val uid = requireUserId()
    val query = db.collection("rocket_launches").whereArrayContains("winnerUids", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(RocketLaunchEvent::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rocket_launches", uid); throw error }
    )
  }

  suspend fun claimRocketLaunchReward(launchId: String): Result<Pair<Long, Long>> = runCatching {
    val uid = requireUserId()
    val launchRef = db.collection("rocket_launches").document(launchId)
    val userRef = db.collection("users").document(uid)
    try {
      db.runTransaction { tx ->
        val launchSnap = tx.get(launchRef)
        val userSnap = tx.get(userRef)
        val launch = launchSnap.toObject(RocketLaunchEvent::class.java)
          ?: return@runTransaction (0L to 0L)
        if (uid !in launch.winnerUids || uid in launch.claimedUids) {
          return@runTransaction (0L to 0L)
        }
        val rewardCoins = (launch.winnerRewardCoins[uid] ?: 0L).coerceAtLeast(0L)
        val rewardHp = (launch.winnerRewardHp[uid] ?: 0L).coerceAtLeast(0L)
        val rewardFrameUrl = launch.rewardFrameUrl.trim().take(800)
        val currentCoins = (userSnap.getLong("coins") ?: 0L).coerceAtLeast(0L)
        val currentHp = (userSnap.getLong("hp") ?: 0L).coerceAtLeast(0L)
        val nextCoins = (currentCoins + rewardCoins).coerceIn(0L, 999_999_999_999L)
        val nextHp = (currentHp + rewardHp).coerceIn(0L, 999_999_999_999L)
        tx.update(
          launchRef,
          mapOf("claimedUids" to (launch.claimedUids + uid)),
        )
        val userUpdates = mutableMapOf<String, Any>(
          "coins" to nextCoins,
          "hp" to nextHp,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (rewardFrameUrl.isNotBlank()) {
          val existingAwardedFrames = (userSnap.get("awardedRocketFrames") as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
              val key = k?.toString()
              val value = v?.toString()?.trim()
              if (!key.isNullOrBlank() && !value.isNullOrBlank()) key to value.take(800) else null
            }
            ?.toMap()
            ?.toMutableMap()
            ?: mutableMapOf()
          val tierKey = launch.rocketLevel.coerceIn(1, 5).toString()
          existingAwardedFrames[tierKey] = rewardFrameUrl
          userUpdates["awardedRocketFrames"] = existingAwardedFrames
          userUpdates["equippedRocketFrameLevel"] = launch.rocketLevel.coerceIn(1, 5).toLong()
        }
        tx.update(userRef, userUpdates)
        rewardCoins to rewardHp
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, launchRef.path)
      throw e
    }
  }

  // --- Admin-Managed 5-Tier Rocket Reward Frames ---

  fun observeRocketTierConfigs(): Flow<Map<Int, RocketTierConfig>> = flow {
    val uid = requireUserId()
    val colRef = db.collection("rocket_tier_configs")
    emitAll(
      colRef.snapshots()
        .map { snapshot ->
          snapshot.toObjects(RocketTierConfig::class.java, ServerTimestampBehavior.ESTIMATE)
            .associateBy { it.rocketLevel.toInt() }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "rocket_tier_configs", uid); throw error }
    )
  }

  suspend fun upsertRocketTierConfig(
    rocketLevel: Int,
    avatarFrameUrl: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(rocketLevel in 1..5) { "अमान्य रॉकेट स्तर चयनित है (1-5)।" }
    val docRef = db.collection("rocket_tier_configs").document(rocketLevel.toString())
    val payload = mapOf(
      "rocketLevel" to rocketLevel.toLong(),
      "avatarFrameUrl" to avatarFrameUrl.trim().take(800),
      "updatedByUid" to uid,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  suspend fun updateEquippedRocketFrame(rocketLevel: Long): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    val safeLevel = rocketLevel.coerceIn(0L, 5L)
    try {
      docRef.update(
        mapOf(
          "equippedRocketFrameLevel" to safeLevel,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  // --- Shared Recharge Payment Screenshot Receipts ---

  fun observeRechargeReceiptsAsAdmin(): Flow<List<RechargeScreenshotReceipt>> = flow {
    val uid = requireUserId()
    val query = db.collection("recharge_receipts")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(120)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(RechargeScreenshotReceipt::class.java, ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "recharge_receipts", uid); throw error }
    )
  }

  fun observeMyRechargeReceipts(targetUid: String): Flow<List<RechargeScreenshotReceipt>> = flow {
    val uid = requireUserId()
    val cleanUid = targetUid.ifBlank { uid }
    val query = db.collection("recharge_receipts")
      .whereEqualTo("userId", cleanUid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(RechargeScreenshotReceipt::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
        .catch { error -> handleFlowError(error, OperationType.LIST, "recharge_receipts", uid); throw error }
    )
  }

  suspend fun submitRechargeReceipt(
    profile: UserProfile,
    userEmail: String,
    screenshotUrl: String,
    pack: WalletRechargePack? = null,
    note: String = "",
  ): Result<RechargeScreenshotReceipt> = runCatching {
    val uid = requireUserId()
    val cleanUrl = screenshotUrl.trim().take(800)
    require(cleanUrl.length >= 8) { "स्क्रीनशॉट अपलोड लिंक मान्य नहीं है।" }
    val numericId = SwarUserIdentity.numericIdForAccount(uid, userEmail)
    val safeName = profile.displayName.trim().take(40).ifBlank { "Swar User" }
    val safeEmail = userEmail.trim().take(120)
    val safeAvatar = profile.avatarUrl.trim().take(600)
    val safePackId = pack?.id?.trim()?.take(40).orEmpty()
    val safePackLabel = pack?.let { "${it.priceLabel} (${it.displayCoins} कॉइंस)" }?.take(80).orEmpty()
    val safeNote = note.trim().take(200)
    val docRef = db.collection("recharge_receipts").document()
    val payload = mapOf(
      "userId" to uid,
      "numericId" to numericId,
      "displayName" to safeName,
      "userEmail" to safeEmail,
      "avatarUrl" to safeAvatar,
      "screenshotUrl" to cleanUrl,
      "packId" to safePackId,
      "packLabel" to safePackLabel,
      "note" to safeNote,
      "status" to "pending",
      "creditedByUid" to "",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
    RechargeScreenshotReceipt(
      id = docRef.id,
      userId = uid,
      numericId = numericId,
      displayName = safeName,
      userEmail = safeEmail,
      avatarUrl = safeAvatar,
      screenshotUrl = cleanUrl,
      packId = safePackId,
      packLabel = safePackLabel,
      note = safeNote,
      status = "pending",
      creditedByUid = "",
      createdAt = Timestamp.now(),
      updatedAt = Timestamp.now(),
    )
  }

  suspend fun updateRechargeReceiptStatusAsAdmin(
    receiptId: String,
    status: String,
    note: String? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanId = receiptId.trim()
    require(cleanId.isNotBlank()) { "अमान्य स्क्रीनशॉट ID है।" }
    require(status in setOf("pending", "credited", "rejected")) { "अमान्य स्टेटस चयनित है।" }
    val docRef = db.collection("recharge_receipts").document(cleanId)
    val updates = mutableMapOf<String, Any>(
      "status" to status,
      "creditedByUid" to uid,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (note != null) {
      updates["note"] = note.trim().take(200)
    }
    try {
      docRef.update(updates).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun deleteRechargeReceiptAsAdmin(receiptId: String): Result<Unit> = runCatching {
    requireUserId()
    val cleanId = receiptId.trim()
    require(cleanId.isNotBlank()) { "अमान्य स्क्रीनशॉट ID है।" }
    val docRef = db.collection("recharge_receipts").document(cleanId)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  // --- Admin Fresh-Start Reset (Wipes Test Accounts, Biodata & Rooms; NEVER touches Uploaded Frames/Gifts/Emojis/Videos) ---

  suspend fun resetAllTestUsersAndRoomsAsAdmin(): Result<AdminTestResetSummary> = runCatching {
    requireUserId()
    var deletedRooms = 0
    var deletedAuditProfiles = 0
    var deletedUsers = 0
    var deletedOtherDocs = 0

    // 1. Delete all rooms and their subcollections (seats, messages, presence, kick_logs) FIRST
    while (true) {
      val roomBatchSnap = try {
        db.collection("rooms").limit(100).get().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "rooms")
        throw e
      }
      if (roomBatchSnap.isEmpty) break

      for (roomDoc in roomBatchSnap.documents) {
        for (subName in RESETTABLE_ROOM_SUBCOLLECTIONS) {
          deletedOtherDocs += deleteCollectionInBatches(roomDoc.reference.collection(subName))
        }
      }
      deletedRooms += deleteRefsInBatches(roomBatchSnap.documents.map { it.reference }, "rooms")
    }

    // 2. Delete all conversations and their direct messages
    while (true) {
      val convoBatchSnap = try {
        db.collection("conversations").limit(100).get().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "conversations")
        throw e
      }
      if (convoBatchSnap.isEmpty) break

      for (convoDoc in convoBatchSnap.documents) {
        for (subName in RESETTABLE_CONVERSATION_SUBCOLLECTIONS) {
          deletedOtherDocs += deleteCollectionInBatches(convoDoc.reference.collection(subName))
        }
      }
      deletedOtherDocs += deleteRefsInBatches(convoBatchSnap.documents.map { it.reference }, "conversations")
    }

    // 3. Delete remaining user-activity & room-auxiliary collections (preserving ALL catalog/config/admin collections)
    val auxCollections = listOf(
      "room_rockets",
      "rocket_launches",
      "cp_links",
      "moments",
      "gift_events",
      "level_claims",
      "user_activity_logs",
      "user_blocks",
      "svip_recharges",
      "recharge_receipts",
      "numeric_id_lookup",
      "email_accounts",
    )
    for (colName in auxCollections) {
      deletedOtherDocs += deleteCollectionInBatches(db.collection(colName))
    }

    // 4. Delete all user onboarding/biodata profiles & user account documents
    deletedAuditProfiles = deleteCollectionInBatches(db.collection("user_audit_profiles"))
    deletedUsers = deleteCollectionInBatches(db.collection("users"))

    AdminTestResetSummary(
      deletedUsersCount = deletedUsers,
      deletedAuditProfilesCount = deletedAuditProfiles,
      deletedRoomsCount = deletedRooms,
      deletedSubDocsAndChatsCount = deletedOtherDocs,
      preservedCatalogsIntact = true,
    )
  }

  suspend fun deleteSingleTestUserAsAdmin(targetUid: String): Result<Unit> = runCatching {
    requireUserId()
    val cleanUid = targetUid.trim()
    require(cleanUid.isNotBlank()) { "अमान्य यूज़र ID है।" }

    // Gather all sibling UIDs sharing the same verified Gmail (if any) + email_accounts lock
    val targetAuditSnap = runCatching { db.collection("user_audit_profiles").document(cleanUid).get().await() }.getOrNull()
    val rawEmail = targetAuditSnap?.getString("userEmail").orEmpty()
    val cleanEmail = SwarUserIdentity.normalizeEmail(rawEmail)
    val allTargetUids = linkedSetOf(cleanUid)

    if (SwarUserIdentity.isValidNormalizedEmail(cleanEmail)) {
      val lockRef = db.collection("email_accounts").document(cleanEmail)
      val lockSnap = runCatching { lockRef.get().await() }.getOrNull()
      if (lockSnap != null && lockSnap.exists()) {
        val lock = lockSnap.toObject(EmailAccountLock::class.java, ServerTimestampBehavior.ESTIMATE)
        if (lock != null) {
          lock.primaryUid.trim().takeIf { it.isNotBlank() }?.let { allTargetUids.add(it) }
          lock.activeUid.trim().takeIf { it.isNotBlank() }?.let { allTargetUids.add(it) }
          lock.knownUids.map { it.trim() }.filter { it.isNotBlank() }.forEach { allTargetUids.add(it) }
        }
        deleteSingleDocIfPresent(lockRef)
      }
      val sameEmailAuditSnap = runCatching {
        db.collection("user_audit_profiles").whereEqualTo("userEmail", rawEmail).get().await()
      }.getOrNull()
      sameEmailAuditSnap?.documents?.forEach { doc ->
        doc.id.trim().takeIf { it.isNotBlank() }?.let { allTargetUids.add(it) }
      }
      if (cleanEmail != rawEmail) {
        val normEmailAuditSnap = runCatching {
          db.collection("user_audit_profiles").whereEqualTo("userEmail", cleanEmail).get().await()
        }.getOrNull()
        normEmailAuditSnap?.documents?.forEach { doc ->
          doc.id.trim().takeIf { it.isNotBlank() }?.let { allTargetUids.add(it) }
        }
      }
      val emailNumericId = SwarUserIdentity.numericIdForAccount(cleanUid, cleanEmail)
      deleteSingleDocIfPresent(db.collection("numeric_id_lookup").document(emailNumericId))
    }

    for (uidToDelete in allTargetUids) {
      // 1. Delete rooms owned by this user + subcollections + room_rockets
      val ownedRoomsSnap = try {
        db.collection("rooms").whereEqualTo("ownerId", uidToDelete).get().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "rooms")
        throw e
      }
      for (roomDoc in ownedRoomsSnap.documents) {
        for (subName in RESETTABLE_ROOM_SUBCOLLECTIONS) {
          deleteCollectionInBatches(roomDoc.reference.collection(subName))
        }
        deleteSingleDocIfPresent(db.collection("room_rockets").document(roomDoc.id))
      }
      deleteRefsInBatches(ownedRoomsSnap.documents.map { it.reference }, "rooms")

      // 2. Delete user's CP links, moments, level claims, activity logs, and numeric lookup entries
      deleteQueryInBatches(db.collection("cp_links").whereArrayContains("memberUids", uidToDelete), "cp_links")
      deleteQueryInBatches(db.collection("moments").whereEqualTo("authorUid", uidToDelete), "moments")
      deleteQueryInBatches(db.collection("level_claims").whereEqualTo("userId", uidToDelete), "level_claims")
      deleteQueryInBatches(db.collection("svip_recharges").whereEqualTo("userId", uidToDelete), "svip_recharges")
      deleteQueryInBatches(db.collection("recharge_receipts").whereEqualTo("userId", uidToDelete), "recharge_receipts")
      deleteQueryInBatches(db.collection("user_activity_logs").whereEqualTo("userId", uidToDelete), "user_activity_logs")

      val derivedNumericId = SwarUserIdentity.numericIdForUid(uidToDelete)
      deleteSingleDocIfPresent(db.collection("numeric_id_lookup").document(derivedNumericId))
      deleteQueryInBatches(db.collection("numeric_id_lookup").whereEqualTo("userId", uidToDelete), "numeric_id_lookup")

      // 3. Delete user's audit biodata profile and public user profile
      deleteSingleDocIfPresent(db.collection("user_audit_profiles").document(uidToDelete))
      deleteSingleDocIfPresent(db.collection("users").document(uidToDelete))
    }
  }

  private suspend fun deleteSingleDocIfPresent(docRef: DocumentReference) {
    try {
      val snap = docRef.get().await()
      if (snap.exists()) {
        docRef.delete().await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  private suspend fun deleteCollectionInBatches(colRef: CollectionReference): Int {
    return deleteQueryInBatches(colRef, colRef.path)
  }

  private suspend fun deleteQueryInBatches(query: Query, pathLabel: String): Int {
    var deletedTotal = 0
    while (true) {
      val snap = try {
        query.limit(400).get().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, pathLabel)
        throw e
      }
      if (snap.isEmpty) break
      val refs = snap.documents.map { it.reference }
      deletedTotal += deleteRefsInBatches(refs, pathLabel)
      if (snap.size() < 400) break
    }
    return deletedTotal
  }

  private suspend fun deleteRefsInBatches(refs: List<DocumentReference>, pathLabel: String): Int {
    if (refs.isEmpty()) return 0
    var count = 0
    for (chunk in refs.chunked(400)) {
      try {
        val batch = db.batch()
        chunk.forEach { batch.delete(it) }
        batch.commit().await()
        count += chunk.size
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, pathLabel)
        throw e
      }
    }
    return count
  }

  companion object {
    private val VALID_TIER_LEVELS = setOf(1, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120)
    private val VALID_CP_TIER_LEVELS = (1..20).toSet()
    private val VALID_COLLISION_STYLES = setOf("heart_clash", "royal_hearts", "flame_hearts", "starlight_hearts")

    val RESETTABLE_ROOM_SUBCOLLECTIONS = listOf("seats", "messages", "presence", "kick_logs")
    val RESETTABLE_CONVERSATION_SUBCOLLECTIONS = listOf("messages")
    val RESETTABLE_TOP_LEVEL_COLLECTIONS = listOf(
      "rooms",
      "conversations",
      "room_rockets",
      "rocket_launches",
      "cp_links",
      "moments",
      "gift_events",
      "level_claims",
      "user_activity_logs",
      "user_blocks",
      "svip_recharges",
      "recharge_receipts",
      "numeric_id_lookup",
      "email_accounts",
      "user_audit_profiles",
      "users",
    )
    val PRESERVED_CATALOG_COLLECTIONS = listOf(
      "emoji_catalog",
      "gift_catalog",
      "level_configs",
      "cp_level_configs",
      "svip_configs",
      "rocket_tier_configs",
      "app_config",
      "admins",
    )
  }

  private fun handleFlowError(
    error: Throwable,
    operationType: OperationType,
    path: String,
    expectedUid: String,
  ) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }

  // --- Super Admin Registry (Kick Immunity) & Delegated Recharge-Only Agents ---

  suspend fun registerCurrentAdminUid(): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = db.collection("admins").document(uid)
    try {
      docRef.set(
        mapOf(
          "uid" to uid,
          "role" to "super_admin",
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
        SetOptions.merge(),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  fun observeProtectedAdminUids(): Flow<Set<String>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("admins").snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
        }
        .catch { error ->
          handleFlowError(error, OperationType.LIST, "admins", uid)
          emit(emptySet())
        },
    )
  }

  suspend fun isAdminUid(targetUid: String): Boolean {
    val cleanUid = targetUid.trim()
    if (cleanUid.isBlank()) return false
    val docRef = db.collection("admins").document(cleanUid)
    return try {
      docRef.get().await().exists()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      false
    }
  }

  fun observeIsRechargeAgent(): Flow<Boolean> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("recharge_agents").document(uid).snapshots()
        .map { it.exists() }
        .catch { error ->
          handleFlowError(error, OperationType.GET, "recharge_agents/$uid", uid)
          emit(false)
        },
    )
  }

  fun observeRechargeAgentsAsAdmin(): Flow<List<RechargeAgentRecord>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("recharge_agents").snapshots()
        .map { snapshot ->
          snapshot.toObjects(RechargeAgentRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        }
        .catch { error ->
          handleFlowError(error, OperationType.LIST, "recharge_agents", uid)
          emit(emptyList())
        },
    )
  }

  suspend fun grantRechargeAgentByNumericId(numericId: String): Result<RechargeAgentRecord> = runCatching {
    val adminUid = requireUserId()
    val cleanId = numericId.filter { it.isDigit() }
    require(cleanId.length == 10) { "कृपया सही 10 अंकों की यूज़र ID दर्ज करें।" }
    val target = resolveUserForAdminCoinAction(cleanId)
    require(target.userId != adminUid) { "आप पहले से सुपर एडमिन हैं।" }
    val userSnap = try {
      db.collection("users").document(target.userId).get().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, "users/${target.userId}")
      throw e
    }
    val displayName = SwarUserIdentity.sanitizePublicDisplayName(
      userSnap.getString("displayName")?.ifBlank { target.displayName } ?: target.displayName,
      fallback = "Swar User",
    ).take(40)
    val avatarUrl = (userSnap.getString("avatarUrl")?.ifBlank { target.avatarUrl } ?: target.avatarUrl).take(600)
    val docRef = db.collection("recharge_agents").document(target.userId)
    val payload = mapOf(
      "agentUid" to target.userId,
      "numericId" to cleanId,
      "displayName" to displayName,
      "avatarUrl" to avatarUrl,
      "grantedByUid" to adminUid,
      "role" to "recharge_agent",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    try {
      docRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
    RechargeAgentRecord(
      agentUid = target.userId,
      numericId = cleanId,
      displayName = displayName,
      avatarUrl = avatarUrl,
      grantedByUid = adminUid,
      role = "recharge_agent",
    )
  }

  suspend fun revokeRechargeAgent(agentUid: String): Result<Unit> = runCatching {
    requireUserId()
    val cleanUid = agentUid.trim()
    require(cleanUid.isNotBlank()) { "अमान्य एजेंट आईडी।" }
    val docRef = db.collection("recharge_agents").document(cleanUid)
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  // --- User Follow / Following System ---

  fun observeFollowedUserIds(): Flow<Set<String>> = flow {
    val uid = requireUserId()
    val query = db.collection("user_follows").whereEqualTo("followerUid", uid)
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            doc.getString("followedUid")?.trim()?.takeIf(String::isNotBlank)
          }.toSet()
        }
        .catch { error ->
          handleFlowError(error, OperationType.LIST, "user_follows", uid)
          emit(emptySet())
        },
    )
  }

  suspend fun followUser(
    followedUid: String,
    followedName: String,
    followedAvatarUrl: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanTarget = followedUid.trim().take(128)
    require(cleanTarget.isNotBlank() && cleanTarget != uid) { "आप स्वयं को फॉलो नहीं कर सकते।" }
    val followId = "${uid}_${cleanTarget}"
    val docRef = db.collection("user_follows").document(followId)
    val safeName = SwarUserIdentity.sanitizePublicDisplayName(followedName, "Swar User").take(40)
    val safeAvatar = followedAvatarUrl.trim().take(600)
    try {
      docRef.set(
        mapOf(
          "followerUid" to uid,
          "followedUid" to cleanTarget,
          "followedName" to safeName,
          "followedAvatarUrl" to safeAvatar,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun unfollowUser(followedUid: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    val cleanTarget = followedUid.trim().take(128)
    if (cleanTarget.isBlank() || cleanTarget == uid) return@runCatching
    val docRef = db.collection("user_follows").document("${uid}_${cleanTarget}")
    try {
      docRef.delete().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }
}
