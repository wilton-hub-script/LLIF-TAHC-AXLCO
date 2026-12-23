package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.ChatRoom
import com.example.data.NexoRepository
import com.example.data.UiState
import com.example.data.UserPreferencesRepository
import com.example.notifications.NotificationHelper
import com.example.security.CryptoManager
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallHistoryScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NexoTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianTextMuted
import com.example.viewmodel.NexoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class NexoTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CHATS("Chats", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "tab_chats"),
    FRIENDS("Amigos", Icons.Rounded.Group, Icons.Outlined.Group, "tab_friends"),
    CALLS("Llamadas", Icons.Rounded.Call, Icons.Outlined.Call, "tab_calls"),
    SETTINGS("Ajustes", Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NexoRoot()
        }
    }
}

@Composable
private fun NexoRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        NexoTheme {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedNexoApp(
                currentUserId = uid,
                credentialManager = credentialManager
            )
        }
    }
}

@Composable
private fun AuthenticatedNexoApp(
    currentUserId: String,
    credentialManager: CredentialManager
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val viewModel: NexoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val crypto = CryptoManager(app)
                val repo = NexoRepository(db, crypto)
                val prefs = UserPreferencesRepository(app)
                val notifier = NotificationHelper(app)
                NexoViewModel(repo, crypto, prefs, notifier, app.applicationContext, currentUserId)
            }
        }
    )

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val friendRequestsState by viewModel.friendRequestsState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val searchState by viewModel.friendSearch.collectAsStateWithLifecycle()
    val networkQuality by viewModel.networkQuality.collectAsStateWithLifecycle()
    val activeChatId by viewModel.activeChatId.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val sendingMedia by viewModel.sendingMedia.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val peerEntries by viewModel.peerEntries.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(NexoTab.CHATS) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val chatsList = (chatsState as? UiState.Success)?.data ?: emptyList()
    val totalUnread = chatsList.sumOf { it.room.unreadFor(currentUserId).toInt() }
    val pendingRequestCount = ((friendRequestsState as? UiState.Success)?.data ?: emptyList())
        .count { it.status == "pending" && it.toUid == currentUserId }

    val openRoom: ChatRoom? = activeChatId?.let { id ->
        chatsList.firstOrNull { it.room.id == id }?.room
    }

    NexoTheme(
        accentTheme = preferences.accentTheme,
        bubbleStyle = preferences.bubbleStyle,
        wallpaper = preferences.chatWallpaper,
        fontScale = preferences.fontScale
    ) {
        Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
            val currentCall = activeCall
            when {
                currentCall != null -> {
                    ActiveCallScreen(
                        currentUserId = currentUserId,
                        call = currentCall,
                        onAccept = { viewModel.acceptCall(currentCall) },
                        onEnd = { viewModel.declineOrEndCall(currentCall) },
                        onQualityChange = { mode -> viewModel.setActiveCallQuality(currentCall, mode) }
                    )
                }

                openRoom != null -> {
                    val peerCode = openRoom.peerCode(currentUserId)
                    val peerEntry = peerEntries[peerCode]
                    ChatRoomScreen(
                        currentUserId = currentUserId,
                        room = openRoom,
                        peerOnline = peerEntry?.onlineStatus == "online",
                        peerAvatarB64 = peerEntry?.avatarBase64.orEmpty(),
                        messagesState = messagesState,
                        preferences = preferences,
                        networkQuality = networkQuality,
                        mediaState = mediaState,
                        sendingMedia = sendingMedia,
                        safetyNumber = viewModel.getSafetyNumber(openRoom),
                        loadMediaBytes = { msg -> viewModel.getDecryptedMediaBytes(openRoom, msg) },
                        onBack = { viewModel.closeChat(openRoom) },
                        onDraftChange = { viewModel.onDraftChanged(openRoom, it) },
                        onSendText = { viewModel.sendTextMessage(openRoom, it) },
                        onSendImage = { viewModel.sendImageFromUri(openRoom, it) },
                        onSendFile = { viewModel.sendFileFromUri(openRoom, it) },
                        onStartVoiceRecording = { viewModel.startVoiceRecording() },
                        onStopAndSendVoice = { viewModel.stopAndSendVoiceRecording(openRoom) },
                        onCancelVoice = { viewModel.cancelVoiceRecording() },
                        onToggleVoicePlay = { viewModel.toggleVoicePlayback(openRoom, it) },
                        onDownloadFile = { viewModel.downloadAndSaveFile(openRoom, it) },
                        onDeleteForEveryone = { viewModel.deleteMessageForEveryone(openRoom, it) },
                        onStartVoiceCall = { viewModel.startCall(openRoom, isVideo = false) },
                        onStartVideoCall = { viewModel.startCall(openRoom, isVideo = true) }
                    )
                }

                else -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useNavRail = maxWidth >= 600.dp

                        Scaffold(
                            containerColor = ObsidianBg,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (!useNavRail) {
                                    NavigationBar(
                                        containerColor = ObsidianSurface,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        NexoTab.entries.forEach { tab ->
                                            val selected = selectedTab == tab
                                            val badgeCount = when (tab) {
                                                NexoTab.CHATS -> totalUnread
                                                NexoTab.FRIENDS -> pendingRequestCount
                                                else -> 0
                                            }
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { selectedTab = tab },
                                                icon = {
                                                    TabIconWithBadge(tab, selected, badgeCount)
                                                },
                                                label = { Text(tab.label) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                                    unselectedIconColor = ObsidianTextMuted,
                                                    unselectedTextColor = ObsidianTextMuted
                                                ),
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                if (useNavRail) {
                                    NavigationRail(containerColor = ObsidianSurface) {
                                        NexoTab.entries.forEach { tab ->
                                            val selected = selectedTab == tab
                                            val badgeCount = when (tab) {
                                                NexoTab.CHATS -> totalUnread
                                                NexoTab.FRIENDS -> pendingRequestCount
                                                else -> 0
                                            }
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { selectedTab = tab },
                                                icon = { TabIconWithBadge(tab, selected, badgeCount) },
                                                label = { Text(tab.label) }
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (selectedTab) {
                                        NexoTab.CHATS -> ChatsListScreen(
                                            currentUserId = currentUserId,
                                            profile = profile,
                                            chatsState = chatsState,
                                            networkQuality = networkQuality,
                                            lowDataMode = preferences.lowBandwidthMode,
                                            pendingRequestCount = pendingRequestCount,
                                            onOpenChat = { room -> viewModel.openChat(room) },
                                            onGoToFriends = { selectedTab = NexoTab.FRIENDS },
                                            onCodeCopied = {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Código copiado al portapapeles")
                                                }
                                            }
                                        )

                                        NexoTab.FRIENDS -> FriendsScreen(
                                            currentUserId = currentUserId,
                                            profile = profile,
                                            searchState = searchState,
                                            requestsState = friendRequestsState,
                                            onQueryChange = { viewModel.onFriendQueryChanged(it) },
                                            onSearch = { viewModel.searchFriendByCode() },
                                            onSendRequest = { viewModel.sendFriendRequest(it) },
                                            onAcceptRequest = { req ->
                                                viewModel.acceptFriendRequest(req) { chatId ->
                                                    chatsList.firstOrNull { it.room.id == chatId }?.let {
                                                        viewModel.openChat(it.room)
                                                    } ?: run { selectedTab = NexoTab.CHATS }
                                                }
                                            },
                                            onDeclineRequest = { viewModel.declineFriendRequest(it) },
                                            onCancelRequest = { viewModel.cancelFriendRequest(it) },
                                            onOpenFriendChat = { req ->
                                                viewModel.openOrCreateChatFromFriend(req) { chatId ->
                                                    chatsList.firstOrNull { it.room.id == chatId }?.let {
                                                        viewModel.openChat(it.room)
                                                    } ?: run { selectedTab = NexoTab.CHATS }
                                                }
                                            },
                                            onCodeCopied = {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Código copiado al portapapeles")
                                                }
                                            }
                                        )

                                        NexoTab.CALLS -> CallHistoryScreen(
                                            currentUserId = currentUserId,
                                            callsState = callsState,
                                            chats = chatsList,
                                            onCallBack = { room, isVideo ->
                                                viewModel.startCall(room, isVideo)
                                            }
                                        )

                                        NexoTab.SETTINGS -> SettingsScreen(
                                            profile = profile,
                                            preferences = preferences,
                                            onUpdateProfile = { name, bio, avatar, color ->
                                                viewModel.updateProfile(name, bio, avatar, color)
                                            },
                                            onPickAvatarUri = { uri, cb -> viewModel.setAvatarFromUri(uri, cb) },
                                            onAccentChange = { viewModel.setAccentTheme(it) },
                                            onBubbleStyleChange = { viewModel.setBubbleStyle(it) },
                                            onSoundChange = { viewModel.setNotificationSound(it) },
                                            onWallpaperChange = { viewModel.setChatWallpaper(it) },
                                            onNotificationsToggle = { viewModel.setNotificationsEnabled(it) },
                                            onVibrationToggle = { viewModel.setVibrationEnabled(it) },
                                            onReadReceiptsToggle = { viewModel.setReadReceiptsEnabled(it) },
                                            onTypingToggle = { viewModel.setTypingIndicatorEnabled(it) },
                                            onLowBandwidthToggle = { viewModel.setLowBandwidthMode(it) },
                                            onCallQualityChange = { viewModel.setCallQualityMode(it) },
                                            onFontScaleChange = { viewModel.setFontScale(it) },
                                            onSendWithEnterToggle = { viewModel.setSendWithEnter(it) },
                                            onSignOut = {
                                                signOutUser(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onBeforeSignOut = { viewModel.goOfflineBeforeSignOut() }
                                                )
                                            }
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
}

@Composable
private fun TabIconWithBadge(tab: NexoTab, selected: Boolean, badgeCount: Int) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            }
        ) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
