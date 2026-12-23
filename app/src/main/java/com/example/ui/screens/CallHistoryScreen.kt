package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CallSession
import com.example.data.ChatListItem
import com.example.data.ChatRoom
import com.example.data.TimeFormatter
import com.example.data.UiState
import com.example.ui.components.NexoAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.StatusOnlineGreen

@Composable
fun CallHistoryScreen(
    currentUserId: String,
    callsState: UiState<List<CallSession>>,
    chats: List<ChatListItem>,
    onCallBack: (ChatRoom, Boolean) -> Unit
) {
    val calls = (callsState as? UiState.Success)?.data ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Text(
            text = "Llamadas",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Historial de llamadas de voz y videollamadas cifradas.",
            style = MaterialTheme.typography.bodyMedium,
            color = ObsidianTextSecondary
        )
        Spacer(Modifier.height(16.dp))

        if (calls.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                    color = ObsidianSurfaceElevated,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Sin llamadas recientes",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Abre cualquier conversación y toca el icono de llamada o videollamada para conectar en alta calidad.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTextSecondary
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(calls, key = { it.id }) { call ->
                    val outgoing = call.outgoingFrom(currentUserId)
                    val missed = call.status == "missed" || call.status == "declined"
                    val isVideo = call.callType == "video"
                    val peerName = call.peerName(currentUserId)
                    val room = chats.firstOrNull { it.room.id == call.chatId }?.room
                    val statusIcon = when {
                        missed -> Icons.Rounded.CallMissed
                        outgoing -> Icons.AutoMirrored.Rounded.CallMade
                        else -> Icons.AutoMirrored.Rounded.CallReceived
                    }
                    val statusColor = when {
                        missed -> DangerRed
                        outgoing -> MaterialTheme.colorScheme.primary
                        else -> StatusOnlineGreen
                    }
                    val qualityBadge = when (call.qualityMode) {
                        "hd" -> "HD"
                        "low_bandwidth" -> "Eco"
                        else -> "Est."
                    }

                    Surface(
                        color = ObsidianSurfaceElevated.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ObsidianBorder.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexoAvatar(
                                name = peerName,
                                size = 46.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = peerName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = qualityBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = buildString {
                                            append(if (outgoing) "Saliente" else "Entrante")
                                            append(" · ")
                                            append(TimeFormatter.chatListTime(call.createdAt))
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ObsidianTextMuted
                                    )
                                }
                            }
                            if (room != null) {
                                IconButton(onClick = { onCallBack(room, isVideo) }) {
                                    Icon(
                                        imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                        contentDescription = "Volver a llamar",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
