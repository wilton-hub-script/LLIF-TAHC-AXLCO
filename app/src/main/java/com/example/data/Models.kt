package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val bio: String = "",
    val friendCode: String = "",
    val avatarBase64: String = "",
    val avatarColorHex: String = "#00E5C3",
    val photoUrl: String = "",
    val publicKeyB64: String = "",
    val onlineStatus: String = "online",
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    val accentTheme: String = "cyan",
    val bubbleStyle: String = "modern",
    val notificationSound: String = "default",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val friendCode: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarBase64: String = "",
    val avatarColorHex: String = "#00E5C3",
    val photoUrl: String = "",
    val publicKeyB64: String = "",
    val onlineStatus: String = "offline",
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val participantUids: List<String> = emptyList(),
    val fromName: String = "",
    val fromCode: String = "",
    val fromAvatarB64: String = "",
    val fromAvatarColor: String = "#00E5C3",
    val fromPhotoUrl: String = "",
    val fromPublicKeyB64: String = "",
    val toName: String = "",
    val toCode: String = "",
    val toAvatarB64: String = "",
    val toAvatarColor: String = "#3B82F6",
    val toPhotoUrl: String = "",
    val toPublicKeyB64: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val memberA: String = "",
    val memberB: String = "",
    val nameA: String = "",
    val nameB: String = "",
    val codeA: String = "",
    val codeB: String = "",
    val colorA: String = "#00E5C3",
    val colorB: String = "#3B82F6",
    val photoA: String = "",
    val photoB: String = "",
    val pubKeyA: String = "",
    val pubKeyB: String = "",
    val lastMessageCipher: String = "",
    val lastMessageIv: String = "",
    val lastMessageType: String = "empty",
    val lastMessageSenderId: String = "",
    val lastMessageStatus: String = "sent",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCountA: Long = 0L,
    val unreadCountB: Long = 0L,
    val typingA: Boolean = false,
    val typingB: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerUid(myUid: String): String = if (memberA == myUid) memberB else memberA
    fun peerName(myUid: String): String = if (memberA == myUid) nameB else nameA
    fun peerCode(myUid: String): String = if (memberA == myUid) codeB else codeA
    fun peerColor(myUid: String): String = if (memberA == myUid) colorB else colorA
    fun peerPhoto(myUid: String): String = if (memberA == myUid) photoB else photoA
    fun peerPublicKey(myUid: String): String = if (memberA == myUid) pubKeyB else pubKeyA
    fun unreadFor(myUid: String): Long = if (memberA == myUid) unreadCountA else unreadCountB
    fun peerTyping(myUid: String): Boolean = if (memberA == myUid) typingB else typingA
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val msgType: String = "text",
    val cipherText: String = "",
    val iv: String = "",
    val encryptedFlag: Boolean = true,
    val mediaName: String = "",
    val mediaMime: String = "",
    val mediaSize: Long = 0L,
    val mediaDurationMs: Long = 0L,
    val mediaCipherB64: String = "",
    val mediaIv: String = "",
    val mediaChunks: Long = 0L,
    val deliveryStatus: String = "sent",
    val deletedForAll: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val callerId: String = "",
    val calleeId: String = "",
    val callerName: String = "",
    val callerCode: String = "",
    val calleeName: String = "",
    val calleeCode: String = "",
    val chatId: String = "",
    val callType: String = "voice",
    val status: String = "ringing",
    val qualityMode: String = "hd",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerName(myUid: String): String = if (callerId == myUid) calleeName else callerName
    fun peerCode(myUid: String): String = if (callerId == myUid) calleeCode else callerCode
    fun peerId(myUid: String): String = if (callerId == myUid) calleeId else callerId
    fun outgoingFrom(myUid: String): Boolean = callerId == myUid
}

data class DecryptedMessage(
    val raw: ChatMessage,
    val text: String
)

data class ChatListItem(
    val room: ChatRoom,
    val peerOnline: Boolean = false,
    val peerAvatarB64: String = "",
    val lastPreview: String = ""
)

object NexoIds {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun deterministicPairId(uid1: String, uid2: String): String {
        val sorted = listOf(uid1, uid2).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun sortedPair(uid1: String, uid2: String): List<String> = listOf(uid1, uid2).sorted()

    /**
     * Generates a deterministic, easy-to-share unique friend code in NX-XXXXXX format.
     */
    fun generateFriendCode(uid: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest("NEXO_CODE:$uid".toByteArray())
        val suffix = buildString(6) {
            for (i in 0 until 6) {
                val idx = (hash[i].toInt() and 0xFF) % CODE_ALPHABET.length
                append(CODE_ALPHABET[idx])
            }
        }
        return "NX-$suffix"
    }

    fun normalizeFriendCode(raw: String): String {
        val cleaned = raw.trim().uppercase(Locale.ROOT).replace(" ", "")
        return if (cleaned.startsWith("NX-")) {
            cleaned
        } else if (cleaned.startsWith("NX") && cleaned.length == 8) {
            "NX-${cleaned.substring(2)}"
        } else if (cleaned.length == 6 && cleaned.all { it.isLetterOrDigit() }) {
            "NX-$cleaned"
        } else {
            cleaned
        }
    }

    fun isValidFriendCode(code: String): Boolean =
        Regex("^NX-[A-Z0-9]{6}$").matches(code)
}

object TimeFormatter {
    fun shortTime(timestamp: Timestamp?): String {
        val date = (timestamp ?: return "").toDate()
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    }

    fun chatListTime(timestamp: Timestamp?): String {
        val date = (timestamp ?: return "").toDate()
        val cal = Calendar.getInstance().apply { time = date }
        val now = Calendar.getInstance()
        return when {
            cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) ->
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
            cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR) == 1 ->
                "Ayer"
            else ->
                SimpleDateFormat("dd/MM", Locale.getDefault()).format(date)
        }
    }
}
