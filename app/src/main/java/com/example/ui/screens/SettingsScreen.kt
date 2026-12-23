package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NexoPreferences
import com.example.data.UserProfile
import com.example.ui.components.NexoAvatar
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.AvatarPaletteHex
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaper
import com.example.ui.theme.DangerRed
import com.example.ui.theme.NotificationSound
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile?,
    preferences: NexoPreferences,
    onUpdateProfile: (String, String, String, String) -> Unit,
    onPickAvatarUri: (android.net.Uri, (String) -> Unit) -> Unit,
    onAccentChange: (AccentTheme) -> Unit,
    onBubbleStyleChange: (BubbleStyle) -> Unit,
    onSoundChange: (NotificationSound) -> Unit,
    onWallpaperChange: (ChatWallpaper) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onVibrationToggle: (Boolean) -> Unit,
    onReadReceiptsToggle: (Boolean) -> Unit,
    onTypingToggle: (Boolean) -> Unit,
    onLowBandwidthToggle: (Boolean) -> Unit,
    onCallQualityChange: (String) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onSendWithEnterToggle: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember { mutableStateOf(profile?.displayName.orEmpty()) }
    var bio by remember { mutableStateOf(profile?.bio.orEmpty()) }
    var avatarB64 by remember { mutableStateOf(profile?.avatarBase64.orEmpty()) }
    var avatarColor by remember { mutableStateOf(profile?.avatarColorHex ?: "#00E5C3") }

    LaunchedEffect(profile?.userId, profile?.updatedAt) {
        if (profile != null) {
            name = profile.displayName
            bio = profile.bio
            avatarB64 = profile.avatarBase64
            avatarColor = profile.avatarColorHex.ifBlank { "#00E5C3" }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickAvatarUri(uri) { b64 -> avatarB64 = b64 }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Personaliza tu perfil, colores, burbujas, sonidos y red.",
                style = MaterialTheme.typography.bodyMedium,
                color = ObsidianTextSecondary
            )
        }

        // Profile Customization Card
        item {
            SettingsSectionCard(title = "Mi perfil", icon = Icons.Rounded.CameraAlt) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .clickable {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("edit_avatar_button")
                    ) {
                        NexoAvatar(
                            name = name.ifBlank { "N" },
                            avatarBase64 = avatarB64,
                            photoUrl = profile?.photoUrl.orEmpty(),
                            colorHex = avatarColor,
                            size = 68.dp
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.CameraAlt,
                                contentDescription = "Cambiar foto",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = profile?.friendCode?.ifBlank { "NX-······" } ?: "NX-······",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTextMuted
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(50) },
                    label = { Text("Nombre visible") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ObsidianBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(160) },
                    label = { Text("Estado / Biografía") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ObsidianBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_bio_input")
                )
                Spacer(Modifier.height(10.dp))
                Text("Color del avatar", style = MaterialTheme.typography.bodySmall, color = ObsidianTextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AvatarPaletteHex.forEach { hex ->
                        val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Cyan)
                        val selected = avatarColor.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parsed)
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { avatarColor = hex }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onUpdateProfile(name, bio, avatarB64, avatarColor) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_profile_button")
                ) {
                    Text("Guardar perfil", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Accent Colors Customization
        item {
            SettingsSectionCard(title = "Colores de la interfaz", icon = Icons.Rounded.Palette) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentTheme.entries.forEach { theme ->
                        val selected = preferences.accentTheme == theme
                        Surface(
                            color = if (selected) theme.primaryContainer else ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) theme.primary else ObsidianBorder.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onAccentChange(theme) }
                                .testTag("theme_${theme.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(theme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = theme.onPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = theme.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bubble Style & Wallpaper + Font Scale
        item {
            SettingsSectionCard(title = "Diseño de burbujas y fondo", icon = Icons.Rounded.Style) {
                // Live preview of selected bubble style
                val shape = when (preferences.bubbleStyle) {
                    BubbleStyle.MODERN -> RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
                    BubbleStyle.CAPSULE -> RoundedCornerShape(24.dp)
                    BubbleStyle.ROUNDED -> RoundedCornerShape(14.dp)
                    BubbleStyle.SHARP -> RoundedCornerShape(10.dp, 10.dp, 2.dp, 10.dp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBg)
                        .padding(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clip(shape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        preferences.accentTheme.bubbleOutgoing,
                                        preferences.accentTheme.bubbleOutgoingEnd
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Así se ven tus mensajes ✓✓",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = (14f * preferences.fontScale).sp
                            ),
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BubbleStyle.entries.forEach { style ->
                        val selected = preferences.bubbleStyle == style
                        SelectablePill(
                            label = style.label,
                            selected = selected,
                            onClick = { onBubbleStyleChange(style) },
                            testTag = "bubble_${style.key}"
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Fondo del chat", style = MaterialTheme.typography.bodySmall, color = ObsidianTextSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChatWallpaper.entries.forEach { wp ->
                        SelectablePill(
                            label = wp.label,
                            selected = preferences.chatWallpaper == wp,
                            onClick = { onWallpaperChange(wp) },
                            testTag = "wallpaper_${wp.key}"
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tamaño del texto", style = MaterialTheme.typography.bodySmall, color = ObsidianTextSecondary)
                    Text("${(preferences.fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = preferences.fontScale,
                    onValueChange = onFontScaleChange,
                    valueRange = 0.85f..1.3f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        // Notifications & Sounds
        item {
            SettingsSectionCard(title = "Notificaciones y sonidos", icon = Icons.Rounded.Notifications) {
                SettingsToggleRow(
                    title = "Notificaciones de mensajes",
                    subtitle = "Avisos instantáneos para nuevos chats y llamadas",
                    checked = preferences.notificationsEnabled,
                    onCheckedChange = onNotificationsToggle
                )
                SettingsToggleRow(
                    title = "Vibración",
                    subtitle = "Vibrar al recibir un mensaje nuevo",
                    checked = preferences.vibrationEnabled,
                    onCheckedChange = onVibrationToggle
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sonido de notificación (toca para probar)", style = MaterialTheme.typography.bodySmall, color = ObsidianTextSecondary)
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NotificationSound.entries.forEach { sound ->
                        val selected = preferences.notificationSound == sound
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else ObsidianSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSoundChange(sound) }
                                .testTag("sound_${sound.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sound.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(sound.description, style = MaterialTheme.typography.bodySmall, color = ObsidianTextMuted)
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Seleccionado", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Privacy & E2EE
        item {
            SettingsSectionCard(title = "Privacidad y cifrado", icon = Icons.Rounded.Lock) {
                SettingsToggleRow(
                    title = "Confirmación de lectura",
                    subtitle = "Mostrar el doble check azul cuando leas mensajes",
                    checked = preferences.readReceiptsEnabled,
                    onCheckedChange = onReadReceiptsToggle
                )
                SettingsToggleRow(
                    title = "Indicador «escribiendo…»",
                    subtitle = "Mostrar cuando estés escribiendo en tiempo real",
                    checked = preferences.typingIndicatorEnabled,
                    onCheckedChange = onTypingToggle
                )
                SettingsToggleRow(
                    title = "Enviar con tecla Enter",
                    subtitle = "Atajo rápido desde el teclado",
                    checked = preferences.sendWithEnter,
                    onCheckedChange = onSendWithEnterToggle
                )
            }
        }

        // Slow Internet & Call Quality
        item {
            SettingsSectionCard(title = "Red lenta y calidad", icon = Icons.Rounded.Speed) {
                SettingsToggleRow(
                    title = "Modo datos lentos",
                    subtitle = "Comprime imágenes y audio para ahorrar conexión",
                    checked = preferences.lowBandwidthMode,
                    onCheckedChange = onLowBandwidthToggle
                )
                Spacer(Modifier.height(8.dp))
                Text("Calidad de llamadas predeterminada", style = MaterialTheme.typography.bodySmall, color = ObsidianTextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("hd" to "HD", "balanced" to "Equilibrado", "low_bandwidth" to "Datos bajos").forEach { (k, label) ->
                        SelectablePill(
                            label = label,
                            selected = preferences.callQualityMode == k,
                            onClick = { onCallQualityChange(k) },
                            testTag = "quality_$k"
                        )
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cerrar sesión", style = MaterialTheme.typography.titleSmall)
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        color = ObsidianSurfaceElevated.copy(alpha = 0.78f),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ObsidianTextMuted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else ObsidianSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else ObsidianBorder.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
