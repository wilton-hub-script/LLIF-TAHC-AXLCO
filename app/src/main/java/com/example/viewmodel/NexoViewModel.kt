package com.example.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CallSession
import com.example.data.ChatListItem
import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.DecryptedMessage
import com.example.data.DirectoryEntry
import com.example.data.FriendRequest
import com.example.data.NexoIds
import com.example.data.NexoPreferences
import com.example.data.NexoRepository
import com.example.data.UiState
import com.example.data.UserPreferencesRepository
import com.example.data.UserProfile
import com.example.media.MediaUtils
import com.example.media.VoiceNotePlayer
import com.example.media.VoiceNoteRecorder
import com.example.notifications.NotificationHelper
import com.example.security.CryptoManager
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaper
import com.example.ui.theme.NotificationSound
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NetworkQuality {
    GOOD, SLOW, OFFLINE
}

data class FriendSearchState(
    val query: String = "",
    val searching: Boolean = false,
    val result: DirectoryEntry? = null,
    val notFound: Boolean = false,
    val error: String? = null
)

data class ActiveMediaState(
    val playingMessageId: String? = null,
    val loadingMessageId: String? = null,
    val playbackProgress: Float = 0f,
    val recordingVoice: Boolean = false,
    val recordingSeconds: Int = 0
)

