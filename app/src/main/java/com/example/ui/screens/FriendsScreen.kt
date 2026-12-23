package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DirectoryEntry
import com.example.data.FriendRequest
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.media.MediaUtils
import com.example.ui.components.NexoAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.StatusOnlineGreen
import com.example.viewmodel.FriendSearchState

@Composable
fun FriendsScreen(
    currentUserId: String,
    profile: UserProfile?,
    searchState: FriendSearchState,
    requestsState: UiState<List<FriendRequest>>,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSendRequest: (DirectoryEntry) -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onDeclineRequest: (String) -> Unit,
    onCancelRequest: (String) -> Unit,
    onOpenFriendChat: (FriendRequest) -> Unit,
    onCodeCopied: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val allRequests = (requestsState as? UiState.Success)?.data ?: emptyList()
    val incomingPending = allRequests.filter { it.status == "pending" && it.toUid == currentUserId }
    val outgoingPending = allRequests.filter { it.status == "pending" && it.fromUid == currentUserId }
    val acceptedFriends = allRequests.filter { it.status == "accepted" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Amigos",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Comparte tu código único o agrega a otros usuarios por su ID.",
                style = MaterialTheme.typography.bodyMedium,
                color = ObsidianTextSecondary
            )
        }

        // My Unique Friend Code Hero Card
        item {
            val myCode = profile?.friendCode?.ifBlank { "NX-······" } ?: "NX-······"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                ObsidianSurfaceElevated
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "TU CÓDIGO ÚNICO DE NEXO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = myCode,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                            fontSize = 32.sp,
                            letterSpacing = 2.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("my_friend_code_text")
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Envía este ID a tus amigos para que puedan encontrarte y mandarte solicitud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTextSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (profile != null && profile.friendCode.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(profile.friendCode))
                                    onCodeCopied()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_code_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copiar ID")
                        }
                        OutlinedButton(
                            onClick = {
                                if (profile != null && profile.friendCode.isNotBlank()) {
                                    MediaUtils.shareText(
                                        context,
                                        "¡Agrégamé en Nexo! Mi código único cifrado es: ${profile.friendCode}"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_code_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Compartir")
                        }
                    }
                }
            }
        }

        // Search friend by ID card
        item {
            Surface(
                color = ObsidianSurfaceElevated,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianBorder.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Buscar amigo por código",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchState.query,
                            onValueChange = onQueryChange,
                            placeholder = { Text("Ej: NX-4K9M2P", color = ObsidianTextMuted) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                                letterSpacing = 1.sp
                            ),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianSurface,
                                unfocusedContainerColor = ObsidianSurface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ObsidianBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("friend_code_search_input")
                        )
                        Button(
                            onClick = onSearch,
                            enabled = !searchState.searching,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("search_friend_button")
                        ) {
                            if (searchState.searching) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.Search, contentDescription = "Buscar")
                            }
                        }
                    }

                    AnimatedVisibility(visible = searchState.error != null) {
                        Text(
                            text = searchState.error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    AnimatedVisibility(visible = searchState.notFound) {
                        Text(
                            text = "No se encontró ninguna persona con ese código. Revisa que esté bien escrito.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTextSecondary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    AnimatedVisibility(visible = searchState.result != null) {
                        val found = searchState.result
                        if (found != null) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexoAvatar(
                                        name = found.displayName,
                                        avatarBase64 = found.avatarBase64,
                                        photoUrl = found.photoUrl,
                                        colorHex = found.avatarColorHex,
                                        size = 48.dp,
                                        showOnlineDot = true,
                                        isOnline = found.onlineStatus == "online"
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = found.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = found.friendCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (found.bio.isNotBlank()) {
                                            Text(
                                                text = found.bio,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ObsidianTextSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (found.userId != currentUserId) {
                                        Button(
                                            onClick = { onSendRequest(found) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("send_friend_request_button")
                                        ) {
                                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Agregar")
                                        }
                                    } else {
                                        Text(
                                            text = "Tú",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ObsidianTextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Incoming Friend Requests
        if (incomingPending.isNotEmpty()) {
            item {
                Text(
                    text = "Solicitudes recibidas (${incomingPending.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(incomingPending, key = { "in_${it.id}" }) { req ->
                Surface(
                    color = ObsidianSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexoAvatar(
                            name = req.fromName,
                            avatarBase64 = req.fromAvatarB64,
                            photoUrl = req.fromPhotoUrl,
                            colorHex = req.fromAvatarColor,
                            size = 46.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = req.fromName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = req.fromCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onDeclineRequest(req.id) },
                            modifier = Modifier.testTag("decline_request_${req.id}")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Rechazar", tint = DangerRed)
                        }
                        IconButton(
                            onClick = { onAcceptRequest(req) },
                            modifier = Modifier.testTag("accept_request_${req.id}")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Aceptar", tint = StatusOnlineGreen)
                        }
                    }
                }
            }
        }

        // Outgoing Pending Requests
        if (outgoingPending.isNotEmpty()) {
            item {
                Text(
                    text = "Enviadas (${outgoingPending.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ObsidianTextSecondary
                )
            }
            items(outgoingPending, key = { "out_${it.id}" }) { req ->
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexoAvatar(
                            name = req.toName,
                            avatarBase64 = req.toAvatarB64,
                            photoUrl = req.toPhotoUrl,
                            colorHex = req.toAvatarColor,
                            size = 42.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.toName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Pendiente · ${req.toCode}", style = MaterialTheme.typography.bodySmall, color = ObsidianTextMuted)
                        }
                        IconButton(onClick = { onCancelRequest(req.id) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancelar solicitud", tint = ObsidianTextMuted)
                        }
                    }
                }
            }
        }

        // Accepted Friends List
        item {
            Text(
                text = "Mis amigos (${acceptedFriends.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (acceptedFriends.isEmpty()) {
            item {
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Cuando tú o un amigo acepten una solicitud, aparecerá aquí para chatear y llamar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ObsidianTextSecondary,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(acceptedFriends, key = { "fr_${it.id}" }) { req ->
                val iAmFrom = req.fromUid == currentUserId
                val friendName = if (iAmFrom) req.toName else req.fromName
                val friendCode = if (iAmFrom) req.toCode else req.fromCode
                val friendAvatar = if (iAmFrom) req.toAvatarB64 else req.fromAvatarB64
                val friendPhoto = if (iAmFrom) req.toPhotoUrl else req.fromPhotoUrl
                val friendColor = if (iAmFrom) req.toAvatarColor else req.fromAvatarColor

                Surface(
                    color = ObsidianSurfaceElevated.copy(alpha = 0.72f),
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
                            name = friendName,
                            avatarBase64 = friendAvatar,
                            photoUrl = friendPhoto,
                            colorHex = friendColor,
                            size = 46.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friendName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(friendCode, style = MaterialTheme.typography.labelSmall, color = ObsidianTextSecondary)
                        }
                        IconButton(
                            onClick = { onOpenFriendChat(req) },
                            modifier = Modifier.testTag("open_friend_chat_${req.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubble,
                                contentDescription = "Chatear con $friendName",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
