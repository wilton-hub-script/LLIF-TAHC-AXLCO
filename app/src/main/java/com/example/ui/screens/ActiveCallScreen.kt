package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CallSession
import com.example.media.MediaUtils
import com.example.ui.components.NexoAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.StatusOnlineGreen
import kotlinx.coroutines.delay

@Composable
fun ActiveCallScreen(
    currentUserId: String,
    call: CallSession,
    onAccept: () -> Unit,
    onEnd: () -> Unit,
    onQualityChange: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isVideo = call.callType == "video"
    val isIncomingRinging = call.status == "ringing" && call.calleeId == currentUserId

    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var cameraEnabled by remember { mutableStateOf(isVideo) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPerm = results[Manifest.permission.CAMERA] == true || hasCameraPerm
    }

    LaunchedEffect(isVideo) {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (isVideo && !hasCameraPerm) {
            needed.add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        }
    }

    LaunchedEffect(call.status) {
        if (call.status == "accepted") {
            while (true) {
                delay(1000L)
                elapsedSec += 1
            }
        }
    }

    BackHandler(onBack = onEnd)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        ObsidianBg,
                        Color(0xFF05080F)
                    )
                )
            )
    ) {
        // Real CameraX live preview when video call & camera active
        if (isVideo && cameraEnabled && hasCameraPerm) {
            CameraPreviewLayer(
                useFrontCamera = useFrontCamera,
                lifecycleOwner = lifecycleOwner,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top E2EE & Quality Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Señal cifrada", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }

                // Quality switcher: HD / Est. / Eco
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf("hd" to "HD", "balanced" to "Est.", "low_bandwidth" to "Eco").forEach { (key, label) ->
                        val active = call.qualityMode == key
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.clickable { onQualityChange(key) }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (active) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(48.dp))

            // Caller / Callee Info
            if (!isVideo || !cameraEnabled || !hasCameraPerm) {
                NexoAvatar(
                    name = call.peerName(currentUserId),
                    size = 112.dp
                )
                Spacer(Modifier.height(20.dp))
            }

            Text(
                text = call.peerName(currentUserId),
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    isIncomingRinging -> if (isVideo) "Videollamada entrante…" else "Llamada entrante…"
                    call.status == "ringing" -> "Llamando…"
                    call.status == "accepted" -> "En llamada · ${MediaUtils.formatDuration(elapsedSec * 1000L)}"
                    else -> "Finalizando…"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (call.status == "accepted") StatusOnlineGreen else Color.White.copy(alpha = 0.82f)
            )

            Spacer(Modifier.weight(1f))

            if (isVideo && !hasCameraPerm) {
                Surface(
                    color = ObsidianSurfaceElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Text(
                        text = "Concede permiso de cámara para activar la vista previa de video HD.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTextSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Call Actions
            if (isIncomingRinging) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CallCircleButton(
                        icon = Icons.Rounded.CallEnd,
                        label = "Rechazar",
                        background = DangerRed,
                        onClick = onEnd,
                        testTag = "decline_call_button"
                    )
                    CallCircleButton(
                        icon = Icons.Rounded.Call,
                        label = "Aceptar",
                        background = StatusOnlineGreen,
                        onClick = onAccept,
                        testTag = "accept_call_button"
                    )
                }
            } else {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(32.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { muted = !muted }) {
                            Icon(
                                imageVector = if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (muted) "Activar micrófono" else "Silenciar",
                                tint = if (muted) DangerRed else Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(onClick = { speakerOn = !speakerOn }) {
                            Icon(
                                imageVector = if (speakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = "Altavoz",
                                tint = if (speakerOn) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        if (isVideo) {
                            IconButton(onClick = { cameraEnabled = !cameraEnabled }) {
                                Icon(
                                    imageVector = if (cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                    contentDescription = "Cámara",
                                    tint = if (cameraEnabled) Color.White else DangerRed,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            IconButton(onClick = { useFrontCamera = !useFrontCamera }) {
                                Icon(
                                    imageVector = Icons.Rounded.Cameraswitch,
                                    contentDescription = "Cambiar cámara",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Surface(
                            color = DangerRed,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .clickable { onEnd() }
                                .testTag("end_call_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = "Colgar", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallCircleButton(
    icon: ImageVector,
    label: String,
    background: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            color = background,
            shape = CircleShape,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun CameraPreviewLayer(
    useFrontCamera: Boolean,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewView = remember { PreviewView(context) }

    DisposableEffect(useFrontCamera, lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
            }
        }, executor)

        onDispose {
            runCatching { future.get().unbindAll() }
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}