class NexoViewModel(
    private val repository: NexoRepository,
    private val cryptoManager: CryptoManager,
    private val prefsRepository: UserPreferencesRepository,
    private val notificationHelper: NotificationHelper,
    private val appContext: Context,
    val currentUserId: String
) : ViewModel() {

    private val voiceRecorder = VoiceNoteRecorder(appContext)
    private val voicePlayer = VoiceNotePlayer(appContext)
    private val decryptedMediaCache = LinkedHashMap<String, ByteArray>(24, 0.75f, true)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastEvents = _toastEvents.asSharedFlow()

    val preferences: StateFlow<NexoPreferences> = prefsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NexoPreferences())

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _profileReady = MutableStateFlow(false)
    val profileReady: StateFlow<Boolean> = _profileReady.asStateFlow()

    private val _networkQuality = MutableStateFlow(NetworkQuality.GOOD)
    val networkQuality: StateFlow<NetworkQuality> = _networkQuality.asStateFlow()

    private val _friendSearch = MutableStateFlow(FriendSearchState())
    val friendSearch: StateFlow<FriendSearchState> = _friendSearch.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _activeCall = MutableStateFlow<CallSession?>(null)
    val activeCall: StateFlow<CallSession?> = _activeCall.asStateFlow()

    private val _mediaState = MutableStateFlow(ActiveMediaState())
    val mediaState: StateFlow<ActiveMediaState> = _mediaState.asStateFlow()

    private val _sendingMedia = MutableStateFlow(false)
    val sendingMedia: StateFlow<Boolean> = _sendingMedia.asStateFlow()

    private val _peerEntries = MutableStateFlow<Map<String, DirectoryEntry>>(emptyMap())
    val peerEntries: StateFlow<Map<String, DirectoryEntry>> = _peerEntries.asStateFlow()
    private val observedPeerCodes = mutableSetOf<String>()
    private val peerObserverJobs = mutableMapOf<String, Job>()

    private var activeMessagesJob: Job? = null
    private var typingResetJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var playbackProgressJob: Job? = null
    private var activeChatLastSeenMsgCount = -1
    private val seenIncomingChatTimestamps = mutableMapOf<String, Long>()
    private val seenIncomingCallIds = mutableSetOf<String>()
    private var initialChatsLoaded = false
    private var initialCallsLoaded = false

    private val _messagesState = MutableStateFlow<UiState<List<DecryptedMessage>>>(UiState.Loading)
    val messagesState: StateFlow<UiState<List<DecryptedMessage>>> = _messagesState.asStateFlow()

    val chatsState: StateFlow<UiState<List<ChatListItem>>> = combine(
        repository.observeChats(currentUserId),
        _peerEntries
    ) { rooms, entries ->
        rooms.forEach { room ->
            val code = room.peerCode(currentUserId)
            if (NexoIds.isValidFriendCode(code)) {
                ensurePeerObserved(code)
            }
            val lastMs = room.lastMessageAt?.toDate()?.time ?: 0L
            val prevMs = seenIncomingChatTimestamps[room.id] ?: 0L
            if (initialChatsLoaded &&
                room.id != _activeChatId.value &&
                room.lastMessageSenderId.isNotBlank() &&
                room.lastMessageSenderId != currentUserId &&
                lastMs > prevMs &&
                room.lastMessageType != "empty" &&
                room.lastMessageType != "deleted"
            ) {
                val prefs = preferences.value
                if (prefs.notificationsEnabled) {
                    val preview = buildPreview(room)
                    notificationHelper.showMessageNotification(
                        title = room.peerName(currentUserId),
                        body = preview,
                        sound = prefs.notificationSound,
                        vibration = prefs.vibrationEnabled,
                        notificationId = room.id.hashCode()
                    )
                }
            }
            if (lastMs > prevMs) {
                seenIncomingChatTimestamps[room.id] = lastMs
            }
        }
        initialChatsLoaded = true
        rooms.map { room ->
            val peerEntry = entries[room.peerCode(currentUserId)]
            ChatListItem(
                room = room,
                peerOnline = peerEntry?.onlineStatus == "online",
                peerAvatarB64 = peerEntry?.avatarBase64 ?: "",
                lastPreview = buildPreview(room)
            )
        }
    }
        .map<List<ChatListItem>, UiState<List<ChatListItem>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing chats", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Error al cargar los chats."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val friendRequestsState: StateFlow<UiState<List<FriendRequest>>> =
        repository.observeFriendRequests(currentUserId)
            .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing friend requests", fsError ?: error)
                emit(UiState.Error((fsError ?: error).message ?: "Error al cargar solicitudes."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val callsState: StateFlow<UiState<List<CallSession>>> =
        repository.observeCalls(currentUserId)
            .map<List<CallSession>, UiState<List<CallSession>>> { calls ->
                calls.forEach { call ->
                    if (initialCallsLoaded &&
                        call.status == "ringing" &&
                        call.calleeId == currentUserId &&
                        !seenIncomingCallIds.contains(call.id)
                    ) {
                        seenIncomingCallIds.add(call.id)
                        _activeCall.value = call
                        notificationHelper.showIncomingCallNotification(
                            callerName = call.callerName,
                            isVideo = call.callType == "video",
                            notificationId = call.id.hashCode()
                        )
                    } else if (_activeCall.value?.id == call.id) {
                        if (call.status in listOf("ended", "declined", "missed")) {
                            _activeCall.value = null
                        } else {
                            _activeCall.value = call
                        }
                    }
                    if (!initialCallsLoaded) {
                        seenIncomingCallIds.add(call.id)
                    }
                }
                initialCallsLoaded = true
                UiState.Success(calls)
            }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing calls", fsError ?: error)
                emit(UiState.Error((fsError ?: error).message ?: "Error al cargar llamadas."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = updateNetworkQuality()
        override fun onLost(network: Network) = updateNetworkQuality()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
            updateNetworkQuality()
    }

    init {
        notificationHelper.ensureChannels()
        updateNetworkQuality()
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }

        viewModelScope.launch {
            repository.ensureUserProfile()
                .onSuccess {
                    _profile.value = it
                    _profileReady.value = true
                }
                .onFailure {
                    _profileReady.value = true
                    emitToast(it.localizedMessage ?: "No se pudo sincronizar el perfil.")
                }
        }

        viewModelScope.launch {
            repository.observeProfile(currentUserId)
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                }
                .collect { user ->
                    if (user != null) {
                        _profile.value = user
                        _profileReady.value = true
                    }
                }
        }
    }

    private fun updateNetworkQuality() {
        val active = connectivityManager.activeNetwork
        val caps = if (active != null) connectivityManager.getNetworkCapabilities(active) else null
        _networkQuality.value = when {
            caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ->
                NetworkQuality.OFFLINE
            caps.linkDownstreamBandwidthKbps in 1..1500 ->
                NetworkQuality.SLOW
            else ->
                NetworkQuality.GOOD
        }
    }

    private fun ensurePeerObserved(friendCode: String) {
        if (!observedPeerCodes.add(friendCode)) return
        peerObserverJobs[friendCode] = viewModelScope.launch {
            repository.observeDirectoryByCode(friendCode).collect { entry ->
                if (entry != null) {
                    _peerEntries.value = _peerEntries.value + (friendCode to entry)
                }
            }
        }
    }

    private fun buildPreview(room: ChatRoom): String = when (room.lastMessageType) {
        "empty" -> "Conversación cifrada · Saluda"
        "deleted" -> "Mensaje eliminado para ambos"
        "image" -> "Imagen cifrada"
        "voice" -> "Nota de voz"
        "file" -> "Archivo adjunto"
        "call" -> "Registro de llamada"
        else -> cryptoManager.decryptText(
            room.lastMessageCipher,
            room.lastMessageIv,
            currentUserId,
            room.id,
            room.peerPublicKey(currentUserId)
        ).ifBlank { "Mensaje cifrado" }
    }

    fun getSafetyNumber(room: ChatRoom): String =
        cryptoManager.safetyNumber(currentUserId, room.id, room.peerPublicKey(currentUserId))

    // --- Profile ---

    fun updateProfile(
        displayName: String,
        bio: String,
        avatarBase64: String,
        avatarColorHex: String
    ) {
        val current = _profile.value ?: return
        viewModelScope.launch {
            repository.updateProfile(current, displayName, bio, avatarBase64, avatarColorHex)
                .onSuccess { emitToast("Perfil actualizado") }
                .onFailure { emitToast(it.localizedMessage ?: "No se pudo actualizar el perfil.") }
        }
    }

    fun setAvatarFromUri(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val b64 = withContext(Dispatchers.IO) { MediaUtils.compressAvatarBase64(appContext, uri) }
            if (b64 != null) {
                onResult(b64)
            } else {
                emitToast("La imagen no pudo procesarse.")
            }
        }
    }

    suspend fun goOfflineBeforeSignOut() {
        repository.setOnlineStatus(_profile.value, false)
    }

    // --- Friend Codes & Requests ---

    fun onFriendQueryChanged(value: String) {
        _friendSearch.value = _friendSearch.value.copy(
            query = value.uppercase().take(12),
            error = null,
            notFound = false
        )
    }

    fun searchFriendByCode() {
        val raw = _friendSearch.value.query
        if (raw.isBlank()) return
        val normalized = NexoIds.normalizeFriendCode(raw)
        if (!NexoIds.isValidFriendCode(normalized)) {
            _friendSearch.value = _friendSearch.value.copy(
                error = "Escribe un código válido (ej: NX-4K9M2P)",
                result = null,
                notFound = false
            )
            return
        }
        viewModelScope.launch {
            _friendSearch.value = _friendSearch.value.copy(searching = true, error = null, notFound = false, result = null)
            repository.findUserByFriendCode(normalized)
                .onSuccess { entry ->
                    if (entry == null) {
                        _friendSearch.value = _friendSearch.value.copy(searching = false, notFound = true)
                    } else {
                        _friendSearch.value = _friendSearch.value.copy(searching = false, result = entry)
                    }
                }
                .onFailure { err ->
                    _friendSearch.value = _friendSearch.value.copy(
                        searching = false,
                        error = err.localizedMessage ?: "Error al buscar usuario."
                    )
                }
        }
    }

    fun sendFriendRequest(target: DirectoryEntry) {
        val myProfile = _profile.value ?: return
        viewModelScope.launch {
            repository.sendFriendRequest(myProfile, target)
                .onSuccess {
                    emitToast("Solicitud enviada a ${target.displayName}")
                    _friendSearch.value = FriendSearchState()
                }
                .onFailure {
                    emitToast(it.localizedMessage ?: "No se pudo enviar la solicitud.")
                }
        }
    }

    fun acceptFriendRequest(request: FriendRequest, onOpenChat: (String) -> Unit) {
        val myProfile = _profile.value ?: return
        viewModelScope.launch {
            repository.acceptFriendRequest(request, myProfile)
                .onSuccess { chatId ->
                    emitToast("¡Ahora eres amigo de ${request.fromName}!")
                    onOpenChat(chatId)
                }
                .onFailure {
                    emitToast(it.localizedMessage ?: "No se pudo aceptar la solicitud.")
                }
        }
    }

    fun declineFriendRequest(requestId: String) {
        viewModelScope.launch {
            repository.declineFriendRequest(requestId)
                .onSuccess { emitToast("Solicitud rechazada") }
                .onFailure { emitToast(it.localizedMessage ?: "Error al rechazar.") }
        }
    }

    fun cancelFriendRequest(requestId: String) {
        viewModelScope.launch {
            repository.deleteFriendRequest(requestId)
                .onSuccess { emitToast("Solicitud cancelada") }
                .onFailure { emitToast(it.localizedMessage ?: "Error al cancelar.") }
        }
    }

    fun openOrCreateChatFromFriend(request: FriendRequest, onOpenChat: (String) -> Unit) {
        val myProfile = _profile.value ?: return
        val iAmFrom = request.fromUid == currentUserId
        viewModelScope.launch {
            repository.ensureChatRoom(
                myProfile = myProfile,
                peerUid = if (iAmFrom) request.toUid else request.fromUid,
                peerName = if (iAmFrom) request.toName else request.fromName,
                peerCode = if (iAmFrom) request.toCode else request.fromCode,
                peerColor = if (iAmFrom) request.toAvatarColor else request.fromAvatarColor,
                peerPhoto = if (iAmFrom) request.toPhotoUrl else request.fromPhotoUrl,
                peerPubKey = if (iAmFrom) request.toPublicKeyB64 else request.fromPublicKeyB64
            ).onSuccess { chatId -> onOpenChat(chatId) }
                .onFailure { emitToast(it.localizedMessage ?: "No se pudo abrir el chat.") }
        }
    }

    // --- Active Chat Room ---

    fun openChat(room: ChatRoom) {
        if (_activeChatId.value == room.id && activeMessagesJob != null) return
        _activeChatId.value = room.id
        activeChatLastSeenMsgCount = -1
        _messagesState.value = UiState.Loading
        activeMessagesJob?.cancel()
        activeMessagesJob = viewModelScope.launch {
            repository.observeMessages(room.id, currentUserId)
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    _messagesState.value = UiState.Error((fsError ?: error).message ?: "Error al leer mensajes.")
                }
                .collect { rawList ->
                    val peerPub = room.peerPublicKey(currentUserId)
                    val decrypted = rawList.map { msg ->
                        val text = if (msg.deletedForAll) {
                            "Mensaje eliminado para ambos"
                        } else {
                            cryptoManager.decryptText(msg.cipherText, msg.iv, currentUserId, room.id, peerPub)
                        }
                        DecryptedMessage(raw = msg, text = text)
                    }
                    _messagesState.value = UiState.Success(decrypted)

                    val incomingUnread = rawList.filter { it.senderId != currentUserId && it.deliveryStatus != "read" }
                    if (incomingUnread.isNotEmpty() || room.unreadFor(currentUserId) > 0L) {
                        repository.markMessagesAsRead(room, incomingUnread, preferences.value.readReceiptsEnabled)
                    }
                    activeChatLastSeenMsgCount = rawList.size
                }
        }
    }

    fun closeChat(room: ChatRoom?) {
        activeMessagesJob?.cancel()
        activeMessagesJob = null
        typingResetJob?.cancel()
        stopVoicePlayback()
        cancelVoiceRecording()
        if (room != null) {
            viewModelScope.launch { repository.setTyping(room, false) }
        }
        _activeChatId.value = null
        _messagesState.value = UiState.Loading
    }

    fun onDraftChanged(room: ChatRoom, text: String) {
        if (!preferences.value.typingIndicatorEnabled) return
        val shouldType = text.isNotBlank()
        typingResetJob?.cancel()
        if (shouldType) {
            viewModelScope.launch { repository.setTyping(room, true) }
            typingResetJob = viewModelScope.launch {
                delay(3000L)
                repository.setTyping(room, false)
            }
        } else {
            viewModelScope.launch { repository.setTyping(room, false) }
        }
    }

    fun sendTextMessage(room: ChatRoom, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendTextMessage(room, text)
                .onFailure { emitToast(it.localizedMessage ?: "No se pudo enviar (en cola sin conexión).") }
        }
    }

    fun sendImageFromUri(room: ChatRoom, uri: Uri) {
        viewModelScope.launch {
            _sendingMedia.value = true
            val lowData = preferences.value.lowBandwidthMode || _networkQuality.value == NetworkQuality.SLOW
            val bytes = withContext(Dispatchers.IO) {
                MediaUtils.compressImageFromUri(
                    appContext,
                    uri,
                    maxDimension = if (lowData) 560 else 1080,
                    quality = if (lowData) 52 else 74
                )
            }
            if (bytes == null) {
                _sendingMedia.value = false
                emitToast("No se pudo comprimir la imagen.")
                return@launch
            }
            repository.sendMediaMessage(
                room = room,
                msgType = "image",
                mediaName = "imagen_${System.currentTimeMillis()}.jpg",
                mediaMime = "image/jpeg",
                rawBytes = bytes,
                caption = "Imagen"
            ).onFailure { emitToast(it.localizedMessage ?: "Error al enviar imagen.") }
            _sendingMedia.value = false
        }
    }

    fun sendFileFromUri(room: ChatRoom, uri: Uri) {
        viewModelScope.launch {
            _sendingMedia.value = true
            val payload = withContext(Dispatchers.IO) { MediaUtils.readFileFromUri(appContext, uri) }
            if (payload == null) {
                _sendingMedia.value = false
                emitToast("No se pudo leer el archivo seleccionado.")
                return@launch
            }
            if (payload.bytes.size > MediaUtils.MAX_FILE_BYTES) {
                _sendingMedia.value = false
                emitToast("El archivo supera el límite de ${MediaUtils.formatBytes(MediaUtils.MAX_FILE_BYTES.toLong())}.")
                return@launch
            }
            repository.sendMediaMessage(
                room = room,
                msgType = "file",
                mediaName = payload.name,
                mediaMime = payload.mimeType,
                rawBytes = payload.bytes,
                caption = payload.name
            ).onSuccess { emitToast("Archivo enviado cifrado: ${payload.name}") }
                .onFailure { emitToast(it.localizedMessage ?: "Error al enviar archivo.") }
            _sendingMedia.value = false
        }
    }

    fun startVoiceRecording() {
        stopVoicePlayback()
        if (voiceRecorder.startRecording()) {
            _mediaState.value = _mediaState.value.copy(recordingVoice = true, recordingSeconds = 0)
            recordingTimerJob?.cancel()
            recordingTimerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _mediaState.value = _mediaState.value.copy(
                        recordingSeconds = _mediaState.value.recordingSeconds + 1
                    )
                }
            }
        } else {
            emitToast("No se pudo iniciar la grabación de audio.")
        }
    }

    fun stopAndSendVoiceRecording(room: ChatRoom) {
        recordingTimerJob?.cancel()
        val recorded = voiceRecorder.stopRecording()
        _mediaState.value = _mediaState.value.copy(recordingVoice = false, recordingSeconds = 0)
        if (recorded == null) {
            emitToast("Nota de voz demasiado corta.")
            return
        }
        val (bytes, durationMs) = recorded
        viewModelScope.launch {
            _sendingMedia.value = true
            repository.sendMediaMessage(
                room = room,
                msgType = "voice",
                mediaName = "nota_voz_${System.currentTimeMillis()}.m4a",
                mediaMime = "audio/mp4",
                rawBytes = bytes,
                durationMs = durationMs,
                caption = "Nota de voz (${MediaUtils.formatDuration(durationMs)})"
            ).onFailure { emitToast(it.localizedMessage ?: "Error al enviar nota de voz.") }
            _sendingMedia.value = false
        }
    }

    fun cancelVoiceRecording() {
        recordingTimerJob?.cancel()
        voiceRecorder.cancelRecording()
        _mediaState.value = _mediaState.value.copy(recordingVoice = false, recordingSeconds = 0)
    }

    suspend fun getDecryptedMediaBytes(room: ChatRoom, message: ChatMessage): Result<ByteArray> {
        decryptedMediaCache[message.id]?.let { return Result.success(it) }
        return repository.downloadMediaBytes(room, message).onSuccess { bytes ->
            decryptedMediaCache[message.id] = bytes
        }
    }

    fun toggleVoicePlayback(room: ChatRoom, message: ChatMessage) {
        if (_mediaState.value.playingMessageId == message.id) {
            stopVoicePlayback()
            return
        }
        viewModelScope.launch {
            _mediaState.value = _mediaState.value.copy(loadingMessageId = message.id)
            getDecryptedMediaBytes(room, message)
                .onSuccess { bytes ->
                    _mediaState.value = _mediaState.value.copy(
                        loadingMessageId = null,
                        playingMessageId = message.id,
                        playbackProgress = 0f
                    )
                    voicePlayer.playBytes(
                        messageId = message.id,
                        bytes = bytes,
                        onComplete = { stopVoicePlayback() },
                        onError = {
                            stopVoicePlayback()
                            emitToast("No se pudo reproducir la nota de voz.")
                        }
                    )
                    playbackProgressJob?.cancel()
                    playbackProgressJob = viewModelScope.launch {
                        while (_mediaState.value.playingMessageId == message.id) {
                            delay(120L)
                            _mediaState.value = _mediaState.value.copy(
                                playbackProgress = voicePlayer.progressFraction()
                            )
                        }
                    }
                }
                .onFailure {
                    _mediaState.value = _mediaState.value.copy(loadingMessageId = null)
                    emitToast(it.localizedMessage ?: "Error al descargar audio.")
                }
        }
    }

    fun stopVoicePlayback() {
        playbackProgressJob?.cancel()
        voicePlayer.stop()
        _mediaState.value = _mediaState.value.copy(playingMessageId = null, playbackProgress = 0f)
    }

    fun downloadAndSaveFile(room: ChatRoom, message: ChatMessage) {
        viewModelScope.launch {
            _mediaState.value = _mediaState.value.copy(loadingMessageId = message.id)
            getDecryptedMediaBytes(room, message)
                .onSuccess { bytes ->
                    val saveResult = withContext(Dispatchers.IO) {
                        MediaUtils.saveFileToDownloads(
                            appContext,
                            message.mediaName.ifBlank { "archivo_nexo" },
                            message.mediaMime.ifBlank { "application/octet-stream" },
                            bytes
                        )
                    }
                    saveResult.onSuccess { savedPath ->
                        emitToast("Guardado en $savedPath")
                    }.onFailure {
                        emitToast(it.localizedMessage ?: "No se pudo guardar el archivo.")
                    }
                }
                .onFailure {
                    emitToast(it.localizedMessage ?: "No se pudo descargar el archivo.")
                }
            _mediaState.value = _mediaState.value.copy(loadingMessageId = null)
        }
    }

    fun deleteMessageForEveryone(room: ChatRoom, message: ChatMessage) {
        viewModelScope.launch {
            decryptedMediaCache.remove(message.id)
            repository.deleteMessageForEveryone(room, message)
                .onSuccess { emitToast("Mensaje eliminado para ambos") }
                .onFailure { emitToast(it.localizedMessage ?: "No se pudo eliminar el mensaje.") }
        }
    }

    // --- Calls ---

    fun startCall(room: ChatRoom, isVideo: Boolean) {
        val myProfile = _profile.value ?: return
        val quality = if (preferences.value.lowBandwidthMode || _networkQuality.value == NetworkQuality.SLOW) {
            "low_bandwidth"
        } else {
            preferences.value.callQualityMode
        }
        viewModelScope.launch {
            repository.startCall(myProfile, room, isVideo, quality)
                .onSuccess { session ->
                    seenIncomingCallIds.add(session.id)
                    _activeCall.value = session
                }
                .onFailure { emitToast(it.localizedMessage ?: "No se pudo iniciar la llamada.") }
        }
    }

    fun acceptCall(call: CallSession) {
        viewModelScope.launch {
            repository.updateCallStatus(call.id, "accepted")
                .onSuccess { _activeCall.value = call.copy(status = "accepted") }
                .onFailure { emitToast(it.localizedMessage ?: "Error al aceptar la llamada.") }
        }
    }

    fun declineOrEndCall(call: CallSession) {
        val newStatus = if (call.status == "ringing" && call.calleeId == currentUserId) "declined" else "ended"
        _activeCall.value = null
        viewModelScope.launch {
            repository.updateCallStatus(call.id, newStatus)
        }
    }

    fun setActiveCallQuality(call: CallSession, qualityMode: String) {
        _activeCall.value = call.copy(qualityMode = qualityMode)
        viewModelScope.launch {
            repository.updateCallStatus(call.id, call.status, qualityMode)
            prefsRepository.setCallQualityMode(qualityMode)
        }
    }

    // --- Preferences ---

    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { prefsRepository.setAccentTheme(theme) }
    }

    fun setBubbleStyle(style: BubbleStyle) {
        viewModelScope.launch { prefsRepository.setBubbleStyle(style) }
    }

    fun setNotificationSound(sound: NotificationSound) {
        viewModelScope.launch {
            prefsRepository.setNotificationSound(sound)
            notificationHelper.previewSound(sound)
        }
    }

    fun setChatWallpaper(wallpaper: ChatWallpaper) {
        viewModelScope.launch { prefsRepository.setChatWallpaper(wallpaper) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setNotificationsEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setVibrationEnabled(enabled) }
    }

    fun setReadReceiptsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setReadReceiptsEnabled(enabled) }
    }

    fun setTypingIndicatorEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setTypingIndicatorEnabled(enabled) }
    }

    fun setLowBandwidthMode(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setLowBandwidthMode(enabled) }
    }

    fun setCallQualityMode(mode: String) {
        viewModelScope.launch { prefsRepository.setCallQualityMode(mode) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { prefsRepository.setFontScale(scale) }
    }

    fun setSendWithEnter(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setSendWithEnter(enabled) }
    }

    private fun emitToast(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    override fun onCleared() {
        super.onCleared()
        activeMessagesJob?.cancel()
        typingResetJob?.cancel()
        recordingTimerJob?.cancel()
        playbackProgressJob?.cancel()
        peerObserverJobs.values.forEach { it.cancel() }
        voiceRecorder.cancelRecording()
        voicePlayer.stop()
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
    }

    private companion object {
        const val TAG = "NexoViewModel"
    }
}
