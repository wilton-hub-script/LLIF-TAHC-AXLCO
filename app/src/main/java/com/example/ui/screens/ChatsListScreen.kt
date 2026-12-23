package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatListItem
import com.example.data.ChatRoom
import com.example.data.TimeFormatter
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.DeliveryCheckIcon
import com.example.ui.components.EncryptedBadge
import com.example.ui.components.NetworkStatusBanner
import com.example.ui.components.NexoAvatar
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextSecondary
import com.example.viewmodel.NetworkQuality

@Composable
fun ChatsListScreen(
    currentUserId: String,
    profile: UserProfile?,
    chatsState: UiState<List<ChatListItem>>,
    networkQuality: NetworkQuality,
    lowDataMode: Boolean,
    pendingRequestCount: Int,
    onOpenChat: (ChatRoom) -> Unit,
    onGoToFriends: () -> Unit,
    onCodeCopied: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                        ObsidianBg,
                        ObsidianBg
                    ),
                    endY = 480f
                )
            )
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Nexo",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.width(10.dp))
                    EncryptedBadge()
                }
                if (profile != null && profile.friendCode.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(profile.friendCode))
                                onCodeCopied()
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tu ID: ${profile.friendCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copiar tu código",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            if (profile != null) {
                NexoAvatar(
                    name = profile.displayName.ifBlank { "N" },
                    avatarBase64 = profile.avatarBase64,
                    photoUrl = profile.photoUrl,
                    colorHex = profile.avatarColorHex,
                    size = 44.dp,
                    showOnlineDot = true,
                    isOnline = networkQuality != NetworkQuality.OFFLINE
                )
            }
        }

        // Network quality banner when slow/offline
        NetworkStatusBanner(
            quality = networkQuality,
            lowDataMode = lowDataMode,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        )

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar conversación o código…", color = ObsidianTextMuted) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Buscar",
                    tint = ObsidianTextMuted
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ObsidianSurfaceElevated,
                unfocusedContainerColor = ObsidianSurface,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                unfocusedBorderColor = ObsidianBorder.copy(alpha = 0.7f),
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("chats_search_input")
        )

        // Pending request shortcut banner
        if (pendingRequestCount > 0) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clickable { onGoToFriends() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (pendingRequestCount == 1) "Tienes 1 solicitud de amistad nueva"
                        else "Tienes $pendingRequestCount solicitudes de amistad nuevas",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Ver",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Chat list content
        when (chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = chatsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val filtered = remember(chatsState.data, searchQuery) {
                    if (searchQuery.isBlank()) chatsState.data
                    else {
                        val q = searchQuery.trim().lowercase()
                        chatsState.data.filter { item ->
                            item.room.peerName(currentUserId).lowercase().contains(q) ||
                                item.room.peerCode(currentUserId).lowercase().contains(q) ||
                                item.lastPreview.lowercase().contains(q)
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyChatsState(onGoToFriends = onGoToFriends)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.room.id }) { item ->
                            ChatRowCard(
                                currentUserId = currentUserId,
                                item = item,
                                onClick = { onOpenChat(item.room) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatRowCard(
    currentUserId: String,
    item: ChatListItem,
    onClick: () -> Unit
) {
    val room = item.room
    val peerName = room.peerName(currentUserId)
    val peerTyping = room.peerTyping(currentUserId)
    val unread = room.unreadFor(currentUserId)
    val sentByMe = room.lastMessageSenderId == currentUserId

    Surface(
        color = ObsidianSurfaceElevated.copy(alpha = 0.72f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (unread > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                else ObsidianBorder.copy(alpha = 0.45f),
                shape = RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("chat_item_${room.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexoAvatar(
                name = peerName,
                avatarBase64 = item.peerAvatarB64,
                photoUrl = room.peerPhoto(currentUserId),
                colorHex = room.peerColor(currentUserId),
                size = 52.dp,
                showOnlineDot = true,
                isOnline = item.peerOnline
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = TimeFormatter.chatListTime(room.lastMessageAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread > 0) MaterialTheme.colorScheme.primary else ObsidianTextMuted
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sentByMe && !peerTyping && room.lastMessageType != "empty" && room.lastMessageType != "deleted") {
                        DeliveryCheckIcon(status = room.lastMessageStatus, size = 16.dp)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = if (peerTyping) "escribiendo…" else item.lastPreview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (peerTyping || unread > 0) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = when {
                            peerTyping -> MaterialTheme.colorScheme.primary
                            unread > 0 -> MaterialTheme.colorScheme.onSurface
                            else -> ObsidianTextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unread > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unread > 99) "99+" else unread.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatsState(onGoToFriends: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_chats_1797977668714),
            contentDescription = "Sin chats todavía",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(190.dp)
                .clip(RoundedCornerShape(28.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Aún no tienes chats",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Comparte tu código único NX con un amigo o ingresa el suyo en la pestaña Amigos para empezar a chatear cifrado.",
            style = MaterialTheme.typography.bodyMedium,
            color = ObsidianTextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onGoToFriends,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .height(50.dp)
                .testTag("empty_go_friends_button")
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Agregar amigo por código", style = MaterialTheme.typography.labelLarge)
        }
    }
}
