package com.example.data

import android.util.Base64
import com.example.media.MediaUtils
import com.example.security.CryptoManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class NexoRepository(
    private val db: FirebaseFirestore,
    private val cryptoManager: CryptoManager
) {
    private val auth = Firebase.auth

    init {
        // Maximize offline cache for smooth messaging even on very slow or flaky internet.
        runCatching {
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(50L * 1024L * 1024L)
                        .build()
                )
                .build()
            db.firestoreSettings = settings
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de usar Firestore.")

    // --- Profile & Directory ---

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuario no autenticado."))
        val user = auth.currentUser!!
        val userPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val publicKey = cryptoManager.getPublicKeyBase64(uid)

            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val friendCode = existing?.friendCode?.takeIf { NexoIds.isValidFriendCode(it) }
                    ?: NexoIds.generateFriendCode(uid)
                val updateMap = mapOf(
                    "publicKeyB64" to publicKey,
                    "onlineStatus" to "online",
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.update(updateMap).await()
                upsertDirectoryEntry(
                    userId = uid,
                    friendCode = friendCode,
                    displayName = existing?.displayName?.ifBlank { user.displayName ?: "Usuario Nexo" } ?: "Usuario Nexo",
                    bio = existing?.bio ?: "",
                    avatarBase64 = existing?.avatarBase64 ?: "",
                    avatarColorHex = existing?.avatarColorHex ?: "#00E5C3",
                    photoUrl = existing?.photoUrl ?: (user.photoUrl?.toString() ?: ""),
                    publicKeyB64 = publicKey,
                    onlineStatus = "online"
                )
                val refreshed = userRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid, friendCode = friendCode)
                Result.success(refreshed)
            } else {
                val friendCode = NexoIds.generateFriendCode(uid)
                val displayName = (user.displayName ?: user.email?.substringBefore("@") ?: "Usuario Nexo")
                    .trim().take(50).ifBlank { "Usuario Nexo" }
                val photoUrl = user.photoUrl?.toString()?.take(500) ?: ""
                val email = user.email?.take(120) ?: ""

                val payload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "bio" to "Disponible en Nexo · Cifrado E2EE",
                    "friendCode" to friendCode,
                    "avatarColorHex" to "#00E5C3",
                    "photoUrl" to photoUrl,
                    "publicKeyB64" to publicKey,
                    "onlineStatus" to "online",
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "accentTheme" to "cyan",
                    "bubbleStyle" to "modern",
                    "notificationSound" to "default",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                userRef.set(payload).await()
                upsertDirectoryEntry(
                    userId = uid,
                    friendCode = friendCode,
                    displayName = displayName,
                    bio = "Disponible en Nexo · Cifrado E2EE",
                    avatarBase64 = "",
                    avatarColorHex = "#00E5C3",
                    photoUrl = photoUrl,
                    publicKeyB64 = publicKey,
                    onlineStatus = "online"
                )
                val created = userRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid, displayName = displayName, friendCode = friendCode, email = email)
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    private suspend fun upsertDirectoryEntry(
        userId: String,
        friendCode: String,
        displayName: String,
        bio: String,
        avatarBase64: String,
        avatarColorHex: String,
        photoUrl: String,
        publicKeyB64: String,
        onlineStatus: String
    ) {
        val dirRef = db.collection("directory").document(friendCode)
        val snap = dirRef.get().await()
        if (snap.exists()) {
            val updates = mapOf(
                "displayName" to displayName.take(50).ifBlank { "Usuario Nexo" },
                "bio" to bio.take(160),
                "avatarBase64" to avatarBase64.take(120000),
                "avatarColorHex" to avatarColorHex.take(12),
                "photoUrl" to photoUrl.take(500),
                "publicKeyB64" to publicKeyB64.take(250),
                "onlineStatus" to onlineStatus,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            dirRef.update(updates).await()
        } else {
            val payload = mapOf(
                "userId" to userId,
                "friendCode" to friendCode,
                "displayName" to displayName.take(50).ifBlank { "Usuario Nexo" },
                "bio" to bio.take(160),
                "avatarBase64" to avatarBase64.take(120000),
                "avatarColorHex" to avatarColorHex.take(12),
                "photoUrl" to photoUrl.take(500),
                "publicKeyB64" to publicKeyB64.take(250),
                "onlineStatus" to onlineStatus,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            dirRef.set(payload).await()
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeDirectoryByCode(friendCode: String): Flow<DirectoryEntry?> = flow {
        if (!NexoIds.isValidFriendCode(friendCode)) {
            emit(null)
            return@flow
        }
        val path = "directory/$friendCode"
        val uid = auth.currentUser?.uid ?: return@flow
        emitAll(
            db.collection("directory").document(friendCode)
                .snapshots()
                .map { snap -> snap.toObject(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    emit(null)
                }
        )
    }

    suspend fun updateProfile(
        current: UserProfile,
        displayName: String,
        bio: String,
        avatarBase64: String,
        avatarColorHex: String
    ): Result<Unit> {
        var path = "users/${current.userId}"
        return try {
            val uid = requireUserId()
            check(uid == current.userId) { "La sesión cambió." }
            val cleanName = displayName.trim().take(50)
            require(cleanName.isNotEmpty()) { "El nombre no puede estar vacío." }
            val cleanBio = bio.trim().take(160)
            val cleanColor = avatarColorHex.take(12).ifBlank { "#00E5C3" }
            val cleanAvatar = avatarBase64.take(120000)

            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "avatarBase64" to cleanAvatar,
                    "avatarColorHex" to cleanColor,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (NexoIds.isValidFriendCode(current.friendCode)) {
                upsertDirectoryEntry(
                    userId = uid,
                    friendCode = current.friendCode,
                    displayName = cleanName,
                    bio = cleanBio,
                    avatarBase64 = cleanAvatar,
                    avatarColorHex = cleanColor,
                    photoUrl = current.photoUrl,
                    publicKeyB64 = current.publicKeyB64.ifBlank { cryptoManager.getPublicKeyBase64(uid) },
                    onlineStatus = "online"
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

    suspend fun setOnlineStatus(profile: UserProfile?, online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val status = if (online) "online" else "offline"
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "onlineStatus" to status,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val code = profile?.friendCode
            if (!code.isNullOrBlank() && NexoIds.isValidFriendCode(code)) {
                db.collection("directory").document(code).update(
                    mapOf(
                        "onlineStatus" to status,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Friend Search & Requests ---

    suspend fun findUserByFriendCode(rawCode: String): Result<DirectoryEntry?> {
        val code = NexoIds.normalizeFriendCode(rawCode)
        if (!NexoIds.isValidFriendCode(code)) {
            return Result.failure(IllegalArgumentException("Formato inválido. Usa el formato NX-XXXXXX."))
        }
        val path = "directory/$code"
        return try {
            requireUserId()
            val snap = db.collection("directory").document(code).get().await()
            val entry = snap.toObject(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> = flow {
        val path = "friendRequests"
        emitAll(
            db.collection("friendRequests")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun sendFriendRequest(myProfile: UserProfile, target: DirectoryEntry): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        if (target.userId == uid) {
            return Result.failure(IllegalArgumentException("No puedes enviarte una solicitud a ti mismo."))
        }
        val reqId = NexoIds.deterministicPairId(uid, target.userId)
        val path = "friendRequests/$reqId"
        return try {
            val reqRef = db.collection("friendRequests").document(reqId)
            val existing = reqRef.get().await()
            val myPubKey = myProfile.publicKeyB64.ifBlank { cryptoManager.getPublicKeyBase64(uid) }

            if (existing.exists()) {
                val model = existing.toObject(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                when {
                    model?.status == "accepted" ->
                        return Result.failure(IllegalStateException("Ya son amigos."))
                    model?.status == "pending" ->
                        return Result.failure(IllegalStateException("Ya existe una solicitud pendiente."))
                    model?.status == "declined" && model.fromUid == uid -> {
                        reqRef.update(
                            mapOf(
                                "status" to "pending",
                                "fromName" to myProfile.displayName.take(50).ifBlank { "Usuario" },
                                "fromAvatarB64" to myProfile.avatarBase64.take(120000),
                                "fromAvatarColor" to myProfile.avatarColorHex.take(12),
                                "fromPhotoUrl" to myProfile.photoUrl.take(500),
                                "fromPublicKeyB64" to myPubKey.take(250),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        return Result.success(Unit)
                    }
                    else -> {
                        // Delete old declined request from the other side and recreate
                        reqRef.delete().await()
                    }
                }
            }

            val payload = mapOf(
                "fromUid" to uid,
                "toUid" to target.userId,
                "participantUids" to NexoIds.sortedPair(uid, target.userId),
                "fromName" to myProfile.displayName.take(50).ifBlank { "Usuario" },
                "fromCode" to myProfile.friendCode,
                "fromAvatarB64" to myProfile.avatarBase64.take(120000),
                "fromAvatarColor" to myProfile.avatarColorHex.take(12),
                "fromPhotoUrl" to myProfile.photoUrl.take(500),
                "fromPublicKeyB64" to myPubKey.take(250),
                "toName" to target.displayName.take(50).ifBlank { "Usuario" },
                "toCode" to target.friendCode,
                "toAvatarB64" to target.avatarBase64.take(120000),
                "toAvatarColor" to target.avatarColorHex.take(12),
                "toPhotoUrl" to target.photoUrl.take(500),
                "toPublicKeyB64" to target.publicKeyB64.take(250),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            reqRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(request: FriendRequest, myProfile: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        val reqPath = "friendRequests/${request.id}"
        return try {
            val myPubKey = myProfile.publicKeyB64.ifBlank { cryptoManager.getPublicKeyBase64(uid) }
            db.collection("friendRequests").document(request.id).update(
                mapOf(
                    "status" to "accepted",
                    "toName" to myProfile.displayName.take(50).ifBlank { "Usuario" },
                    "toAvatarB64" to myProfile.avatarBase64.take(120000),
                    "toAvatarColor" to myProfile.avatarColorHex.take(12),
                    "toPhotoUrl" to myProfile.photoUrl.take(500),
                    "toPublicKeyB64" to myPubKey.take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val chatId = ensureChatRoom(
                myProfile = myProfile,
                peerUid = request.fromUid,
                peerName = request.fromName,
                peerCode = request.fromCode,
                peerColor = request.fromAvatarColor,
                peerPhoto = request.fromPhotoUrl,
                peerPubKey = request.fromPublicKeyB64
            ).getOrThrow()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }

    suspend fun declineFriendRequest(requestId: String): Result<Unit> {
        val path = "friendRequests/$requestId"
        return try {
            requireUserId()
            db.collection("friendRequests").document(requestId).update(
                mapOf(
                    "status" to "declined",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFriendRequest(requestId: String): Result<Unit> {
        val path = "friendRequests/$requestId"
        return try {
            requireUserId()
            db.collection("friendRequests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Chats & Messages ---

    fun observeChats(userId: String): Flow<List<ChatRoom>> = flow {
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun ensureChatRoom(
        myProfile: UserProfile,
        peerUid: String,
        peerName: String,
        peerCode: String,
        peerColor: String,
        peerPhoto: String,
        peerPubKey: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        val pair = NexoIds.sortedPair(uid, peerUid)
        val chatId = "${pair[0]}_${pair[1]}"
        val path = "chats/$chatId"
        return try {
            val chatRef = db.collection("chats").document(chatId)
            val snap = chatRef.get().await()
            val myPubKey = myProfile.publicKeyB64.ifBlank { cryptoManager.getPublicKeyBase64(uid) }
            if (snap.exists()) {
                val updates = if (pair[0] == uid) {
                    mapOf(
                        "nameA" to myProfile.displayName.take(50),
                        "colorA" to myProfile.avatarColorHex.take(12),
                        "photoA" to myProfile.photoUrl.take(500),
                        "pubKeyA" to myPubKey.take(250),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "nameB" to myProfile.displayName.take(50),
                        "colorB" to myProfile.avatarColorHex.take(12),
                        "photoB" to myProfile.photoUrl.take(500),
                        "pubKeyB" to myPubKey.take(250),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                chatRef.update(updates).await()
                return Result.success(chatId)
            }

            val iAmA = pair[0] == uid
            val payload = mapOf(
                "participantUids" to pair,
                "memberA" to pair[0],
                "memberB" to pair[1],
                "nameA" to (if (iAmA) myProfile.displayName else peerName).take(50).ifBlank { "Usuario" },
                "nameB" to (if (iAmA) peerName else myProfile.displayName).take(50).ifBlank { "Usuario" },
                "codeA" to if (iAmA) myProfile.friendCode else peerCode,
                "codeB" to if (iAmA) peerCode else myProfile.friendCode,
                "colorA" to (if (iAmA) myProfile.avatarColorHex else peerColor).take(12),
                "colorB" to (if (iAmA) peerColor else myProfile.avatarColorHex).take(12),
                "photoA" to (if (iAmA) myProfile.photoUrl else peerPhoto).take(500),
                "photoB" to (if (iAmA) peerPhoto else myProfile.photoUrl).take(500),
                "pubKeyA" to (if (iAmA) myPubKey else peerPubKey).take(250),
                "pubKeyB" to (if (iAmA) peerPubKey else myPubKey).take(250),
                "lastMessageType" to "empty",
                "lastMessageStatus" to "sent",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCountA" to 0L,
                "unreadCountB" to 0L,
                "typingA" to false,
                "typingB" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            chatRef.set(payload).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun sendTextMessage(room: ChatRoom, text: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.success(Unit)

        val messageId = UUID.randomUUID().toString()
        val path = "chats/${room.id}/messages/$messageId"
        return try {
            val peerPub = room.peerPublicKey(uid)
            val encrypted = cryptoManager.encryptText(trimmed.take(8000), uid, room.id, peerPub)
            val previewEncrypted = cryptoManager.encryptText(trimmed.take(120), uid, room.id, peerPub)

            val msgPayload = mapOf(
                "participantUids" to room.participantUids,
                "senderId" to uid,
                "msgType" to "text",
                "cipherText" to encrypted.cipherTextB64,
                "iv" to encrypted.ivB64,
                "encryptedFlag" to true,
                "deliveryStatus" to "sent",
                "deletedForAll" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("chats").document(room.id)
                .collection("messages").document(messageId)
                .set(msgPayload).await()

            updateChatAfterSend(room, uid, previewEncrypted.cipherTextB64, previewEncrypted.ivB64, "text")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMediaMessage(
        room: ChatRoom,
        msgType: String,
        mediaName: String,
        mediaMime: String,
        rawBytes: ByteArray,
        durationMs: Long = 0L,
        caption: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        if (rawBytes.size > MediaUtils.MAX_FILE_BYTES) {
            return Result.failure(IllegalArgumentException("Archivo demasiado grande (máximo ${MediaUtils.formatBytes(MediaUtils.MAX_FILE_BYTES.toLong())})."))
        }

        val messageId = UUID.randomUUID().toString()
        val path = "chats/${room.id}/messages/$messageId"
        return try {
            val peerPub = room.peerPublicKey(uid)
            val captionToSave = caption.ifBlank {
                when (msgType) {
                    "image" -> "📷 Imagen"
                    "voice" -> "🎤 Nota de voz"
                    else -> "📎 $mediaName"
                }
            }
            val encCaption = cryptoManager.encryptText(captionToSave.take(200), uid, room.id, peerPub)

            val payload = mutableMapOf<String, Any>(
                "participantUids" to room.participantUids,
                "senderId" to uid,
                "msgType" to msgType,
                "cipherText" to encCaption.cipherTextB64,
                "iv" to encCaption.ivB64,
                "encryptedFlag" to true,
                "mediaName" to mediaName.take(150),
                "mediaMime" to mediaMime.take(96),
                "mediaSize" to rawBytes.size.toLong(),
                "mediaDurationMs" to durationMs.coerceIn(0L, 600_000L),
                "deliveryStatus" to "sent",
                "deletedForAll" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (rawBytes.size <= MediaUtils.INLINE_MAX_BYTES) {
                val encMedia = cryptoManager.encryptBytes(rawBytes, uid, room.id, peerPub)
                payload["mediaCipherB64"] = encMedia.cipherTextB64
                payload["mediaIv"] = encMedia.ivB64
                payload["mediaChunks"] = 0L
            } else {
                val chunks = rawBytes.toList().chunked(MediaUtils.CHUNK_RAW_BYTES)
                chunks.forEachIndexed { index, chunkList ->
                    val chunkBytes = chunkList.toByteArray()
                    val encChunk = cryptoManager.encryptBytes(chunkBytes, uid, room.id, peerPub)
                    val chunkDocId = "${messageId}_$index"
                    db.collection("chats").document(room.id)
                        .collection("chunks").document(chunkDocId)
                        .set(
                            mapOf(
                                "participantUids" to room.participantUids,
                                "senderId" to uid,
                                "messageId" to messageId,
                                "chunkIndex" to index.toLong(),
                                "cipherB64" to encChunk.cipherTextB64,
                                "iv" to encChunk.ivB64,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
                payload["mediaChunks"] = chunks.size.toLong()
            }

            db.collection("chats").document(room.id)
                .collection("messages").document(messageId)
                .set(payload).await()

            updateChatAfterSend(room, uid, encCaption.cipherTextB64, encCaption.ivB64, msgType)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun downloadMediaBytes(room: ChatRoom, message: ChatMessage): Result<ByteArray> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        val peerPub = room.peerPublicKey(uid)
        return try {
            if (message.mediaChunks <= 0L) {
                val decrypted = cryptoManager.decryptBytes(
                    message.mediaCipherB64,
                    message.mediaIv,
                    uid,
                    room.id,
                    peerPub
                ) ?: return Result.failure(IllegalStateException("No se pudo descifrar el archivo."))
                Result.success(decrypted)
            } else {
                val out = ArrayList<Byte>(message.mediaSize.toInt().coerceAtLeast(1024))
                for (i in 0 until message.mediaChunks.toInt()) {
                    val snap = db.collection("chats").document(room.id)
                        .collection("chunks").document("${message.id}_$i")
                        .get().await()
                    val cipherB64 = snap.getString("cipherB64")
                    val iv = snap.getString("iv")
                    val chunkBytes = cryptoManager.decryptBytes(cipherB64, iv, uid, room.id, peerPub)
                        ?: return Result.failure(IllegalStateException("Falta un fragmento del archivo."))
                    chunkBytes.forEach { out.add(it) }
                }
                Result.success(out.toByteArray())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "chats/${room.id}/chunks")
            Result.failure(e)
        }
    }

    private suspend fun updateChatAfterSend(
        room: ChatRoom,
        senderId: String,
        previewCipher: String,
        previewIv: String,
        type: String
    ) {
        val unreadKey = if (room.memberA == senderId) "unreadCountB" else "unreadCountA"
        val typingKey = if (room.memberA == senderId) "typingA" else "typingB"
        db.collection("chats").document(room.id).update(
            mapOf(
                "lastMessageCipher" to previewCipher.take(1400),
                "lastMessageIv" to previewIv.take(64),
                "lastMessageType" to type,
                "lastMessageSenderId" to senderId,
                "lastMessageStatus" to "sent",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                unreadKey to FieldValue.increment(1L),
                typingKey to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteMessageForEveryone(room: ChatRoom, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        val path = "chats/${room.id}/messages/${message.id}"
        return try {
            // Delete any encrypted media chunks first
            if (message.mediaChunks > 0L) {
                for (i in 0 until message.mediaChunks.toInt()) {
                    runCatching {
                        db.collection("chats").document(room.id)
                            .collection("chunks").document("${message.id}_$i")
                            .delete().await()
                    }
                }
            }
            db.collection("chats").document(room.id)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "deletedForAll" to true,
                        "cipherText" to "",
                        "iv" to "",
                        "mediaCipherB64" to "",
                        "mediaIv" to "",
                        "mediaName" to "",
                        "mediaChunks" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            // Update chat preview if this was likely the latest message
            db.collection("chats").document(room.id).update(
                mapOf(
                    "lastMessageType" to "deleted",
                    "lastMessageCipher" to "",
                    "lastMessageIv" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsRead(room: ChatRoom, unreadMessages: List<ChatMessage>, sendReadReceipts: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val targetStatus = if (sendReadReceipts) "read" else "delivered"
        val path = "chats/${room.id}"
        return try {
            val batch = db.batch()
            unreadMessages.filter { it.senderId != uid && it.deliveryStatus != targetStatus && it.deliveryStatus != "read" }
                .take(40)
                .forEach { msg ->
                    val ref = db.collection("chats").document(room.id).collection("messages").document(msg.id)
                    batch.update(
                        ref,
                        mapOf(
                            "deliveryStatus" to targetStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            val unreadKey = if (room.memberA == uid) "unreadCountA" else "unreadCountB"
            val roomRef = db.collection("chats").document(room.id)
            val updates = mutableMapOf<String, Any>(
                unreadKey to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (room.lastMessageSenderId != uid && room.lastMessageStatus != "read") {
                updates["lastMessageStatus"] = targetStatus
            }
            batch.update(roomRef, updates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesDelivered(room: ChatRoom, messages: List<ChatMessage>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val toDeliver = messages.filter { it.senderId != uid && it.deliveryStatus == "sent" }
        if (toDeliver.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            toDeliver.take(30).forEach { msg ->
                val ref = db.collection("chats").document(room.id).collection("messages").document(msg.id)
                batch.update(ref, mapOf("deliveryStatus" to "delivered", "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${room.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun setTyping(room: ChatRoom, typing: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val typingKey = if (room.memberA == uid) "typingA" else "typingB"
        val path = "chats/${room.id}"
        return try {
            db.collection("chats").document(room.id).update(
                mapOf(
                    typingKey to typing,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Voice & Video Calls Signaling ---

    fun observeCalls(userId: String): Flow<List<CallSession>> = flow {
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun startCall(
        myProfile: UserProfile,
        room: ChatRoom,
        isVideo: Boolean,
        qualityMode: String
    ): Result<CallSession> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        val callId = UUID.randomUUID().toString()
        val path = "calls/$callId"
        return try {
            val calleeId = room.peerUid(uid)
            val calleeName = room.peerName(uid)
            val calleeCode = room.peerCode(uid)
            val payload = mapOf(
                "participantUids" to room.participantUids,
                "callerId" to uid,
                "calleeId" to calleeId,
                "callerName" to myProfile.displayName.take(50).ifBlank { "Usuario" },
                "callerCode" to myProfile.friendCode,
                "calleeName" to calleeName.take(50).ifBlank { "Amigo" },
                "calleeCode" to calleeCode,
                "chatId" to room.id,
                "callType" to if (isVideo) "video" else "voice",
                "status" to "ringing",
                "qualityMode" to (qualityMode.takeIf { it in listOf("hd", "balanced", "low_bandwidth") } ?: "hd"),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("calls").document(callId).set(payload).await()

            // Log call message inside chat timeline encrypted
            val callLabel = if (isVideo) "📹 Videollamada" else "📞 Llamada de voz"
            val enc = cryptoManager.encryptText(callLabel, uid, room.id, room.peerPublicKey(uid))
            val msgId = UUID.randomUUID().toString()
            db.collection("chats").document(room.id).collection("messages").document(msgId).set(
                mapOf(
                    "participantUids" to room.participantUids,
                    "senderId" to uid,
                    "msgType" to "call",
                    "cipherText" to enc.cipherTextB64,
                    "iv" to enc.ivB64,
                    "encryptedFlag" to true,
                    "deliveryStatus" to "sent",
                    "deletedForAll" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            updateChatAfterSend(room, uid, enc.cipherTextB64, enc.ivB64, "call")

            val session = CallSession(
                id = callId,
                participantUids = room.participantUids,
                callerId = uid,
                calleeId = calleeId,
                callerName = myProfile.displayName,
                callerCode = myProfile.friendCode,
                calleeName = calleeName,
                calleeCode = calleeCode,
                chatId = room.id,
                callType = if (isVideo) "video" else "voice",
                status = "ringing",
                qualityMode = qualityMode
            )
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, status: String, qualityMode: String? = null): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (qualityMode != null && qualityMode in listOf("hd", "balanced", "low_bandwidth")) {
                updates["qualityMode"] = qualityMode
            }
            db.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(error: Throwable, operation: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }
}
