package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.DecryptedMessage
import com.example.data.NexoPreferences
import com.example.data.TimeFormatter
import com.example.data.UiState
import com.example.media.MediaUtils
import com.example.ui.components.DeliveryCheckIcon
import com.example.ui.components.NetworkStatusBanner
import com.example.ui.components.NexoAvatar
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaper
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalNexoExtras
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.StatusOnlineGreen
import com.example.viewmodel.ActiveMediaState
import com.example.viewmodel.NetworkQuality

@Composable
fun ChatRoomScreen(
    currentUserId: String,
    room: ChatRoom,
    peerOnline: Boolean,
    peerAvatarB64: String,
    messagesState: UiState<List<DecryptedMessage>>,
    preferences: NexoPreferences,
    networkQuality: NetworkQuality,
    mediaState: ActiveMediaState,
    sendingMedia: Boolean,
    safetyNumber: String,
    loadMediaBytes: suspend (ChatMessage) -> Result<ByteArray>,
    onBack: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSendText: (String) -> Unit,
    onSendImage: (android.net.Uri) -> Unit,
    onSendFile: (android.net.Uri) -> Unit,
    onStartVoiceRecording: () -> Unit,
    onStopAndSendVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    onToggleVoicePlay: (ChatMessage) -> Unit,
    onDownloadFile: (ChatMessage) -> Unit,
    onDeleteForEveryone: (ChatMessage) -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNexoExtras.current
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var messageToDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var showSecurityInfo by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<Pair<ChatMessage, ByteArray>?>(null) }

    BackHandler(onBack = onBack)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSendImage(uri)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSendFile(uri)
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoiceRecording()
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onCancelVoice() }
    }

    val peerName = room.peerName(currentUserId)
    val peerTyping = room.peerTyping(currentUserId)

    Box(modifier = Modifier.fillMaxSize()) {
        // Customizable Dark Wallpaper
        ChatWallpaperCanvas(wallpaper = preferences.chatWallpaper, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
        ) {
            // Top Chat Header
            Surface(
                color = ObsidianSurface.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showSecurityInfo = true }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexoAvatar(
                                name = peerName,
                                avatarBase64 = peerAvatarB64,
                                photoUrl = room.peerPhoto(currentUserId),
                                colorHex = room.peerColor(currentUserId),
                                size = 40.dp,
                                showOnlineDot = true,
                                isOnline = peerOnline
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        peerTyping -> "escribiendo…"
                                        peerOnline -> "En línea · E2EE"
                                        else -> "Desconectado · E2EE"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        peerTyping -> MaterialTheme.colorScheme.primary
                                        peerOnline -> StatusOnlineGreen
                                        else -> ObsidianTextMuted
                                    }
                                )
                            }
                        }
                        IconButton(
                            onClick = onStartVoiceCall,
                            modifier = Modifier.testTag("chat_voice_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Llamada de voz",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onStartVideoCall,
                            modifier = Modifier.testTag("chat_video_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "Videollamada",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(ObsidianBorder.copy(alpha = 0.5f))
                    )
                }
            }

            NetworkStatusBanner(
                quality = networkQuality,
                lowDataMode = preferences.lowBandwidthMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

            // Messages Stream
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (messagesState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    is UiState.Error -> {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = messagesState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    is UiState.Success -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Surface(
                                    color = ObsidianSurfaceElevated.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 6.dp)
                                        .clickable { showSecurityInfo = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Cifrado AES-256-GCM de extremo a extremo. Toca para verificar.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTextSecondary
                                        )
                                    }
                                }
                            }
                            items(messagesState.data, key = { it.raw.id }) { dec ->
                                val isMine = dec.raw.senderId == currentUserId
                                MessageBubbleItem(
                                    item = dec,
                                    isMine = isMine,
                                    bubbleStyle = extras.bubbleStyle,
                                    fontScale = preferences.fontScale,
                                    mediaState = mediaState,
                                    loadMediaBytes = loadMediaBytes,
                                    onImageClick = { msg, bytes -> previewImage = msg to bytes },
                                    onToggleVoicePlay = onToggleVoicePlay,
                                    onDownloadFile = onDownloadFile,
                                    onLongPress = {
                                        if (!dec.raw.deletedForAll) {
                                            messageToDelete = dec.raw
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = sendingMedia) {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = ObsidianSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Bottom Composer Bar
            Surface(
                color = ObsidianSurface.copy(alpha = 0.96f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianBorder.copy(alpha = 0.4f))
            ) {
                if (mediaState.recordingVoice) {
                    // Active Voice Recording UI
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCancelVoice,
                            modifier = Modifier.testTag("cancel_voice_button")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = "Cancelar audio", tint = DangerRed)
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(DangerRed)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Grabando… ${MediaUtils.formatDuration(mediaState.recordingSeconds * 1000L)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onStopAndSendVoice() }
                                .testTag("send_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Enviar nota de voz",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(
                            onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.testTag("attach_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "Adjuntar archivo",
                                tint = ObsidianTextSecondary
                            )
                        }
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("attach_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = "Enviar imagen",
                                tint = ObsidianTextSecondary
                            )
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = {
                                draft = it
                                onDraftChange(it)
                            },
                            placeholder = {
                                Text("Mensaje cifrado…", color = ObsidianTextMuted)
                            },
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                imeAction = if (preferences.sendWithEnter) ImeAction.Send else ImeAction.Default
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (draft.isNotBlank()) {
                                        onSendText(draft)
                                        draft = ""
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianSurfaceElevated,
                                unfocusedContainerColor = ObsidianSurfaceElevated,
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                unfocusedBorderColor = ObsidianBorder.copy(alpha = 0.5f),
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_input_field")
                        )

                        Spacer(Modifier.width(6.dp))

                        if (draft.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onSendText(draft)
                                        draft = ""
                                    }
                                    .testTag("send_message_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Enviar mensaje",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) onStartVoiceRecording()
                                        else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    .testTag("record_voice_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Grabar nota de voz",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Delete for everyone dialog
    messageToDelete?.let { msg ->
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            containerColor = ObsidianSurfaceElevated,
            title = { Text("Eliminar mensaje", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "¿Deseas eliminar este mensaje para ambos usuarios al mismo tiempo? Su contenido cifrado se borrará permanentemente.",
                    color = ObsidianTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteForEveryone(msg)
                        messageToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = DangerRed),
                    modifier = Modifier.testTag("confirm_delete_for_all_button")
                ) {
                    Text("Eliminar para ambos", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // E2EE Safety Number dialog
    if (showSecurityInfo) {
        AlertDialog(
            onDismissRequest = { showSecurityInfo = false },
            containerColor = ObsidianSurfaceElevated,
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Cifrado de extremo a extremo", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Los mensajes, imágenes, notas de voz y archivos de este chat se cifran con AES-256-GCM e intercambio de claves ECDH P-256.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ObsidianTextSecondary
                    )
                    Surface(
                        color = ObsidianBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Código de seguridad",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianTextMuted
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                safetyNumber,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                                    letterSpacing = 1.5.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityInfo = false }) { Text("Entendido") }
            }
        )
    }

    // Full-screen Image Preview Dialog
    previewImage?.let { (msg, bytes) ->
        val bmp = remember(bytes) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
        Dialog(onDismissRequest = { previewImage = null }) {
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            msg.mediaName.ifBlank { "Imagen" },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDownloadFile(msg) }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Guardar", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { previewImage = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = ObsidianTextSecondary)
                        }
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Imagen ampliada",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleItem(
    item: DecryptedMessage,
    isMine: Boolean,
    bubbleStyle: BubbleStyle,
    fontScale: Float,
    mediaState: ActiveMediaState,
    loadMediaBytes: suspend (ChatMessage) -> Result<ByteArray>,
    onImageClick: (ChatMessage, ByteArray) -> Unit,
    onToggleVoicePlay: (ChatMessage) -> Unit,
    onDownloadFile: (ChatMessage) -> Unit,
    onLongPress: () -> Unit
) {
    val msg = item.raw
    val accent = LocalNexoExtras.current.accent
    val shape = bubbleShapeFor(bubbleStyle, isMine)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(shape)
                .background(
                    brush = if (isMine && !msg.deletedForAll) {
                        Brush.linearGradient(listOf(accent.bubbleOutgoing, accent.bubbleOutgoingEnd))
                    } else {
                        Brush.linearGradient(listOf(ObsidianSurfaceElevated, ObsidianSurfaceElevated))
                    }
                )
                .border(
                    width = if (isMine && !msg.deletedForAll) 0.dp else 1.dp,
                    color = if (isMine) Color.Transparent else ObsidianBorder.copy(alpha = 0.5f),
                    shape = shape
                )
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column {
                when {
                    msg.deletedForAll -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = ObsidianTextMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Mensaje eliminado para ambos",
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = ObsidianTextMuted
                            )
                        }
                    }

                    msg.msgType == "image" -> {
                        var imageBytes by remember(msg.id) { mutableStateOf<ByteArray?>(null) }
                        var failed by remember(msg.id) { mutableStateOf(false) }

                        LaunchedEffect(msg.id) {
                            loadMediaBytes(msg)
                                .onSuccess { imageBytes = it }
                                .onFailure { failed = true }
                        }

                        val bmp = remember(imageBytes) {
                            imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                        }
                        Box(
                            modifier = Modifier
                                .width(230.dp)
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBg.copy(alpha = 0.5f))
                                .clickable(enabled = imageBytes != null) {
                                    imageBytes?.let { onImageClick(msg, it) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                bmp != null -> Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Imagen recibida",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                failed -> Text("No se pudo descifrar", color = ObsidianTextMuted, style = MaterialTheme.typography.bodySmall)
                                else -> CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = MediaUtils.formatBytes(msg.mediaSize),
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianTextSecondary
                            )
                            Text(
                                text = "Guardar",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { onDownloadFile(msg) }
                            )
                        }
                    }

                    msg.msgType == "voice" -> {
                        val isPlaying = mediaState.playingMessageId == msg.id
                        val isLoading = mediaState.loadingMessageId == msg.id
                        Row(
                            modifier = Modifier.width(215.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleVoicePlay(msg) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when {
                                        isLoading -> CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.primary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        isPlaying -> Icon(
                                            Icons.Rounded.Pause,
                                            contentDescription = "Pausar",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        else -> Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = "Reproducir",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                LinearProgressIndicator(
                                    progress = { if (isPlaying) mediaState.playbackProgress else 0f },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = ObsidianTextSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = MediaUtils.formatDuration(msg.mediaDurationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    msg.msgType == "file" -> {
                        val isLoading = mediaState.loadingMessageId == msg.id
                        Row(
                            modifier = Modifier
                                .widthIn(min = 200.dp, max = 260.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.22f))
                                .clickable { onDownloadFile(msg) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = msg.mediaName.ifBlank { "Archivo adjunto" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${MediaUtils.formatBytes(msg.mediaSize)} · Descargar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Descargar archivo",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = (15f * fontScale).sp,
                                lineHeight = (21f * fontScale).sp
                            ),
                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = TimeFormatter.shortTime(msg.createdAt),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isMine && !msg.deletedForAll) Color.White.copy(alpha = 0.72f) else ObsidianTextMuted
                    )
                    if (isMine && !msg.deletedForAll) {
                        DeliveryCheckIcon(status = msg.deliveryStatus, size = 14.dp)
                    }
                }
            }
        }
    }
}

private fun bubbleShapeFor(style: BubbleStyle, isMine: Boolean): Shape = when (style) {
    BubbleStyle.MODERN -> if (isMine) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    BubbleStyle.CAPSULE -> RoundedCornerShape(24.dp)
    BubbleStyle.ROUNDED -> RoundedCornerShape(14.dp)
    BubbleStyle.SHARP -> if (isMine) RoundedCornerShape(10.dp, 10.dp, 2.dp, 10.dp)
    else RoundedCornerShape(10.dp, 10.dp, 10.dp, 2.dp)
}

@Composable
private fun ChatWallpaperCanvas(wallpaper: ChatWallpaper, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Canvas(modifier = modifier.background(ObsidianBg)) {
        when (wallpaper) {
            ChatWallpaper.OBSIDIAN -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0A101D), ObsidianBg, Color(0xFF070A12))
                    )
                )
            }
            ChatWallpaper.MIDNIGHT -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF14213D), ObsidianBg),
                        center = Offset(size.width * 0.25f, size.height * 0.2f),
                        radius = size.maxDimension * 0.9f
                    )
                )
            }
            ChatWallpaper.GRID -> {
                drawRect(color = ObsidianBg)
                val step = 64f
                var x = 0f
                while (x < size.width) {
                    drawLine(Color.White.copy(alpha = 0.03f), Offset(x, 0f), Offset(x, size.height))
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(Color.White.copy(alpha = 0.03f), Offset(0f, y), Offset(size.width, y))
                    y += step
                }
            }
            ChatWallpaper.AURORA -> {
                drawRect(color = ObsidianBg)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.18f),
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.15f, size.height * 0.18f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.75f),
                        radius = size.width * 0.75f
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width * 0.85f, size.height * 0.75f)
                )
            }
        }
    }
}
