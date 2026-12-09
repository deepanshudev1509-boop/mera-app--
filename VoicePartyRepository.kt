package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.random.Random

class InsufficientCoinsException(message: String) : IllegalStateException(message)

sealed interface SeatActionResult {
    data class Seated(val seatIndex: Int) : SeatActionResult
    data object Vacated : SeatActionResult
    data object LockedByHost : SeatActionResult
    data object HostOnlyMic : SeatActionResult
    data object GuestsNotAllowed : SeatActionResult
    data class OccupiedByOther(val occupantName: String) : SeatActionResult
    data class AdminClearedOther(val occupantName: String) : SeatActionResult
}

class VoicePartyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isBootstrappedOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email?.equals(ADMIN_EMAIL, ignoreCase = true) == true && user.isEmailVerified
    }

    private suspend fun isCallerAdmin(): Boolean {
        if (isBootstrappedOwner()) return true
        val uid = auth.currentUser?.uid ?: return false
        val snap = db.collection("users").document(uid).get().await()
        val banned = snap.getBoolean("banned") == true
        val role = UserRole.fromRaw(snap.getString("role"))
        return !banned && role.canAccessAdminCenter()
    }

    private suspend fun requireAdminCaller() {
        check(isCallerAdmin()) { "Admin access required." }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<UserProfile> { it.effectivePublicId() == OWNER_PUBLIC_ID }
                                .thenBy { it.displayName.lowercase() }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeDirectoryUsers(): Flow<List<DirectoryUser>> = flow {
        val uid = requireUserId()
        val path = "directory"
        emitAll(
            db.collection("directory")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DirectoryUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.banned }
                        .sortedWith(
                            compareByDescending<DirectoryUser> { it.publicId == OWNER_PUBLIC_ID }
                                .thenBy { it.displayName.lowercase() }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserSocialStats(targetUserId: String): Flow<UserSocialStats> = flow {
        val myUid = requireUserId()
        require(targetUserId.isNotBlank()) { "Target user ID required." }

        val giftsFlow = db.collection("gift_events")
            .whereArrayContains("involvedUids", targetUserId)
            .snapshots()
            .map { snap ->
                snap.documents.sumOf { doc ->
                    (doc.get("totalCoins") as? Number)?.toLong() ?: 0L
                }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "gift_events", myUid)
                emit(0L)
            }

        val friendsFlow = db.collection("friendships")
            .whereArrayContains("participants", targetUserId)
            .snapshots()
            .map { snap ->
                val count = snap.size()
                val isFriend = snap.documents.any { doc ->
                    val participants = (doc.get("participants") as? List<*>).orEmpty()
                    myUid in participants
                }
                count to isFriend
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "friendships", myUid)
                emit(0 to false)
            }

        val followersFlow = db.collection("directory").document(targetUserId)
            .collection("followers")
            .snapshots()
            .map { snap ->
                val count = snap.size()
                val isFollowing = snap.documents.any { it.id == myUid }
                count to isFollowing
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, "directory/$targetUserId/followers", myUid)
                emit(0 to false)
            }

        emitAll(
            combine(giftsFlow, friendsFlow, followersFlow) { gifting, friends, followers ->
                UserSocialStats(
                    giftingCoins = gifting,
                    friendsCount = friends.first,
                    followersCount = followers.first,
                    isFriend = friends.second,
                    isFollowing = followers.second
                )
            }
        )
    }

    fun observeAppShareConfig(): Flow<AppShareConfig> = flow {
        val uid = requireUserId()
        val path = "app_config/share"
        emitAll(
            db.collection("app_config").document("share")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) AppShareConfig()
                    else snapshot.toObject(AppShareConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppShareConfig()
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    emit(AppShareConfig())
                }
        )
    }

    suspend fun adminUpdateAppShareConfig(
        apkDownloadUrl: String,
        releaseNote: String
    ): Result<Unit> {
        val path = "app_config/share"
        return try {
            requireUserId()
            requireAdminCaller()
            val cleanUrl = apkDownloadUrl.trim().take(500)
            require(cleanUrl.isEmpty() || cleanUrl.startsWith("https://")) {
                "Download URL must start with https:// (or be empty)."
            }
            val cleanNote = releaseNote.trim().take(160)
                .ifEmpty { "Tap Download APK or Share APK directly to another phone" }
            db.collection("app_config").document("share").set(
                mapOf(
                    "apkDownloadUrl" to cleanUrl,
                    "releaseNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(targetUserId: String): Result<Boolean> {
        val path = "directory/$targetUserId/followers"
        return try {
            val myUid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != myUid) { "Cannot follow yourself." }
            val ref = db.collection("directory").document(targetUserId)
                .collection("followers").document(myUid)
            val snap = ref.get().await()
            val nowFollowing = if (snap.exists()) {
                ref.delete().await()
                false
            } else {
                ref.set(
                    mapOf(
                        "followerId" to myUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            }
            Result.success(nowFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFriend(targetUserId: String): Result<Boolean> {
        val myUid = auth.currentUser?.uid ?: "unauthenticated"
        val pair = listOf(myUid, targetUserId).sorted()
        val pairId = "${pair[0]}_${pair[1]}"
        val path = "friendships/$pairId"
        return try {
            val verifiedUid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != verifiedUid) { "Cannot add yourself as a friend." }
            val ordered = listOf(verifiedUid, targetUserId).sorted()
            val docId = "${ordered[0]}_${ordered[1]}"
            val ref = db.collection("friendships").document(docId)
            val snap = ref.get().await()
            val nowFriend = if (snap.exists()) {
                ref.delete().await()
                false
            } else {
                ref.set(
                    mapOf(
                        "pairId" to docId,
                        "participants" to ordered,
                        "initiatorId" to verifiedUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            }
            Result.success(nowFriend)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDmThreads(userId: String): Flow<List<DmThread>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "dm_threads"
        emitAll(
            db.collection("dm_threads")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DmThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeDmMessages(threadId: String): Flow<List<DmMessage>> = flow {
        val uid = requireUserId()
        require(threadId.isNotBlank()) { "Thread ID must not be blank." }
        val path = "dm_threads/$threadId/messages"
        emitAll(
            db.collection("dm_threads").document(threadId).collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DmMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        defaultDisplayName: String,
        email: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val ownerAccount = isBootstrappedOwner()
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val cleanEmail = email.trim().take(120)
            val safeName = sanitizeDisplayName(defaultDisplayName)
            val starterEntry = EntryEffect.starterEntryForUid(uid)

            if (!snap.exists()) {
                val assignedPublicId = if (ownerAccount) OWNER_PUBLIC_ID else generateNumericPublicId(uid)
                val assignedRole = if (ownerAccount) UserRole.OWNER.id else UserRole.USER.id
                val assignedFrame = if (ownerAccount) AvatarFrame.OWNER_FRAME.id else AvatarFrame.NONE.id
                val assignedFrames = if (ownerAccount) AvatarFrame.unlockableFrameIds() else emptyList()
                val assignedEntry = if (ownerAccount) EntryEffect.OWNER_IMPERIAL.id else starterEntry.id
                val assignedEntries = if (ownerAccount) EntryEffect.allEntryIds() else listOf(starterEntry.id)

                val payload = mapOf(
                    "userId" to uid,
                    "publicId" to assignedPublicId,
                    "displayName" to safeName,
                    "email" to cleanEmail,
                    "coins" to 500L,
                    "vipEnabled" to true,
                    "role" to assignedRole,
                    "activeFrame" to assignedFrame,
                    "unlockedFrames" to assignedFrames,
                    "activeEntry" to assignedEntry,
                    "unlockedEntries" to assignedEntries,
                    "banned" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                syncDirectoryEntry(
                    userId = uid,
                    publicId = assignedPublicId,
                    displayName = safeName,
                    role = assignedRole,
                    activeFrame = assignedFrame,
                    activeEntry = assignedEntry,
                    vipEnabled = true,
                    banned = false
                )
            } else {
                val updates = mutableMapOf<String, Any>()
                val existingPublicId = snap.getString("publicId").orEmpty()
                val existingRole = snap.getString("role").orEmpty()
                val existingActiveFrame = snap.getString("activeFrame").orEmpty()
                val existingUnlocked = (snap.get("unlockedFrames") as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()
                val existingActiveEntry = snap.getString("activeEntry").orEmpty()
                val existingUnlockedEntries = (snap.get("unlockedEntries") as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()

                if (cleanEmail.isNotEmpty() && snap.getString("email").isNullOrBlank()) {
                    updates["email"] = cleanEmail
                }
                if (ownerAccount) {
                    if (existingPublicId != OWNER_PUBLIC_ID) updates["publicId"] = OWNER_PUBLIC_ID
                    if (existingRole != UserRole.OWNER.id) updates["role"] = UserRole.OWNER.id
                    val allFrames = AvatarFrame.unlockableFrameIds()
                    if (!existingUnlocked.containsAll(allFrames)) {
                        updates["unlockedFrames"] = (existingUnlocked + allFrames).distinct()
                    }
                    if (existingActiveFrame.isBlank() || existingActiveFrame == AvatarFrame.NONE.id) {
                        updates["activeFrame"] = AvatarFrame.OWNER_FRAME.id
                    }
                    val allEntries = EntryEffect.allEntryIds()
                    if (!existingUnlockedEntries.containsAll(allEntries)) {
                        updates["unlockedEntries"] = (existingUnlockedEntries + allEntries).distinct()
                    }
                    if (existingActiveEntry.isBlank()) {
                        updates["activeEntry"] = EntryEffect.OWNER_IMPERIAL.id
                    }
                    if (!snap.contains("banned")) updates["banned"] = false
                } else {
                    if (existingPublicId.isBlank()) updates["publicId"] = generateNumericPublicId(uid)
                    if (existingRole.isBlank()) updates["role"] = UserRole.USER.id
                    if (existingActiveFrame.isBlank()) updates["activeFrame"] = AvatarFrame.NONE.id
                    if (!snap.contains("unlockedFrames")) updates["unlockedFrames"] = emptyList<String>()
                    if (existingActiveEntry.isBlank()) updates["activeEntry"] = starterEntry.id
                    if (!snap.contains("unlockedEntries")) updates["unlockedEntries"] = listOf(starterEntry.id)
                    if (!snap.contains("banned")) updates["banned"] = false
                }
                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.update(updates).await()
                }
                val finalPublicId = (updates["publicId"] as? String)
                    ?: existingPublicId.ifBlank { if (ownerAccount) OWNER_PUBLIC_ID else generateNumericPublicId(uid) }
                val finalRole = (updates["role"] as? String)
                    ?: existingRole.ifBlank { UserRole.USER.id }
                val finalFrame = (updates["activeFrame"] as? String)
                    ?: existingActiveFrame.ifBlank { AvatarFrame.NONE.id }
                val finalEntry = (updates["activeEntry"] as? String)
                    ?: existingActiveEntry.ifBlank { starterEntry.id }
                val finalName = snap.getString("displayName").orEmpty().ifBlank { safeName }
                val finalVip = snap.getBoolean("vipEnabled") ?: true
                val finalBanned = (updates["banned"] as? Boolean) ?: (snap.getBoolean("banned") == true)
                val finalCustomFrameId = snap.getString("activeCustomFrameId").orEmpty()
                val finalCustomEntryId = snap.getString("assignedCustomEntryId").orEmpty()
                syncDirectoryEntry(
                    userId = uid,
                    publicId = finalPublicId,
                    displayName = finalName,
                    role = finalRole,
                    activeFrame = finalFrame,
                    activeEntry = finalEntry,
                    vipEnabled = finalVip,
                    banned = finalBanned,
                    activeCustomFrameId = finalCustomFrameId,
                    assignedCustomEntryId = finalCustomEntryId
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(userId: String, displayName: String, vipEnabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanName = sanitizeDisplayName(displayName)
            val docRef = db.collection("users").document(uid)
            docRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "vipEnabled" to vipEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val snap = docRef.get().await()
            syncDirectoryFromSnap(uid, snap)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun equipFrame(userId: String, frame: AvatarFrame): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val unlocked = (snap.get("unlockedFrames") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            check(frame == AvatarFrame.NONE || frame.id in unlocked || isBootstrappedOwner()) {
                "You have not unlocked the ${frame.label} frame yet."
            }
            docRef.update(
                mapOf(
                    "activeFrame" to frame.id,
                    "activeCustomFrameId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncDirectoryFromSnap(uid, docRef.get().await())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun equipCustomFrame(userId: String, customFrameId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val unlockedCustom = (snap.get("unlockedCustomFrames") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            check(customFrameId.isBlank() || customFrameId in unlockedCustom || isBootstrappedOwner()) {
                "You have not unlocked this custom frame yet."
            }
            docRef.update(
                mapOf(
                    "activeFrame" to AvatarFrame.NONE.id,
                    "activeCustomFrameId" to customFrameId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncDirectoryFromSnap(uid, docRef.get().await())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun equipEntry(userId: String, entry: EntryEffect): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val unlocked = (snap.get("unlockedEntries") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            check(!entry.isPremium || entry.id in unlocked || isBootstrappedOwner()) {
                "You have not unlocked ${entry.label} entry yet."
            }
            docRef.update(
                mapOf(
                    "activeEntry" to entry.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncDirectoryFromSnap(uid, docRef.get().await())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCoins(userId: String, amount: Long): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(amount > 0L) { "Top-up amount must be positive." }
            val docRef = db.collection("users").document(uid)
            val updatedBalance = db.runTransaction { tx ->
                val snapshot = tx.get(docRef)
                val current = (snapshot.get("coins") as? Number)?.toLong() ?: 500L
                val next = (current + amount).coerceIn(0L, 1_000_000_000L)
                tx.update(
                    docRef,
                    mapOf(
                        "coins" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                next
            }.await()
            Result.success(updatedBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminAddCoins(targetUserId: String, deltaCoins: Long): Result<Long> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            requireAdminCaller()
            require(targetUserId.isNotBlank()) { "Target user ID is required." }
            val docRef = db.collection("users").document(targetUserId)
            val updated = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) error("Target user profile not found.")
                val current = (snap.get("coins") as? Number)?.toLong() ?: 0L
                val next = (current + deltaCoins).coerceIn(0L, 1_000_000_000L)
                tx.update(
                    docRef,
                    mapOf(
                        "coins" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                next
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminAssignRole(targetUserId: String, role: UserRole): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            requireAdminCaller()
            require(targetUserId.isNotBlank()) { "Target user ID is required." }
            val ownerCaller = isBootstrappedOwner()
            val docRef = db.collection("users").document(targetUserId)
            val snap = docRef.get().await()
            if (!snap.exists()) error("Target user not found.")

            val existingUnlocked = (snap.get("unlockedFrames") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val roleFrame = role.defaultFrame
            val allowRoleFrame = roleFrame != AvatarFrame.NONE && (!roleFrame.ownerOnly || ownerCaller)
            val nextUnlocked = if (allowRoleFrame) {
                (existingUnlocked + roleFrame.id).distinct()
            } else {
                existingUnlocked
            }
            val nextActiveFrame = if (allowRoleFrame) {
                roleFrame.id
            } else {
                snap.getString("activeFrame").orEmpty().ifBlank { AvatarFrame.NONE.id }
            }

            docRef.update(
                mapOf(
                    "role" to role.id,
                    "unlockedFrames" to nextUnlocked,
                    "activeFrame" to nextActiveFrame,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncDirectoryFromSnap(targetUserId, docRef.get().await())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminProvideFrame(
        targetUserId: String,
        frame: AvatarFrame?,
        grantAll: Boolean = false
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            requireAdminCaller()
            require(targetUserId.isNotBlank()) { "Target user ID is required." }
            val ownerCaller = isBootstrappedOwner()
            if (frame != null && frame.ownerOnly && !ownerCaller) {
                throw IllegalStateException("Only the Owner can provide ${frame.label}.")
            }
            val docRef = db.collection("users").document(targetUserId)
            val snap = docRef.get().await()
            if (!snap.exists()) error("Target user not found.")

            val existingUnlocked = (snap.get("unlockedFrames") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val addedFrames = when {
                grantAll -> AvatarFrame.grantableFrameIds(callerIsOwner = ownerCaller)
                frame != null && frame != AvatarFrame.NONE -> listOf(frame.id)
                else -> emptyList()
            }
            val nextUnlocked = (existingUnlocked + addedFrames).distinct()
            val nextActiveFrame = when {
                frame != null && frame != AvatarFrame.NONE -> frame.id
                grantAll -> AvatarFrame.OWNER_FRAME.id
                else -> snap.getString("activeFrame").orEmpty().ifBlank { AvatarFrame.NONE.id }
            }

            docRef.update(
                mapOf(
                    "unlockedFrames" to nextUnlocked,
                    "activeFrame" to nextActiveFrame,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncDirectoryFromSnap(targetUserId, docRef.get().await())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminProvideEntry(
        targetUserId: String,
        entry: EntryEffect?,
        grantAll: Boolean = false
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            requireAdminCaller()
            require(targetUserId.isNotBlank()) { "Target user ID is required." }
            val docRef = db.collection("users").document(targetUserId)
            val snap = docRef.get().await()
            if (!snap.exists()) error("Target user not found.")

            val existingUnlocked = (snap.get("unlockedEntries") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val addedEntries = when {
                grantAll -> EntryEffect.allEntryIds()
                entry != null -> listOf(entry.id)
                else -> emptyList()
            }
            val nextUnlocked = (existingUnlocked + addedEntries).distinct()
            val nextActiveEntry = when {
                entry != null -> entry.id
                grantAll -> EntryEffect.OWNER_IMPERIAL.id
                else -> snap.getString("activeEntry").orEmpty().ifBlank { EntryEffect.starterEntryForUid(targetUserId).id }
            }

            docRef.update(
                mapOf(
                    "unlockedEntries" to nextUnlocked,
                    "activeEntry" to nextActiveEntry,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncDirectoryFromSnap(targetUserId, docRef.get().await())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerProvideFrameToAllUsers(frame: AvatarFrame): Result<Int> {
        val path = "users"
        return try {
            requireUserId()
            check(isBootstrappedOwner()) { "Only the Owner can provide frames to everyone." }
            require(frame != AvatarFrame.NONE) { "Select a frame to give." }

            val allSnap = db.collection("users").get().await()
            var updatedCount = 0
            for (doc in allSnap.documents) {
                val uid = doc.id
                val existingUnlocked = (doc.get("unlockedFrames") as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()
                val nextUnlocked = (existingUnlocked + frame.id).distinct()
                doc.reference.update(
                    mapOf(
                        "unlockedFrames" to nextUnlocked,
                        "activeFrame" to frame.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                syncDirectoryFromSnap(uid, doc.reference.get().await())
                updatedCount++
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerProvideEntryToAllUsers(entry: EntryEffect): Result<Int> {
        val path = "users"
        return try {
            requireUserId()
            check(isBootstrappedOwner()) { "Only the Owner can provide room entries to everyone." }

            val allSnap = db.collection("users").get().await()
            var updatedCount = 0
            for (doc in allSnap.documents) {
                val uid = doc.id
                val existingUnlocked = (doc.get("unlockedEntries") as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()
                val nextUnlocked = (existingUnlocked + entry.id).distinct()
                doc.reference.update(
                    mapOf(
                        "unlockedEntries" to nextUnlocked,
                        "activeEntry" to entry.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                syncDirectoryFromSnap(uid, doc.reference.get().await())
                updatedCount++
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserBan(targetUserId: String, banned: Boolean): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val adminUid = requireUserId()
            requireAdminCaller()
            require(targetUserId.isNotBlank()) { "Target user ID is required." }
            check(targetUserId != adminUid) { "Admin cannot ban their own account." }
            val docRef = db.collection("users").document(targetUserId)
            val snap = docRef.get().await()
            if (!snap.exists()) error("Target user not found.")
            docRef.update(
                mapOf(
                    "banned" to banned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncDirectoryFromSnap(targetUserId, docRef.get().await())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            requireAdminCaller()
            require(roomId.isNotBlank()) { "Room ID is required." }
            db.collection("rooms").document(roomId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        targetUser: DirectoryUser,
        senderProfile: UserProfile,
        text: String
    ): Result<String> {
        val cleanText = text.trim().take(500)
        require(cleanText.isNotEmpty()) { "Message cannot be empty." }
        val uid = requireUserId()
        require(targetUser.userId.isNotBlank() && targetUser.userId != uid) {
            "Choose another user to message."
        }
        val pair = listOf(uid, targetUser.userId).sorted()
        val threadId = "${pair[0]}_${pair[1]}"
        val path = "dm_threads/$threadId"
        return try {
            val threadRef = db.collection("dm_threads").document(threadId)
            val snap = threadRef.get().await()
            val isUserA = pair[0] == uid
            val myName = sanitizeDisplayName(senderProfile.displayName)
            val targetName = sanitizeDisplayName(targetUser.displayName)
            val myPublicId = senderProfile.effectivePublicId()
            val targetPublicId = targetUser.publicId.ifBlank { generateNumericPublicId(targetUser.userId) }
            val myFrame = senderProfile.activeFrameEnum().id
            val targetFrame = targetUser.activeFrameEnum().id

            if (!snap.exists()) {
                val threadPayload = mapOf(
                    "threadId" to threadId,
                    "participants" to pair,
                    "userAId" to pair[0],
                    "userBId" to pair[1],
                    "userAName" to if (isUserA) myName else targetName,
                    "userBName" to if (isUserA) targetName else myName,
                    "userAPublicId" to if (isUserA) myPublicId else targetPublicId,
                    "userBPublicId" to if (isUserA) targetPublicId else myPublicId,
                    "userAFrame" to if (isUserA) myFrame else targetFrame,
                    "userBFrame" to if (isUserA) targetFrame else myFrame,
                    "lastMessage" to cleanText.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                threadRef.set(threadPayload).await()
            } else {
                threadRef.update(
                    mapOf(
                        "userAName" to if (isUserA) myName else targetName,
                        "userBName" to if (isUserA) targetName else myName,
                        "userAPublicId" to if (isUserA) myPublicId else targetPublicId,
                        "userBPublicId" to if (isUserA) targetPublicId else myPublicId,
                        "userAFrame" to if (isUserA) myFrame else targetFrame,
                        "userBFrame" to if (isUserA) targetFrame else myFrame,
                        "lastMessage" to cleanText.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val msgRef = threadRef.collection("messages").document()
            msgRef.set(
                mapOf(
                    "threadId" to threadId,
                    "senderId" to uid,
                    "senderName" to myName,
                    "senderPublicId" to myPublicId,
                    "senderRole" to senderProfile.roleEnum().id,
                    "senderFrame" to myFrame,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(threadId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncDirectoryFromSnap(userId: String, snap: DocumentSnapshot) {
        if (!snap.exists()) return
        syncDirectoryEntry(
            userId = userId,
            publicId = snap.getString("publicId").orEmpty().ifBlank { generateNumericPublicId(userId) },
            displayName = snap.getString("displayName").orEmpty().ifBlank { "Guest" },
            role = snap.getString("role").orEmpty().ifBlank { UserRole.USER.id },
            activeFrame = snap.getString("activeFrame").orEmpty().ifBlank { AvatarFrame.NONE.id },
            activeCustomFrameId = snap.getString("activeCustomFrameId").orEmpty(),
            activeEntry = snap.getString("activeEntry").orEmpty().ifBlank { EntryEffect.starterEntryForUid(userId).id },
            assignedCustomEntryId = snap.getString("assignedCustomEntryId").orEmpty(),
            vipEnabled = snap.getBoolean("vipEnabled") ?: true,
            banned = snap.getBoolean("banned") == true
        )
    }

    private suspend fun syncDirectoryEntry(
        userId: String,
        publicId: String,
        displayName: String,
        role: String,
        activeFrame: String,
        activeEntry: String,
        vipEnabled: Boolean,
        banned: Boolean,
        activeCustomFrameId: String = "",
        assignedCustomEntryId: String = ""
    ) {
        val dirPayload = mapOf(
            "userId" to userId,
            "publicId" to publicId.take(24),
            "displayName" to sanitizeDisplayName(displayName),
            "role" to UserRole.fromRaw(role).id,
            "activeFrame" to AvatarFrame.fromRaw(activeFrame).id,
            "activeCustomFrameId" to activeCustomFrameId,
            "activeEntry" to EntryEffect.fromRawOrDefault(activeEntry, userId).id,
            "assignedCustomEntryId" to assignedCustomEntryId,
            "vipEnabled" to vipEnabled,
            "banned" to banned,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            db.collection("directory").document(userId).set(dirPayload).await()
        }
    }

    fun observePublicRooms(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<VoiceRoom?> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank()) { "Room ID must not be blank." }
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeRoomMembers(roomId: String): Flow<List<RoomMember>> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank()) { "Room ID must not be blank." }
        val path = "rooms/$roomId/members"
        emitAll(
            db.collection("rooms").document(roomId).collection("members")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.joinedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank()) { "Room ID must not be blank." }
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereEqualTo("roomVisibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCatHistory(userId: String): Flow<List<CatRound>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/cat_rounds"
        emitAll(
            db.collection("users").document(uid).collection("cat_rounds")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CatRound::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(10)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeGameHistory(userId: String): Flow<List<GameRound>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/game_rounds"
        emitAll(
            db.collection("users").document(uid).collection("game_rounds")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRound::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(15)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun seedStarterRoomsIfEmpty(userId: String): Result<Unit> {
        val path = "rooms"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val existingRooms = db.collection("rooms")
                .whereEqualTo("visibility", "public")
                .limit(1)
                .get()
                .await()
            if (!existingRooms.isEmpty) {
                return Result.success(Unit)
            }
            val starters = listOf(
                Triple("Late Night Adda & Songs", "Aarav", RoomCategory.MUSIC_CHAT) to 42L,
                Triple("Greedy Cat & Masti Squad", "Riya", RoomCategory.PARTY_GAMES) to 19L,
                Triple("Cricket & Tech Charcha", "Kabir", RoomCategory.TALK) to 31L
            )
            val batch = db.batch()
            for ((idx, item) in starters.withIndex()) {
                val (meta, online) = item
                val docRef = db.collection("rooms").document()
                val starterPublicId = if (idx == 0) "1033235" else generateNumericPublicId("${uid}_$idx")
                val payload = mapOf(
                    "title" to meta.first,
                    "hostName" to meta.second,
                    "hostPublicId" to starterPublicId,
                    "ownerId" to uid,
                    "category" to meta.third.label,
                    "visibility" to "public",
                    "onlineCount" to online,
                    "micCount" to 10,
                    "seats" to List(10) { "" },
                    "seatUids" to List(10) { "" },
                    "lockedSeats" to emptyList<Long>(),
                    "mutedSeatIndices" to emptyList<Long>(),
                    "invitedNames" to emptyList<String>(),
                    "announcement" to "Welcome everyone! Let's chat and have fun!",
                    "memberFee" to 20L,
                    "blacklistedUids" to emptyList<String>(),
                    "guestsAllowed" to true,
                    "micPermission" to "all",
                    "roomLocked" to false,
                    "micThemeId" to MicThemeOption.DEFAULT.id,
                    "noiseReductionEnabled" to true,
                    "chatClearedAtMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        title: String,
        category: RoomCategory,
        hostProfile: UserProfile
    ): Result<String> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.isNotEmpty()) { "Room title cannot be empty." }
            val cleanHost = sanitizeDisplayName(hostProfile.displayName)
            val roomRef = db.collection("rooms").document()
            path = roomRef.path
            val seats = MutableList(10) { "" }.apply { this[0] = cleanHost }
            val seatUids = MutableList(10) { "" }.apply { this[0] = uid }
            val announcement = "Welcome everyone! Let's chat and have fun!"
            val payload = mapOf(
                "title" to cleanTitle,
                "hostName" to cleanHost,
                "hostPublicId" to hostProfile.effectivePublicId(),
                "ownerId" to uid,
                "category" to category.label,
                "visibility" to "public",
                "onlineCount" to 1L,
                "micCount" to 10,
                "seats" to seats,
                "seatUids" to seatUids,
                "lockedSeats" to emptyList<Long>(),
                "mutedSeatIndices" to emptyList<Long>(),
                "invitedNames" to emptyList<String>(),
                "announcement" to announcement,
                "memberFee" to 20L,
                "blacklistedUids" to emptyList<String>(),
                "guestsAllowed" to true,
                "micPermission" to "all",
                "roomLocked" to false,
                "micThemeId" to MicThemeOption.DEFAULT.id,
                "noiseReductionEnabled" to true,
                "giftBannerEnabled" to true,
                "luckyGiftBannerEnabled" to true,
                "gameWinBannerEnabled" to true,
                "giftAnimationEnabled" to true,
                "frameAnimationEnabled" to true,
                "entryAnimationEnabled" to true,
                "chatClearedAtMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            upsertRoomMemberDoc(roomRef.id, uid, hostProfile)
            val entry = hostProfile.activeEntryEnum()
            postRoomMessageInternal(
                roomId = roomRef.id,
                senderId = uid,
                senderName = cleanHost,
                senderRole = hostProfile.roleEnum(),
                entryEffect = entry.id,
                customEntryId = hostProfile.assignedCustomEntryId,
                bannerCategory = "entry",
                text = "Welcome $announcement $cleanHost into the room",
                giftMessage = false,
                vipSender = hostProfile.vipEnabled
            )
            Result.success(roomRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun enterRoom(
        roomId: String,
        asHost: Boolean,
        userProfile: UserProfile
    ): Result<Int?> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(roomId.isNotBlank()) { "Room ID must not be blank." }
            val cleanName = sanitizeDisplayName(userProfile.displayName)
            val roomRef = db.collection("rooms").document(roomId)
            val userRef = db.collection("users").document(uid)
            val memberRef = roomRef.collection("members").document(uid)
            val admin = isCallerAdmin()
            val (assignedSeat, announcementText) = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room no longer exists.")
                val ownerId = snap.getString("ownerId").orEmpty()
                val blacklisted = (snap.get("blacklistedUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()
                if (uid in blacklisted && ownerId != uid && !admin) {
                    error("You have been blocked from this room by the host.")
                }
                val roomLocked = snap.getBoolean("roomLocked") == true
                if (roomLocked && ownerId != uid && !admin) {
                    error("This room is currently locked by the host.")
                }
                val memberSnap = tx.get(memberRef)
                val memberFee = (snap.get("memberFee") as? Number)?.toLong() ?: 0L
                val alreadyInRoom = memberSnap.exists()
                if (memberFee > 0L && ownerId != uid && !admin && !alreadyInRoom) {
                    val userSnap = tx.get(userRef)
                    val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                    if (currentCoins < memberFee) {
                        throw InsufficientCoinsException("Member fee is $memberFee coins to enter this room.")
                    }
                    tx.update(
                        userRef,
                        mapOf(
                            "coins" to (currentCoins - memberFee),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val targetMicCount = normalizeMicCount(
                    (snap.get("micCount") as? Number)?.toInt(),
                    (snap.get("seats") as? List<*>)?.size ?: 10
                )
                val seats = readStringList(snap.get("seats"), targetMicCount)
                val seatUids = readStringList(snap.get("seatUids"), targetMicCount)
                val online = (snap.get("onlineCount") as? Number)?.toLong() ?: 0L
                val locked = (snap.get("lockedSeats") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toInt() }
                    ?.toSet()
                    ?: emptySet()

                var seatIdx: Int? = seatUids.indexOfFirst { it == uid }.takeIf { it >= 0 }
                if (asHost && seatIdx == null && (ownerId == uid || admin || 0 !in locked) && seatUids[0].isBlank()) {
                    seats[0] = cleanName
                    seatUids[0] = uid
                    seatIdx = 0
                }
                tx.update(
                    roomRef,
                    mapOf(
                        "onlineCount" to (online + 1L).coerceAtMost(10000L),
                        "seats" to seats,
                        "seatUids" to seatUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val announce = snap.getString("announcement").orEmpty()
                    .ifBlank { "Welcome everyone! Let's chat and have fun!" }
                seatIdx to announce
            }.await()

            upsertRoomMemberDoc(roomId, uid, userProfile)
            val entry = userProfile.activeEntryEnum()
            val liveCustomEntry = userProfile.assignedCustomEntryId.ifBlank {
                runCatching { db.collection("users").document(uid).get().await().getString("assignedCustomEntryId").orEmpty() }.getOrDefault("")
            }
            runCatching {
                postRoomMessageInternal(
                    roomId = roomId,
                    senderId = uid,
                    senderName = cleanName,
                    senderRole = userProfile.roleEnum(),
                    entryEffect = entry.id,
                    customEntryId = liveCustomEntry,
                    bannerCategory = "entry",
                    text = "Welcome $announcementText $cleanName into the room",
                    giftMessage = false,
                    vipSender = userProfile.vipEnabled
                )
            }
            Result.success(assignedSeat)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoomCleanup(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            if (roomId.isBlank()) return Result.success(Unit)
            val roomRef = db.collection("rooms").document(roomId)
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) return@runTransaction
                val count = normalizeMicCount(
                    (snap.get("micCount") as? Number)?.toInt(),
                    (snap.get("seats") as? List<*>)?.size ?: 10
                )
                val seats = readStringList(snap.get("seats"), count)
                val seatUids = readStringList(snap.get("seatUids"), count)
                val muted = (snap.get("mutedSeatIndices") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() }
                    ?.toMutableSet()
                    ?: mutableSetOf()
                val online = (snap.get("onlineCount") as? Number)?.toLong() ?: 1L
                for (i in 0 until count) {
                    if (seatUids[i] == uid) {
                        seats[i] = ""
                        seatUids[i] = ""
                        muted.remove(i.toLong())
                    }
                }
                tx.update(
                    roomRef,
                    mapOf(
                        "onlineCount" to max(0L, online - 1L),
                        "seats" to seats,
                        "seatUids" to seatUids,
                        "mutedSeatIndices" to muted.sorted(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            runCatching {
                roomRef.collection("members").document(uid).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun takeOrLeaveSeat(
        roomId: String,
        seatIndex: Int,
        displayName: String,
        userRole: UserRole = UserRole.USER
    ): Result<SeatActionResult> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(seatIndex in 0..29) { "Invalid seat index $seatIndex" }
            val cleanName = sanitizeDisplayName(displayName)
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            val outcome = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                val count = normalizeMicCount(
                    (snap.get("micCount") as? Number)?.toInt(),
                    (snap.get("seats") as? List<*>)?.size ?: 10
                )
                if (seatIndex >= count) error("Seat index out of current mic count.")
                val seats = readStringList(snap.get("seats"), count)
                val seatUids = readStringList(snap.get("seatUids"), count)
                val locked = (snap.get("lockedSeats") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toInt() }
                    ?.toSet()
                    ?: emptySet()
                val muted = (snap.get("mutedSeatIndices") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() }
                    ?.toMutableSet()
                    ?: mutableSetOf()
                val micPerm = snap.getString("micPermission").orEmpty().ifBlank { "all" }
                val guestsAllowed = snap.getBoolean("guestsAllowed") != false

                if (seatIndex in locked && ownerId != uid && !admin) {
                    return@runTransaction SeatActionResult.LockedByHost
                }
                val occupantUid = seatUids[seatIndex]
                val occupantName = seats[seatIndex]
                if (occupantUid.isNotBlank() && occupantUid != uid) {
                    if (admin || ownerId == uid) {
                        seats[seatIndex] = ""
                        seatUids[seatIndex] = ""
                        muted.remove(seatIndex.toLong())
                        tx.update(
                            roomRef,
                            mapOf(
                                "seats" to seats,
                                "seatUids" to seatUids,
                                "mutedSeatIndices" to muted.sorted(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        return@runTransaction SeatActionResult.AdminClearedOther(
                            occupantName.ifBlank { "speaker" }
                        )
                    }
                    return@runTransaction SeatActionResult.OccupiedByOther(
                        occupantName.ifBlank { "Another speaker" }
                    )
                }

                if (occupantUid == uid) {
                    seats[seatIndex] = ""
                    seatUids[seatIndex] = ""
                    muted.remove(seatIndex.toLong())
                    tx.update(
                        roomRef,
                        mapOf(
                            "seats" to seats,
                            "seatUids" to seatUids,
                            "mutedSeatIndices" to muted.sorted(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    SeatActionResult.Vacated
                } else {
                    if (micPerm == "host_only" && ownerId != uid && !admin) {
                        return@runTransaction SeatActionResult.HostOnlyMic
                    }
                    if (!guestsAllowed && ownerId != uid && !admin && userRole == UserRole.USER) {
                        return@runTransaction SeatActionResult.GuestsNotAllowed
                    }
                    for (i in 0 until count) {
                        if (seatUids[i] == uid) {
                            seats[i] = ""
                            seatUids[i] = ""
                            muted.remove(i.toLong())
                        }
                    }
                    seats[seatIndex] = cleanName
                    seatUids[seatIndex] = uid
                    muted.remove(seatIndex.toLong())
                    tx.update(
                        roomRef,
                        mapOf(
                            "seats" to seats,
                            "seatUids" to seatUids,
                            "mutedSeatIndices" to muted.sorted(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    SeatActionResult.Seated(seatIndex)
                }
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSeatLock(
        roomId: String,
        seatIndex: Int,
        hostName: String,
        senderRole: UserRole,
        vipEnabled: Boolean
    ): Result<Boolean> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(seatIndex in 0..29) { "Seat index out of bounds." }
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            val nowLocked = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only the room host or admin can lock seats." }
                val locked = (snap.get("lockedSeats") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() }
                    ?.toMutableSet()
                    ?: mutableSetOf()
                val target = seatIndex.toLong()
                val isNowLocked = if (locked.contains(target)) {
                    locked.remove(target)
                    false
                } else {
                    locked.add(target)
                    true
                }
                tx.update(
                    roomRef,
                    mapOf(
                        "lockedSeats" to locked.sorted(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                isNowLocked
            }.await()

            val actionLabel = if (nowLocked) "Locked Mic No.${seatIndex + 1}" else "Unlocked Mic No.${seatIndex + 1}"
            postRoomMessageInternal(
                roomId = roomId,
                senderId = uid,
                senderName = sanitizeDisplayName(hostName),
                senderRole = senderRole,
                text = actionLabel,
                giftMessage = false,
                vipSender = vipEnabled
            )
            Result.success(nowLocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSeatMuteByHostOrSelf(
        roomId: String,
        seatIndex: Int
    ): Result<Boolean> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(seatIndex in 0..29) { "Seat index out of bounds." }
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            val nowMuted = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                val count = normalizeMicCount(
                    (snap.get("micCount") as? Number)?.toInt(),
                    (snap.get("seats") as? List<*>)?.size ?: 10
                )
                val seatUids = readStringList(snap.get("seatUids"), count)
                val occupantUid = seatUids.getOrNull(seatIndex).orEmpty()
                check(ownerId == uid || admin || occupantUid == uid) {
                    "Only the host, admin, or seated user can mute this mic."
                }
                val muted = (snap.get("mutedSeatIndices") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() }
                    ?.toMutableSet()
                    ?: mutableSetOf()
                val target = seatIndex.toLong()
                val next = if (muted.contains(target)) {
                    muted.remove(target)
                    false
                } else {
                    muted.add(target)
                    true
                }
                tx.update(
                    roomRef,
                    mapOf(
                        "mutedSeatIndices" to muted.sorted(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                next
            }.await()
            Result.success(nowMuted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun kickFromSeat(
        roomId: String,
        seatIndex: Int,
        alsoBlacklist: Boolean,
        hostName: String,
        senderRole: UserRole,
        vipEnabled: Boolean
    ): Result<String> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(seatIndex in 0..29) { "Seat index out of bounds." }
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            val kickedName = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only the host or admin can kick speakers." }
                val count = normalizeMicCount(
                    (snap.get("micCount") as? Number)?.toInt(),
                    (snap.get("seats") as? List<*>)?.size ?: 10
                )
                val seats = readStringList(snap.get("seats"), count)
                val seatUids = readStringList(snap.get("seatUids"), count)
                val occupantName = seats.getOrNull(seatIndex).orEmpty()
                val occupantUid = seatUids.getOrNull(seatIndex).orEmpty()
                if (occupantUid.isBlank()) error("Mic No.${seatIndex + 1} is already empty.")
                seats[seatIndex] = ""
                seatUids[seatIndex] = ""
                val muted = (snap.get("mutedSeatIndices") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() }
                    ?.toMutableSet()
                    ?: mutableSetOf()
                muted.remove(seatIndex.toLong())
                val blacklist = (snap.get("blacklistedUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableSet()
                    ?: mutableSetOf()
                if (alsoBlacklist && occupantUid.isNotBlank() && occupantUid != ownerId) {
                    blacklist.add(occupantUid)
                }
                tx.update(
                    roomRef,
                    mapOf(
                        "seats" to seats,
                        "seatUids" to seatUids,
                        "mutedSeatIndices" to muted.sorted(),
                        "blacklistedUids" to blacklist.take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                occupantName.ifBlank { "Speaker" }
            }.await()

            postRoomMessageInternal(
                roomId = roomId,
                senderId = uid,
                senderName = sanitizeDisplayName(hostName),
                senderRole = senderRole,
                text = "Removed $kickedName from Mic No.${seatIndex + 1}" + if (alsoBlacklist) " (Blacklisted)" else "",
                giftMessage = false,
                vipSender = vipEnabled
            )
            Result.success(kickedName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteParticipant(
        roomId: String,
        inviteeName: String,
        hostName: String,
        senderRole: UserRole,
        vipEnabled: Boolean,
        targetSeatIndex: Int? = null
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val cleanInvitee = sanitizeDisplayName(inviteeName)
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only the host or admin can invite speakers." }
                val existing = (snap.get("invitedNames") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableList()
                    ?: mutableListOf()
                if (!existing.contains(cleanInvitee) && existing.size < 20) {
                    existing.add(cleanInvitee)
                }
                tx.update(
                    roomRef,
                    mapOf(
                        "invitedNames" to existing,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            val seatSuffix = if (targetSeatIndex != null && targetSeatIndex >= 0) {
                " to Mic No.${targetSeatIndex + 1}!"
            } else {
                " to join a voice mic!"
            }
            postRoomMessageInternal(
                roomId = roomId,
                senderId = uid,
                senderName = sanitizeDisplayName(hostName),
                senderRole = senderRole,
                text = "Invited $cleanInvitee$seatSuffix",
                giftMessage = false,
                vipSender = vipEnabled
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMicCountAndTheme(
        roomId: String,
        targetMicCount: Int? = null,
        micTheme: MicThemeOption? = null
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val userRef = db.collection("users").document(uid)
            val admin = isCallerAdmin()
            val ownerAccount = isBootstrappedOwner()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only Host or Admin can change mic settings." }
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (targetMicCount != null) {
                    require(targetMicCount in setOf(10, 15, 20, 30)) { "Mic count must be 10, 15, 20, or 30." }
                    val currentCount = normalizeMicCount(
                        (snap.get("micCount") as? Number)?.toInt(),
                        (snap.get("seats") as? List<*>)?.size ?: 10
                    )
                    val price = PartyCatalog.micTierPrices.firstOrNull { it.first == targetMicCount }?.second ?: 0L
                    if (targetMicCount > currentCount && price > 0L && !ownerAccount) {
                        val userSnap = tx.get(userRef)
                        val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                        if (currentCoins < price) {
                            throw InsufficientCoinsException("Need ${formatCoinsCompact(price)} coins to expand to $targetMicCount mics.")
                        }
                        tx.update(
                            userRef,
                            mapOf(
                                "coins" to (currentCoins - price),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    val seats = readStringList(snap.get("seats"), targetMicCount)
                    val seatUids = readStringList(snap.get("seatUids"), targetMicCount)
                    val locked = (snap.get("lockedSeats") as? List<*>)
                        ?.mapNotNull { (it as? Number)?.toLong() }
                        ?.filter { it in 0L until targetMicCount.toLong() }
                        ?: emptyList()
                    val muted = (snap.get("mutedSeatIndices") as? List<*>)
                        ?.mapNotNull { (it as? Number)?.toLong() }
                        ?.filter { it in 0L until targetMicCount.toLong() }
                        ?: emptyList()
                    updates["micCount"] = targetMicCount
                    updates["seats"] = seats
                    updates["seatUids"] = seatUids
                    updates["lockedSeats"] = locked
                    updates["mutedSeatIndices"] = muted
                }
                if (micTheme != null) {
                    updates["micThemeId"] = micTheme.id
                }
                tx.update(roomRef, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomSettings(
        roomId: String,
        title: String,
        announcement: String,
        memberFee: Long,
        blacklistedUids: List<String>,
        guestsAllowed: Boolean,
        micPermission: String
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.isNotEmpty()) { "Room name cannot be empty." }
            val cleanAnnouncement = announcement.trim().take(200)
                .ifEmpty { "Welcome everyone! Let's chat and have fun!" }
            val safeFee = memberFee.coerceIn(0L, 100_000L)
            val safePerm = if (micPermission == "host_only") "host_only" else "all"
            val safeBlacklist = blacklistedUids.filter { it.isNotBlank() }.distinct().take(50)
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only Host or Admin can edit Room Settings." }
                tx.update(
                    roomRef,
                    mapOf(
                        "title" to cleanTitle,
                        "announcement" to cleanAnnouncement,
                        "memberFee" to safeFee,
                        "blacklistedUids" to safeBlacklist,
                        "guestsAllowed" to guestsAllowed,
                        "micPermission" to safePerm,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoomEntryLock(roomId: String): Result<Boolean> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            val nowLocked = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only Host or Admin can lock the room." }
                val next = !(snap.getBoolean("roomLocked") == true)
                tx.update(
                    roomRef,
                    mapOf(
                        "roomLocked" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                next
            }.await()
            Result.success(nowLocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setRoomClearedTimestamp(roomId: String): Result<Long> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            val clearedAt = System.currentTimeMillis()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only Host or Admin can clear room messages for everyone." }
                tx.update(
                    roomRef,
                    mapOf(
                        "chatClearedAtMs" to clearedAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(clearedAt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setRoomNoiseReduction(roomId: String, enabled: Boolean): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                if (ownerId == uid || admin) {
                    tx.update(
                        roomRef,
                        mapOf(
                            "noiseReductionEnabled" to enabled,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomEffectToggles(
        roomId: String,
        giftBannerEnabled: Boolean,
        luckyGiftBannerEnabled: Boolean,
        gameWinBannerEnabled: Boolean,
        giftAnimationEnabled: Boolean,
        frameAnimationEnabled: Boolean,
        entryAnimationEnabled: Boolean
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only Host or Admin can change Room Effects." }
                tx.update(
                    roomRef,
                    mapOf(
                        "giftBannerEnabled" to giftBannerEnabled,
                        "luckyGiftBannerEnabled" to luckyGiftBannerEnabled,
                        "gameWinBannerEnabled" to gameWinBannerEnabled,
                        "giftAnimationEnabled" to giftAnimationEnabled,
                        "frameAnimationEnabled" to frameAnimationEnabled,
                        "entryAnimationEnabled" to entryAnimationEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateYouTubeUrl(roomId: String, url: String, senderProfile: UserProfile): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val cleanUrl = url.trim().take(300)
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only Host or Admin can change the YouTube player URL." }
                tx.update(
                    roomRef,
                    mapOf(
                        "youtubeUrl" to cleanUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            if (cleanUrl.isNotEmpty()) {
                runCatching {
                    postRoomMessageInternal(
                        roomId = roomId,
                        senderId = uid,
                        senderName = sanitizeDisplayName(senderProfile.displayName),
                        senderRole = senderProfile.roleEnum(),
                        text = "\uD83C\uDFAC started YouTube Watch Together: $cleanUrl",
                        giftMessage = false,
                        vipSender = senderProfile.vipEnabled
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun dropLuckyBag(
        roomId: String,
        totalCoins: Long,
        bagCount: Int,
        senderProfile: UserProfile
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(totalCoins in 50L..50_000L) { "Lucky Bag coins must be between 50 and 50,000." }
            require(bagCount in 2..20) { "Lucky Bag shares must be between 2 and 20." }
            val roomRef = db.collection("rooms").document(roomId)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                if (!roomSnap.exists()) error("Room not found.")
                val userSnap = tx.get(userRef)
                val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                if (currentCoins < totalCoins) {
                    throw InsufficientCoinsException("Need $totalCoins coins to drop this Lucky Bag.")
                }
                val existingPot = (roomSnap.get("luckyBagCoins") as? Number)?.toLong() ?: 0L
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to (currentCoins - totalCoins),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "luckyBagCoins" to (existingPot + totalCoins).coerceAtMost(10_000_000L),
                        "luckyBagRemaining" to bagCount,
                        "luckyBagClaimers" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            runCatching {
                postRoomMessageInternal(
                    roomId = roomId,
                    senderId = uid,
                    senderName = sanitizeDisplayName(senderProfile.displayName),
                    senderRole = senderProfile.roleEnum(),
                    bannerCategory = "lucky_bag",
                    text = "dropped a \uD83E\uDE99 $totalCoins coins Lucky Bag ($bagCount shares)!",
                    giftMessage = true,
                    vipSender = senderProfile.vipEnabled,
                    giftEmoji = "\uD83D\uDC5B",
                    giftName = "Lucky Bag",
                    giftCoins = totalCoins
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimLuckyBag(roomId: String, claimerProfile: UserProfile): Result<Long> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val userRef = db.collection("users").document(uid)
            val wonCoins = db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                if (!roomSnap.exists()) error("Room not found.")
                val pot = (roomSnap.get("luckyBagCoins") as? Number)?.toLong() ?: 0L
                val remaining = (roomSnap.get("luckyBagRemaining") as? Number)?.toInt() ?: 0
                val claimers = (roomSnap.get("luckyBagClaimers") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableList()
                    ?: mutableListOf()
                check(pot > 0L && remaining > 0) { "No Lucky Bag active right now." }
                check(uid !in claimers) { "You already grabbed from this Lucky Bag!" }

                val share = if (remaining == 1) {
                    pot
                } else {
                    val avg = (pot / remaining).coerceAtLeast(1L)
                    Random.nextLong(max(1L, avg / 2), (avg * 2).coerceAtMost(pot - remaining + 1) + 1)
                }.coerceIn(1L, pot)

                val userSnap = tx.get(userRef)
                val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                claimers.add(uid)
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to (currentCoins + share).coerceAtMost(1_000_000_000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "luckyBagCoins" to (pot - share).coerceAtLeast(0L),
                        "luckyBagRemaining" to (remaining - 1).coerceAtLeast(0),
                        "luckyBagClaimers" to claimers.take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                share
            }.await()
            runCatching {
                postRoomMessageInternal(
                    roomId = roomId,
                    senderId = uid,
                    senderName = sanitizeDisplayName(claimerProfile.displayName),
                    senderRole = claimerProfile.roleEnum(),
                    bannerCategory = "lucky_bag",
                    text = "grabbed +$wonCoins coins from the Lucky Bag!",
                    giftMessage = true,
                    vipSender = claimerProfile.vipEnabled,
                    giftEmoji = "\uD83E\uDE99",
                    giftName = "Lucky Bag Share",
                    giftCoins = wonCoins
                )
            }
            Result.success(wonCoins)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startOrResetPk(roomId: String, active: Boolean, profile: UserProfile): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val admin = isCallerAdmin()
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room not found.")
                val ownerId = snap.getString("ownerId").orEmpty()
                check(ownerId == uid || admin) { "Only Host or Admin can control PK Battle." }
                tx.update(
                    roomRef,
                    mapOf(
                        "pkActive" to active,
                        "pkScoreA" to 0L,
                        "pkScoreB" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            if (active) {
                runCatching {
                    postRoomMessageInternal(
                        roomId = roomId,
                        senderId = uid,
                        senderName = sanitizeDisplayName(profile.displayName),
                        senderRole = profile.roleEnum(),
                        text = "\u2694\uFE0F Started a Live PK Battle! Tap PK in Room Tools to support Team Red or Team Blue!",
                        giftMessage = false,
                        vipSender = profile.vipEnabled
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cheerPkTeam(roomId: String, teamA: Boolean, coins: Long, profile: UserProfile): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(coins in 10L..10_000L) { "Cheer amount invalid." }
            val roomRef = db.collection("rooms").document(roomId)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                if (!roomSnap.exists()) error("Room not found.")
                check(roomSnap.getBoolean("pkActive") == true) { "PK Battle is not active right now." }
                val userSnap = tx.get(userRef)
                val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                if (currentCoins < coins) {
                    throw InsufficientCoinsException("Need $coins coins to cheer PK.")
                }
                val scoreKey = if (teamA) "pkScoreA" else "pkScoreB"
                val curScore = (roomSnap.get(scoreKey) as? Number)?.toLong() ?: 0L
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to (currentCoins - coins),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    roomRef,
                    mapOf(
                        scoreKey to (curScore + coins).coerceAtMost(100_000_000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            runCatching {
                val side = if (teamA) "Team Red \uD83D\uDD25" else "Team Blue \u26A1"
                postRoomMessageInternal(
                    roomId = roomId,
                    senderId = uid,
                    senderName = sanitizeDisplayName(profile.displayName),
                    senderRole = profile.roleEnum(),
                    text = "cheered $side with +$coins PK power!",
                    giftMessage = true,
                    vipSender = profile.vipEnabled,
                    giftEmoji = "\u2694\uFE0F",
                    giftName = "PK Cheer",
                    giftCoins = coins
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimRoomReward(userId: String, rewardCoins: Long = 500L): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val userRef = db.collection("users").document(uid)
            val now = System.currentTimeMillis()
            val cooldownMs = 12L * 60L * 60L * 1000L
            val nextBalance = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) error("Profile not found.")
                val lastClaim = (snap.get("lastRoomRewardAtMs") as? Number)?.toLong() ?: 0L
                if (now - lastClaim < cooldownMs) {
                    val minsLeft = ((cooldownMs - (now - lastClaim)) / 60000L).coerceAtLeast(1L)
                    error("Room Reward already claimed. Next reward in ${minsLeft}m.")
                }
                val current = (snap.get("coins") as? Number)?.toLong() ?: 0L
                val updated = (current + rewardCoins).coerceAtMost(1_000_000_000L)
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to updated,
                        "lastRoomRewardAtMs" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updated
            }.await()
            Result.success(nextBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimWeeklyTurnoverReward(userId: String, turnoverCoins: Long): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val bonusCoins = when {
                turnoverCoins >= 5000L -> 1500L
                turnoverCoins >= 1000L -> 500L
                else -> 200L
            }
            val userRef = db.collection("users").document(uid)
            val now = System.currentTimeMillis()
            val cooldownMs = 7L * 24L * 60L * 60L * 1000L
            val nextBalance = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) error("Profile not found.")
                val lastClaim = (snap.get("lastWeeklyRewardAtMs") as? Number)?.toLong() ?: 0L
                if (now - lastClaim < cooldownMs) {
                    val hrsLeft = ((cooldownMs - (now - lastClaim)) / 3600000L).coerceAtLeast(1L)
                    error("Weekly Turnover Reward claimed! Next claim in ${hrsLeft}h.")
                }
                val current = (snap.get("coins") as? Number)?.toLong() ?: 0L
                val updated = (current + bonusCoins).coerceAtMost(1_000_000_000L)
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to updated,
                        "lastWeeklyRewardAtMs" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updated
            }.await()
            Result.success(nextBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchaseStoreEntryOrFrame(
        userId: String,
        costCoins: Long,
        frame: AvatarFrame? = null,
        entry: EntryEffect? = null
    ): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(costCoins >= 10L) { "Invalid store price." }
            if (frame != null) require(!frame.ownerOnly) { "Owner-exclusive frames cannot be bought in store." }
            val userRef = db.collection("users").document(uid)
            val newBalance = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) error("Profile not found.")
                val currentCoins = (snap.get("coins") as? Number)?.toLong() ?: 0L
                if (currentCoins < costCoins) {
                    throw InsufficientCoinsException("Need $costCoins coins to unlock.")
                }
                val updated = currentCoins - costCoins
                val updates = mutableMapOf<String, Any>(
                    "coins" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (entry != null) {
                    val existing = (snap.get("unlockedEntries") as? List<*>)
                        ?.mapNotNull { it as? String }
                        .orEmpty()
                    updates["unlockedEntries"] = (existing + entry.id).distinct()
                    updates["activeEntry"] = entry.id
                }
                tx.update(userRef, updates)
                updated
            }.await()
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun upsertRoomMemberDoc(roomId: String, uid: String, profile: UserProfile) {
        runCatching {
            db.collection("rooms").document(roomId)
                .collection("members").document(uid)
                .set(
                    mapOf(
                        "userId" to uid,
                        "publicId" to profile.effectivePublicId().take(24),
                        "displayName" to sanitizeDisplayName(profile.displayName),
                        "role" to profile.roleEnum().id,
                        "activeFrame" to profile.activeFrameEnum().id,
                        "activeCustomFrameId" to profile.activeCustomFrameId,
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }

    private fun normalizeMicCount(micCount: Int?, fallbackListSize: Int): Int {
        return when {
            micCount in setOf(10, 15, 20, 30) -> micCount!!
            fallbackListSize >= 30 -> 30
            fallbackListSize >= 20 -> 20
            fallbackListSize >= 15 -> 15
            fallbackListSize >= 10 -> 10
            else -> 10
        }
    }

    suspend fun sendChatMessage(
        roomId: String,
        senderName: String,
        senderRole: UserRole,
        text: String,
        vipSender: Boolean
    ): Result<Unit> {
        val path = "rooms/$roomId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(300)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            postRoomMessageInternal(
                roomId = roomId,
                senderId = uid,
                senderName = sanitizeDisplayName(senderName),
                senderRole = senderRole,
                text = cleanText,
                giftMessage = false,
                vipSender = vipSender
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendGift(
        roomId: String,
        senderName: String,
        senderRole: UserRole,
        vipSender: Boolean,
        gift: GiftItem,
        recipients: List<GiftRecipient>
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val userPath = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            val cleanSender = sanitizeDisplayName(senderName)
            val distinctRecipients = recipients
                .filter { it.displayName.isNotBlank() }
                .distinctBy { it.key }
                .take(12)
            require(distinctRecipients.isNotEmpty()) { "Select at least one user to gift." }
            val cleanNames = distinctRecipients.map { sanitizeDisplayName(it.displayName) }
            val totalCoins = (gift.coins * cleanNames.size).coerceAtLeast(gift.coins)

            val userRef = db.collection("users").document(verifiedUid)
            val newBalance = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                if (currentCoins < totalCoins) {
                    throw InsufficientCoinsException(
                        "Not enough coins for ${gift.name} x${cleanNames.size} ($totalCoins coins)."
                    )
                }
                val updated = currentCoins - totalCoins
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updated
            }.await()

            val involvedUids = (listOf(verifiedUid) + distinctRecipients.mapNotNull { it.uid.takeIf(String::isNotBlank) })
                .distinct()
                .take(20)
            runCatching {
                db.collection("gift_events").document().set(
                    mapOf(
                        "senderId" to verifiedUid,
                        "roomId" to roomId,
                        "involvedUids" to involvedUids,
                        "giftName" to gift.name.take(40),
                        "giftEmoji" to gift.emoji.take(16),
                        "totalCoins" to totalCoins.coerceIn(1L, 1_000_000_000L),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val recipientsSummary = if (cleanNames.size <= 3) {
                cleanNames.joinToString(", ")
            } else {
                "${cleanNames.take(2).joinToString(", ")} +${cleanNames.size - 2} more"
            }
            postRoomMessageInternal(
                roomId = roomId,
                senderId = verifiedUid,
                senderName = cleanSender,
                senderRole = senderRole,
                customGiftId = gift.customAssetId,
                bannerCategory = "gift",
                text = "sent ${gift.emoji} ${gift.name} to $recipientsSummary ($totalCoins coins)",
                giftMessage = true,
                vipSender = vipSender,
                giftEmoji = gift.emoji,
                giftName = gift.name,
                giftCoins = totalCoins
            )
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    suspend fun playGreedyCat(
        roomId: String,
        playerName: String,
        playerRole: UserRole,
        vipEnabled: Boolean,
        pickedTreats: List<CatTreat>,
        chipStake: Long
    ): Result<CatGameOutcome> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            require(roomId.isNotBlank()) { "Games can only be played inside a voice room." }
            val distinctTreats = pickedTreats.distinct().take(6)
            require(distinctTreats.isNotEmpty()) { "Choose at least one food item on the wheel." }
            require(chipStake in 1L..1000L) { "Wager chip must be between 1 and 1000 coins." }
            val totalStake = (chipStake * distinctTreats.size).coerceIn(1L, 10000L)

            val userRef = db.collection("users").document(verifiedUid)
            val roundRef = userRef.collection("cat_rounds").document()

            // Exact 70% Win / 30% Loss distribution requested by user
            val won = Random.nextInt(100) < 70
            val winningTreat = if (won) {
                pickWeightedWinTreat(distinctTreats)
            } else {
                val losingPool = CatTreat.entries.filter { it !in distinctTreats }
                if (losingPool.isNotEmpty()) {
                    losingPool[Random.nextInt(losingPool.size)]
                } else {
                    CatTreat.APPLE
                }
            }
            val payoutCoins = if (won) {
                (chipStake * winningTreat.multiplier).coerceIn(0L, 100_000L)
            } else {
                0L
            }

            val newBalance = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                if (currentCoins < totalStake) {
                    throw InsufficientCoinsException("Not enough coins for a $totalStake coin bet.")
                }
                val updatedCoins = (currentCoins - totalStake + payoutCoins).coerceIn(0L, 1_000_000_000L)
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to updatedCoins,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    roundRef,
                    mapOf(
                        "userId" to verifiedUid,
                        "pickedTreat" to distinctTreats.joinToString(",") { it.id },
                        "winningTreat" to winningTreat.id,
                        "stakeCoins" to totalStake,
                        "payoutCoins" to payoutCoins,
                        "won" to won,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedCoins
            }.await()

            if (won) {
                runCatching {
                    postRoomMessageInternal(
                        roomId = roomId,
                        senderId = verifiedUid,
                        senderName = sanitizeDisplayName(playerName),
                        senderRole = playerRole,
                        bannerCategory = "game_win",
                        text = "won +$payoutCoins coins in Greedy Cat (${winningTreat.emoji} ${winningTreat.label} x${winningTreat.multiplier})!",
                        giftMessage = true,
                        vipSender = vipEnabled,
                        giftEmoji = winningTreat.emoji,
                        giftName = "Greedy Cat Win",
                        giftCoins = payoutCoins
                    )
                }
            }

            Result.success(
                CatGameOutcome(
                    pickedTreats = distinctTreats,
                    winningTreat = winningTreat,
                    chipStake = chipStake,
                    stakeCoins = totalStake,
                    payoutCoins = payoutCoins,
                    won = won,
                    newBalance = newBalance
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun pickWeightedWinTreat(selected: List<CatTreat>): CatTreat {
        if (selected.size == 1) return selected.first()
        val weights = selected.map { (90 / it.multiplier).coerceAtLeast(1) }
        val total = weights.sum()
        var roll = Random.nextInt(total)
        for (i in selected.indices) {
            roll -= weights[i]
            if (roll < 0) return selected[i]
        }
        return selected.last()
    }

    suspend fun playRoomBettingGame(
        roomId: String,
        playerName: String,
        playerRole: UserRole,
        vipEnabled: Boolean,
        game: PartyGame,
        choiceLabel: String,
        stakeCoins: Long,
        diceOption: DiceBetOption? = null,
        wheelOption: WheelBetOption? = null
    ): Result<RoomGameOutcome> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/game_rounds"
        return try {
            val verifiedUid = requireUserId()
            require(roomId.isNotBlank()) { "Games can only be played inside a voice room." }
            require(stakeCoins in 1L..1000L) { "Bet must be between 1 and 1000 coins." }

            val resultLabel: String
            val payoutCoins: Long
            val outcomeType: String

            when (game) {
                PartyGame.LUCKY_DICE -> {
                    val opt = diceOption ?: DiceBetOption.LOW
                    val rolled = Random.nextInt(1, 7)
                    val isWin = rolled in opt.winningRolls
                    val isNearMiss = !isWin && opt.winningRolls.any { kotlin.math.abs(it - rolled) == 1 } && Random.nextInt(100) < 60
                    payoutCoins = when {
                        isWin -> (stakeCoins * opt.multiplier).roundToLong().coerceAtMost(10000L)
                        isNearMiss -> (stakeCoins * 0.5).roundToLong().coerceAtLeast(1L)
                        else -> 0L
                    }
                    outcomeType = when {
                        isWin -> "win"
                        isNearMiss -> "partial"
                        else -> "loss"
                    }
                    resultLabel = "Rolled \uD83C\uDFB2 $rolled"
                }
                PartyGame.TREASURE_SPIN -> {
                    val opt = wheelOption ?: WheelBetOption.COIN
                    val roll = Random.nextInt(100)
                    // 32% hit chosen prize, 28% partial 0.5x return, 40% miss
                    val landed = when {
                        roll < 32 -> opt
                        roll < 60 -> null // partial comfort prize
                        else -> WheelBetOption.entries.first { it != opt }
                    }
                    when {
                        landed == opt -> {
                            payoutCoins = (stakeCoins * opt.multiplier).roundToLong().coerceAtMost(10000L)
                            outcomeType = "win"
                            resultLabel = "Landed ${opt.emoji} ${opt.label}!"
                        }
                        landed == null -> {
                            payoutCoins = (stakeCoins * 0.5).roundToLong().coerceAtLeast(1L)
                            outcomeType = "partial"
                            resultLabel = "Silver Dust (50% Cashback)"
                        }
                        else -> {
                            payoutCoins = 0L
                            outcomeType = "loss"
                            resultLabel = "Wheel stopped on ${landed.emoji} ${landed.label}"
                        }
                    }
                }
                PartyGame.GREEDY_CAT -> {
                    error("Use playGreedyCat for Greedy Cat rounds.")
                }
            }

            val userRef = db.collection("users").document(verifiedUid)
            val roundRef = userRef.collection("game_rounds").document()
            val newBalance = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val currentCoins = (userSnap.get("coins") as? Number)?.toLong() ?: 0L
                if (currentCoins < stakeCoins) {
                    throw InsufficientCoinsException("Not enough coins for a $stakeCoins coin bet.")
                }
                val updated = (currentCoins - stakeCoins + payoutCoins).coerceIn(0L, 1_000_000_000L)
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    roundRef,
                    mapOf(
                        "userId" to verifiedUid,
                        "gameId" to game.id,
                        "choiceLabel" to choiceLabel.take(40),
                        "resultLabel" to resultLabel.take(60),
                        "stakeCoins" to stakeCoins,
                        "payoutCoins" to payoutCoins,
                        "outcomeType" to outcomeType,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                updated
            }.await()

            if (outcomeType == "win") {
                runCatching {
                    postRoomMessageInternal(
                        roomId = roomId,
                        senderId = verifiedUid,
                        senderName = sanitizeDisplayName(playerName),
                        senderRole = playerRole,
                        bannerCategory = "game_win",
                        text = "won +$payoutCoins coins in ${game.title} ($resultLabel)!",
                        giftMessage = true,
                        vipSender = vipEnabled,
                        giftEmoji = game.emoji,
                        giftName = game.title,
                        giftCoins = payoutCoins
                    )
                }
            }

            Result.success(
                RoomGameOutcome(
                    game = game,
                    choiceLabel = choiceLabel,
                    resultLabel = resultLabel,
                    stakeCoins = stakeCoins,
                    payoutCoins = payoutCoins,
                    netCoins = payoutCoins - stakeCoins,
                    outcomeType = outcomeType,
                    newBalance = newBalance
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun postRoomMessageInternal(
        roomId: String,
        senderId: String,
        senderName: String,
        senderRole: UserRole,
        text: String,
        giftMessage: Boolean,
        vipSender: Boolean,
        entryEffect: String = "",
        customEntryId: String = "",
        customGiftId: String = "",
        bannerCategory: String = "",
        giftEmoji: String = "",
        giftName: String = "",
        giftCoins: Long = 0L
    ) {
        val msgRef = db.collection("rooms").document(roomId).collection("messages").document()
        val payload = mapOf(
            "roomId" to roomId,
            "roomVisibility" to "public",
            "senderId" to senderId,
            "senderName" to senderName,
            "senderRole" to senderRole.id,
            "entryEffect" to entryEffect,
            "customEntryId" to customEntryId,
            "customGiftId" to customGiftId,
            "bannerCategory" to bannerCategory,
            "text" to text.take(300),
            "giftMessage" to giftMessage,
            "vipSender" to vipSender,
            "giftEmoji" to giftEmoji.take(16),
            "giftName" to giftName.take(40),
            "giftCoins" to giftCoins.coerceIn(0L, 1_000_000_000L),
            "createdAt" to FieldValue.serverTimestamp()
        )
        msgRef.set(payload).await()
    }

    private fun readStringList(raw: Any?, size: Int): MutableList<String> {
        val list = (raw as? List<*>)?.map { (it as? String).orEmpty() }.orEmpty()
        return MutableList(size) { idx -> list.getOrNull(idx).orEmpty() }
    }

    private fun sanitizeDisplayName(raw: String): String {
        val trimmed = raw.trim().take(30)
        return trimmed.ifEmpty { "Guest" }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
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
}
