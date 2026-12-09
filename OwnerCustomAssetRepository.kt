package com.example.data

import android.content.Context
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class OwnerCustomAssetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireOwner(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Sign in required.")
        check(user.email?.equals(ADMIN_EMAIL, ignoreCase = true) == true && user.isEmailVerified) {
            "Only the authorized Owner account can manage custom assets and Unique IDs."
        }
        return user.uid
    }

    fun observeCustomFrames(): Flow<List<CustomFrameAsset>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("custom_frames")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomFrameAsset::class.java)
                        .sortedByDescending { it.updatedAtMs }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeCustomGifts(): Flow<List<CustomGiftAsset>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("custom_gifts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomGiftAsset::class.java)
                        .sortedBy { it.coinPrice }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeCustomEntries(): Flow<List<CustomEntryAsset>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("custom_entries")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomEntryAsset::class.java)
                        .sortedByDescending { it.updatedAtMs }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeUniqueIds(): Flow<List<UniqueIdRecord>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("unique_ids")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UniqueIdRecord::class.java)
                        .sortedByDescending { it.updatedAtMs }
                }
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveCustomFrame(
        media: PreparedCustomMedia,
        existingId: String? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = try {
        requireOwner()
        val id = existingId?.takeIf { it.startsWith("custom_") }
            ?: "custom_frame_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        onProgress(0.15f)
        val (inlineBase64, chunks) = CustomAssetMediaManager.encodePayload(media.bytes)
        val docRef = db.collection("custom_frames").document(id)
        deleteChunks(docRef)
        onProgress(0.35f)
        writeChunks(docRef, chunks) { frac -> onProgress(0.35f + frac * 0.45f) }
        val now = System.currentTimeMillis()
        docRef.set(
            mapOf(
                "id" to id,
                "mimeType" to media.mimeType,
                "sourceFormat" to media.sourceFormat,
                "width" to media.width,
                "height" to media.height,
                "fileSizeBytes" to media.fileSizeBytes,
                "chunkCount" to chunks.size,
                "inlineBase64" to inlineBase64,
                "enabled" to true,
                "createdAtMs" to now,
                "updatedAtMs" to now
            )
        ).await()
        onProgress(1f)
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteCustomFrame(frameId: String): Result<Unit> = try {
        requireOwner()
        val docRef = db.collection("custom_frames").document(frameId)
        deleteChunks(docRef)
        docRef.delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun provideCustomFrameToUser(targetUserId: String, customFrameId: String): Result<Unit> = try {
        requireOwner()
        val docRef = db.collection("users").document(targetUserId)
        val snap = docRef.get().await()
        if (!snap.exists()) error("Target user not found.")
        val unlocked = (snap.get("unlockedCustomFrames") as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()
        val nextUnlocked = (unlocked + customFrameId).distinct().take(64)
        docRef.update(
            mapOf(
                "unlockedCustomFrames" to nextUnlocked,
                "activeFrame" to AvatarFrame.NONE.id,
                "activeCustomFrameId" to customFrameId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        syncDirectory(targetUserId, docRef.get().await())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun provideCustomFrameToAllUsers(customFrameId: String): Result<Int> = try {
        requireOwner()
        val allSnap = db.collection("users").get().await()
        var count = 0
        for (doc in allSnap.documents) {
            val unlocked = (doc.get("unlockedCustomFrames") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val nextUnlocked = (unlocked + customFrameId).distinct().take(64)
            doc.reference.update(
                mapOf(
                    "unlockedCustomFrames" to nextUnlocked,
                    "activeFrame" to AvatarFrame.NONE.id,
                    "activeCustomFrameId" to customFrameId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncDirectory(doc.id, doc.reference.get().await())
            count++
        }
        Result.success(count)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveCustomGift(
        name: String,
        coinPrice: Long,
        emoji: String,
        enabled: Boolean,
        media: PreparedCustomMedia?,
        existingAsset: CustomGiftAsset? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = try {
        requireOwner()
        val cleanName = name.trim().take(40)
        require(cleanName.isNotEmpty()) { "Gift name is required." }
        require(coinPrice in 1L..1_000_000_000L) { "Gift price must be at least 1 coin." }

        val id = existingAsset?.id?.takeIf { it.startsWith("custom_") }
            ?: "custom_gift_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val docRef = db.collection("custom_gifts").document(id)
        val now = System.currentTimeMillis()

        val finalMime: String
        val finalFormat: String
        val finalW: Int
        val finalH: Int
        val finalBytesSize: Long
        val finalInline: String
        val finalChunkCount: Int

        if (media != null) {
            onProgress(0.2f)
            val (inlineB64, chunks) = CustomAssetMediaManager.encodePayload(media.bytes)
            deleteChunks(docRef)
            writeChunks(docRef, chunks) { frac -> onProgress(0.3f + frac * 0.55f) }
            finalMime = media.mimeType
            finalFormat = media.sourceFormat
            finalW = media.width
            finalH = media.height
            finalBytesSize = media.fileSizeBytes
            finalInline = inlineB64
            finalChunkCount = chunks.size
        } else {
            val prev = existingAsset ?: error("Please pick a gift image or animation.")
            finalMime = prev.mimeType
            finalFormat = prev.sourceFormat
            finalW = prev.width
            finalH = prev.height
            finalBytesSize = prev.fileSizeBytes
            finalInline = prev.inlineBase64
            finalChunkCount = prev.chunkCount
        }

        docRef.set(
            mapOf(
                "id" to id,
                "name" to cleanName,
                "coinPrice" to coinPrice,
                "emoji" to emoji.ifBlank { "\uD83C\uDF81" }.take(8),
                "mimeType" to finalMime,
                "sourceFormat" to finalFormat,
                "width" to finalW,
                "height" to finalH,
                "fileSizeBytes" to finalBytesSize,
                "chunkCount" to finalChunkCount,
                "inlineBase64" to finalInline,
                "enabled" to enabled,
                "createdAtMs" to (existingAsset?.createdAtMs ?: now),
                "updatedAtMs" to now
            )
        ).await()
        onProgress(1f)
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleCustomGiftEnabled(asset: CustomGiftAsset, enabled: Boolean): Result<Unit> = try {
        requireOwner()
        db.collection("custom_gifts").document(asset.id).update(
            mapOf(
                "enabled" to enabled,
                "updatedAtMs" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteCustomGift(giftId: String): Result<Unit> = try {
        requireOwner()
        val docRef = db.collection("custom_gifts").document(giftId)
        deleteChunks(docRef)
        docRef.delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveCustomEntry(
        name: String,
        enabled: Boolean,
        media: PreparedCustomMedia?,
        existingAsset: CustomEntryAsset? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = try {
        requireOwner()
        val cleanName = name.trim().take(40)
        require(cleanName.isNotEmpty()) { "Entry name is required." }

        val id = existingAsset?.id?.takeIf { it.startsWith("custom_") }
            ?: "custom_entry_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val docRef = db.collection("custom_entries").document(id)
        val now = System.currentTimeMillis()

        val finalMime: String
        val finalFormat: String
        val finalW: Int
        val finalH: Int
        val finalBytesSize: Long
        val finalInline: String
        val finalChunkCount: Int

        if (media != null) {
            onProgress(0.2f)
            val (inlineB64, chunks) = CustomAssetMediaManager.encodePayload(media.bytes)
            deleteChunks(docRef)
            writeChunks(docRef, chunks) { frac -> onProgress(0.3f + frac * 0.55f) }
            finalMime = media.mimeType
            finalFormat = media.sourceFormat
            finalW = media.width
            finalH = media.height
            finalBytesSize = media.fileSizeBytes
            finalInline = inlineB64
            finalChunkCount = chunks.size
        } else {
            val prev = existingAsset ?: error("Please pick an entry animation or image.")
            finalMime = prev.mimeType
            finalFormat = prev.sourceFormat
            finalW = prev.width
            finalH = prev.height
            finalBytesSize = prev.fileSizeBytes
            finalInline = prev.inlineBase64
            finalChunkCount = prev.chunkCount
        }

        docRef.set(
            mapOf(
                "id" to id,
                "name" to cleanName,
                "mimeType" to finalMime,
                "sourceFormat" to finalFormat,
                "width" to finalW,
                "height" to finalH,
                "fileSizeBytes" to finalBytesSize,
                "chunkCount" to finalChunkCount,
                "inlineBase64" to finalInline,
                "enabled" to enabled,
                "createdAtMs" to (existingAsset?.createdAtMs ?: now),
                "updatedAtMs" to now
            )
        ).await()
        onProgress(1f)
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleCustomEntryEnabled(asset: CustomEntryAsset, enabled: Boolean): Result<Unit> = try {
        requireOwner()
        db.collection("custom_entries").document(asset.id).update(
            mapOf(
                "enabled" to enabled,
                "updatedAtMs" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteCustomEntry(entryId: String): Result<Unit> = try {
        requireOwner()
        val docRef = db.collection("custom_entries").document(entryId)
        deleteChunks(docRef)
        docRef.delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun assignCustomEntryToUser(targetUserId: String, customEntryId: String): Result<Unit> = try {
        requireOwner()
        val userRef = db.collection("users").document(targetUserId)
        val snap = userRef.get().await()
        if (!snap.exists()) error("Target user not found.")
        userRef.update(
            mapOf(
                "assignedCustomEntryId" to customEntryId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        syncDirectory(targetUserId, userRef.get().await())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun assignUniqueId(
        targetUserId: String,
        rawId: String,
        idType: UniqueIdType
    ): Result<String> = try {
        requireOwner()
        val normalized = UniqueIdValidator.normalize(rawId, idType)
        val err = UniqueIdValidator.validationMessage(normalized, idType)
        if (err != null) error(err)

        val userRef = db.collection("users").document(targetUserId)
        val newUniqueRef = db.collection("unique_ids").document(normalized)
        val existingUniqueForUserSnap = db.collection("unique_ids")
            .whereEqualTo("assignedUid", targetUserId)
            .get()
            .await()

        db.runTransaction { tx ->
            val userSnap = tx.get(userRef)
            if (!userSnap.exists()) error("Target user not found.")
            val takenSnap = tx.get(newUniqueRef)
            if (takenSnap.exists()) {
                val ownerUid = takenSnap.getString("assignedUid").orEmpty()
                if (ownerUid != targetUserId) {
                    error("Unique ID \"$normalized\" is already assigned to another user.")
                }
            }
            for (oldDoc in existingUniqueForUserSnap.documents) {
                if (oldDoc.id != normalized) {
                    tx.delete(oldDoc.reference)
                }
            }
            val displayName = userSnap.getString("displayName").orEmpty().ifBlank { "Member" }
            tx.set(
                newUniqueRef,
                mapOf(
                    "uniqueId" to normalized,
                    "idType" to idType.id,
                    "assignedUid" to targetUserId,
                    "assignedName" to displayName,
                    "updatedAtMs" to System.currentTimeMillis()
                )
            )
            tx.update(
                userRef,
                mapOf(
                    "publicId" to normalized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        syncDirectory(targetUserId, userRef.get().await())
        Result.success(normalized)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun removeUniqueId(record: UniqueIdRecord): Result<Unit> = try {
        requireOwner()
        val userRef = db.collection("users").document(record.assignedUid)
        val uniqueRef = db.collection("unique_ids").document(record.uniqueId)
        db.runTransaction { tx ->
            val userSnap = tx.get(userRef)
            tx.delete(uniqueRef)
            if (userSnap.exists()) {
                val restoredId = if (userSnap.getString("role") == UserRole.OWNER.id) {
                    OWNER_PUBLIC_ID
                } else {
                    generateNumericPublicId(record.assignedUid)
                }
                tx.update(
                    userRef,
                    mapOf(
                        "publicId" to restoredId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }.await()
        val refreshed = userRef.get().await()
        if (refreshed.exists()) syncDirectory(record.assignedUid, refreshed)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun resolveAssetToCacheFile(
        context: Context,
        collection: String,
        assetId: String,
        updatedAtMs: Long,
        mimeType: String,
        inlineBase64: String,
        chunkCount: Int
    ): File? = withContext(Dispatchers.IO) {
        if (assetId.isBlank()) return@withContext null
        val target = CustomAssetMediaManager.cacheFileForAsset(context, assetId, updatedAtMs, mimeType)
        if (target.exists() && target.length() > 0L) return@withContext target

        val b64 = if (chunkCount <= 0 && inlineBase64.isNotBlank()) {
            inlineBase64
        } else {
            val chunkSnap = runCatching {
                db.collection(collection).document(assetId).collection("chunks").get().await()
            }.getOrNull() ?: return@withContext null
            val sorted = chunkSnap.documents
                .sortedBy { (it.get("index") as? Number)?.toInt() ?: it.id.toIntOrNull() ?: 0 }
            buildString {
                for (doc in sorted) {
                    append(doc.getString("data").orEmpty())
                }
            }
        }
        if (b64.isBlank()) return@withContext null
        val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: return@withContext null
        target.writeBytes(bytes)
        target
    }

    private suspend fun writeChunks(
        docRef: DocumentReference,
        chunks: List<String>,
        onProgress: (Float) -> Unit
    ) {
        if (chunks.isEmpty()) return
        for (i in chunks.indices) {
            docRef.collection("chunks").document(i.toString())
                .set(mapOf("index" to i, "data" to chunks[i]))
                .await()
            onProgress((i + 1).toFloat() / chunks.size.toFloat())
        }
    }

    private suspend fun deleteChunks(docRef: DocumentReference) {
        val snap = runCatching { docRef.collection("chunks").get().await() }.getOrNull() ?: return
        for (doc in snap.documents) {
            runCatching { doc.reference.delete().await() }
        }
    }

    private suspend fun syncDirectory(userId: String, snap: com.google.firebase.firestore.DocumentSnapshot) {
        if (!snap.exists()) return
        val dirPayload = mapOf(
            "userId" to userId,
            "publicId" to snap.getString("publicId").orEmpty().ifBlank { generateNumericPublicId(userId) }.take(24),
            "displayName" to snap.getString("displayName").orEmpty().ifBlank { "Guest" }.take(30),
            "role" to UserRole.fromRaw(snap.getString("role")).id,
            "activeFrame" to AvatarFrame.fromRaw(snap.getString("activeFrame")).id,
            "activeCustomFrameId" to snap.getString("activeCustomFrameId").orEmpty(),
            "activeEntry" to EntryEffect.fromRawOrDefault(snap.getString("activeEntry"), userId).id,
            "assignedCustomEntryId" to snap.getString("assignedCustomEntryId").orEmpty(),
            "vipEnabled" to (snap.getBoolean("vipEnabled") ?: true),
            "banned" to (snap.getBoolean("banned") == true),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            db.collection("directory").document(userId).set(dirPayload).await()
        }
    }
}
