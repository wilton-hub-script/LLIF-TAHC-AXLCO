package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.media.MediaUtils
import com.example.ui.theme.CheckGray
import com.example.ui.theme.CheckReadBlue
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusOnlineGreen
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.NetworkQuality

@Composable
fun NexoAvatar(
    name: String,
    avatarBase64: String = "",
    photoUrl: String = "",
    colorHex: String = "#00E5C3",
    size: Dp = 48.dp,
    showOnlineDot: Boolean = false,
    isOnline: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fallbackColor = remember(colorHex) {
        runCatching { Color(android.graphics.Color.parseColor(colorHex)) }.getOrDefault(Color(0xFF00E5C3))
    }
    val bitmap = remember(avatarBase64) {
        if (avatarBase64.isNotBlank()) MediaUtils.decodeBase64Bitmap(avatarBase64) else null
    }
    val initial = remember(name) {
        name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "N"
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(fallbackColor.copy(alpha = 0.85f), fallbackColor.copy(alpha = 0.35f))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Foto de $name",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                photoUrl.isNotBlank() -> {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "Foto de $name",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = ObsidianBg
                        )
                    )
                }
            }
        }

        if (showOnlineDot) {
            val dotSize = (size * 0.27f).coerceIn(10.dp, 14.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(ObsidianBg)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) StatusOnlineGreen else Color(0xFF475569))
            )
        }
    }
}

@Composable
fun DeliveryCheckIcon(
    status: String,
    tintOverride: Color? = null,
    size: Dp = 16.dp
) {
    val icon = when (status) {
        "read", "delivered" -> Icons.Rounded.DoneAll
        else -> Icons.Rounded.Check
    }
    val tint = tintOverride ?: when (status) {
        "read" -> CheckReadBlue
        else -> CheckGray
    }
    val desc = when (status) {
        "read" -> "Leído"
        "delivered" -> "Entregado"
        else -> "Enviado"
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = Modifier.size(size)
    )
}

@Composable
fun NetworkStatusBanner(
    quality: NetworkQuality,
    lowDataMode: Boolean,
    modifier: Modifier = Modifier
) {
    if (quality == NetworkQuality.GOOD && !lowDataMode) return

    val (bg, fg, icon, text) = when {
        quality == NetworkQuality.OFFLINE -> Quad(
            DangerRed.copy(alpha = 0.16f),
            DangerRed,
            Icons.Rounded.SignalWifiOff,
            "Sin conexión · Los mensajes se enviarán automáticamente al volver"
        )
        quality == NetworkQuality.SLOW -> Quad(
            WarningAmber.copy(alpha = 0.16f),
            WarningAmber,
            Icons.Rounded.Speed,
            "Conexión lenta · Compresión inteligente activa"
        )
        else -> Quad(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.primary,
            Icons.Rounded.Speed,
            "Modo datos lentos activo · Ahorro de red"
        )
    }

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = fg
            )
        }
    }
}

@Composable
fun EncryptedBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(99.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Cifrado de extremo a extremo",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "E2EE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
