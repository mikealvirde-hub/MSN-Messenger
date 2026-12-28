package com.msnmessenger.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : ComponentActivity() {

    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var localStore: LocalStore
    private lateinit var soundEngine: SoundAndNudgeEngine
    private lateinit var firebaseSync: FirebaseSyncManager

    private val pendingOpenChatUid = MutableStateFlow<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (localStore.loadUser() != null) {
            MsnBackgroundService.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Create system notification channels immediately so Android enables the Notifications toggle
        NotificationHelper.ensureChannels(this)
        requestNotificationPermissionIfNeeded()

        networkMonitor = NetworkMonitor(this)
        networkMonitor.start()

        localStore = LocalStore(this)
        soundEngine = SoundAndNudgeEngine(this)
        firebaseSync = FirebaseSyncManager(this)

        handleLaunchIntent(intent)

        if (localStore.loadUser() != null) {
            MsnBackgroundService.start(this)
        }

        setContent {
            MsnTheme {
                MsnRootApp(
                    networkMonitor = networkMonitor,
                    localStore = localStore,
                    soundEngine = soundEngine,
                    firebaseSync = firebaseSync,
                    pendingOpenChatUidFlow = pendingOpenChatUid
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        MsnAppState.isAppInForeground = true
    }

    override fun onStop() {
        MsnAppState.isAppInForeground = false
        super.onStop()
    }

    override fun onDestroy() {
        MsnAppState.isAppInForeground = false
        firebaseSync.stopAllListeners()
        networkMonitor.stop()
        super.onDestroy()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val uid = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_CHAT_UID)
        if (!uid.isNullOrBlank()) {
            pendingOpenChatUid.value = uid
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun MsnRootApp(
    networkMonitor: NetworkMonitor,
    localStore: LocalStore,
    soundEngine: SoundAndNudgeEngine,
    firebaseSync: FirebaseSyncManager,
    pendingOpenChatUidFlow: MutableStateFlow<String?>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val networkMode by networkMonitor.networkMode.collectAsState()
    val pendingOpenChatUid by pendingOpenChatUidFlow.collectAsState()

    var currentUser by remember { mutableStateOf(localStore.loadUser()) }
    var draftAvatarBase64 by remember { mutableStateOf("") }
    var draftAvatarEmoji by remember { mutableStateOf("🐻") }
    var loginError by remember { mutableStateOf<String?>(null) }

    var contacts by remember { mutableStateOf(localStore.loadContacts()) }
    var syncedContactUids by remember { mutableStateOf<List<String>>(emptyList()) }
    var friendRequests by remember { mutableStateOf<List<FriendRequest>>(emptyList()) }

    var activeChatContact by remember { mutableStateOf<MsnUser?>(null) }
    var activeMessages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var incomingWinkTrigger by remember { mutableStateOf<Pair<String, WinkItem>?>(null) }
    var incomingNudgeTrigger by remember { mutableStateOf<String?>(null) }

    var showAvatarDialog by remember { mutableStateOf(false) }
    var loginBanner by remember { mutableStateOf<String?>(null) }
    var globalNudgeBanner by remember { mutableStateOf<Pair<String, String>?>(null) }

    val user = currentUser
    val chatPeer = activeChatContact

    LaunchedEffect(loginBanner) {
        if (loginBanner != null) {
            delay(3500L)
            loginBanner = null
        }
    }

    // Open specific chat directly when user taps a system notification
    LaunchedEffect(pendingOpenChatUid, contacts) {
        val targetUid = pendingOpenChatUid
        if (!targetUid.isNullOrBlank() && user != null) {
            val targetContact = contacts.firstOrNull { it.uid == targetUid }
            if (targetContact != null) {
                activeMessages = localStore.loadMessages(targetContact.uid)
                activeChatContact = targetContact
                pendingOpenChatUidFlow.value = null
            }
        }
    }

    // Global real-time listeners active while user is logged in (foreground)
    DisposableEffect(user?.uid) {
        if (user != null) {
            MsnBackgroundService.start(context)

            firebaseSync.syncUserProfile(
                user.uid,
                user.username,
                user.displayName,
                user.status,
                user.personalMessage,
                user.avatarBase64,
                user.avatarEmoji
            )

            firebaseSync.observeFriendRequests(user.uid) { reqs ->
                friendRequests = reqs
            }

            firebaseSync.observeMyContactUids(user.uid) { uids ->
                syncedContactUids = uids
            }

            firebaseSync.observeGlobalAlerts(user.uid) { alert ->
                when (alert.type) {
                    "NUDGE" -> {
                        soundEngine.triggerNudge()
                        if (activeChatContact?.uid == alert.fromUid) {
                            incomingNudgeTrigger = alert.id
                        } else {
                            globalNudgeBanner = alert.fromUid to alert.fromDisplayName
                        }
                    }
                    "FRIEND_REQUEST" -> {
                        soundEngine.playFriendRequestChime()
                        loginBanner = "Nueva solicitud de amistad de ${alert.fromDisplayName}"
                    }
                    "FRIEND_ACCEPTED" -> {
                        soundEngine.playLoginChime()
                        loginBanner = "${alert.fromDisplayName} aceptó tu solicitud"
                    }
                    "WINK" -> {
                        if (activeChatContact?.uid != alert.fromUid) {
                            soundEngine.playWinkSound(alert.winkId)
                            val w = WinkCatalog.findById(alert.winkId)
                            loginBanner = "${alert.fromDisplayName}: ${w?.emoji ?: "✨"} ${w?.title ?: "Guiño"}"
                        }
                    }
                    "IMAGE" -> {
                        if (activeChatContact?.uid != alert.fromUid) {
                            soundEngine.playMessagePop()
                            loginBanner = "${alert.fromDisplayName} te envió una foto 📷"
                        }
                    }
                    "VIDEO" -> {
                        if (activeChatContact?.uid != alert.fromUid) {
                            soundEngine.playMessagePop()
                            loginBanner = "${alert.fromDisplayName} te envió un video 🎥"
                        }
                    }
                    else -> {
                        if (activeChatContact?.uid != alert.fromUid) {
                            soundEngine.playMessagePop()
                            val snippet = alert.previewText.ifBlank { "Nuevo mensaje" }
                            loginBanner = "${alert.fromDisplayName}: $snippet"
                        }
                    }
                }
            }
        }
        onDispose {
            firebaseSync.stopObservingFriendRequests()
            firebaseSync.stopObservingMyContactUids()
            firebaseSync.stopObservingGlobalAlerts()
        }
    }

    LaunchedEffect(syncedContactUids) {
        val allowedSet = syncedContactUids.toSet()
        if (syncedContactUids.isNotEmpty()) {
            val cleaned = contacts.filter { allowedSet.contains(it.uid) }
            if (cleaned.size != contacts.size) {
                contacts = cleaned
                localStore.saveContacts(cleaned)
            }
        }

        syncedContactUids.forEach { contactUid ->
            firebaseSync.observeContact(contactUid) { updatedContact ->
                val prev = contacts.firstOrNull { it.uid == updatedContact.uid }
                if (prev != null && prev.status == UserStatus.OFFLINE && updatedContact.status != UserStatus.OFFLINE) {
                    soundEngine.playLoginChime()
                    loginBanner = "${updatedContact.displayName} acaba de iniciar sesión"
                }
                val nextList = if (prev == null) {
                    contacts + updatedContact
                } else {
                    contacts.map { if (it.uid == updatedContact.uid) updatedContact else it }
                }
                contacts = nextList
                localStore.saveContacts(nextList)
                if (activeChatContact?.uid == updatedContact.uid) {
                    activeChatContact = updatedContact
                }
            }
        }
    }

    DisposableEffect(user?.uid, chatPeer?.uid) {
        if (user != null && chatPeer != null) {
            val chatOpenedAt = System.currentTimeMillis()
            firebaseSync.startListeningChat(user.uid, chatPeer.uid) { incoming ->
                val isNew = activeMessages.none { it.id == incoming.id }
                if (isNew) {
                    val updated = (activeMessages + incoming).sortedBy { it.timestamp }
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)

                    val isFreshLiveEvent = incoming.timestamp >= (chatOpenedAt - 15_000L)
                    if (incoming.senderId != user.uid && isFreshLiveEvent) {
                        when (incoming.type) {
                            MessageType.NUDGE -> {
                                incomingNudgeTrigger = incoming.id
                                soundEngine.triggerNudge()
                            }
                            MessageType.WINK -> {
                                val wink = WinkCatalog.findById(incoming.winkId)
                                if (wink != null) {
                                    incomingWinkTrigger = incoming.id to wink
                                    soundEngine.playWinkSound(wink.id)
                                }
                            }
                            else -> soundEngine.playMessagePop()
                        }
                    }
                }
            }
        }
        onDispose {
            firebaseSync.stopListeningChat()
            incomingWinkTrigger = null
            incomingNudgeTrigger = null
        }
    }

    val avatarGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    MediaCompressor.compressAvatar(context, uri)
                }
                if (compressed != null) {
                    val u = currentUser
                    if (u != null) {
                        val updated = u.copy(avatarBase64 = compressed)
                        currentUser = updated
                        localStore.saveUser(updated)
                        firebaseSync.syncUserProfile(
                            updated.uid,
                            updated.username,
                            updated.displayName,
                            updated.status,
                            updated.personalMessage,
                            updated.avatarBase64,
                            updated.avatarEmoji
                        )
                    } else {
                        draftAvatarBase64 = compressed
                    }
                }
            }
        }
    }

    when {
        user == null -> {
            LoginScreen(
                avatarBase64 = draftAvatarBase64,
                avatarEmoji = draftAvatarEmoji,
                errorMessage = loginError,
                onOpenAvatarPicker = { showAvatarDialog = true },
                onSubmit = { username, password, displayName, status, isRegister ->
                    loginError = null
                    firebaseSync.signInOrRegister(
                        username = username,
                        password = password,
                        displayName = displayName,
                        status = status,
                        avatarBase64 = draftAvatarBase64,
                        avatarEmoji = draftAvatarEmoji,
                        isRegistration = isRegister
                    ) { loggedUser, err ->
                        if (loggedUser != null) {
                            currentUser = loggedUser
                            localStore.saveUser(loggedUser)
                            MsnBackgroundService.start(context)
                            soundEngine.playLoginChime()
                            loginBanner = "${loggedUser.displayName} ha iniciado sesión"
                        } else {
                            loginError = err
                        }
                    }
                }
            )
        }

        chatPeer != null -> {
            ChatScreen(
                currentUser = user,
                contact = chatPeer,
                messages = activeMessages,
                networkMode = networkMode,
                incomingWinkTrigger = incomingWinkTrigger,
                incomingNudgeTrigger = incomingNudgeTrigger,
                onBack = { activeChatContact = null },
                onSendText = { text, colorHex ->
                    val msgId = UUID.randomUUID().toString()
                    val msg = ChatMessage(
                        id = msgId,
                        senderId = user.uid,
                        text = text,
                        type = MessageType.TEXT,
                        textColorHex = colorHex
                    )
                    val updated = activeMessages + msg
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)
                    firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                    firebaseSync.pushGlobalAlert(
                        targetUid = chatPeer.uid,
                        alert = GlobalAlert(
                            id = msgId,
                            fromUid = user.uid,
                            fromDisplayName = user.displayName,
                            type = "MESSAGE",
                            previewText = text.take(90)
                        )
                    )
                    soundEngine.playMessagePop()
                },
                onSendNudge = {
                    val msgId = UUID.randomUUID().toString()
                    val msg = ChatMessage(
                        id = msgId,
                        senderId = user.uid,
                        text = "${user.displayName} ha enviado un zumbido",
                        type = MessageType.NUDGE
                    )
                    val updated = activeMessages + msg
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)
                    firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                    firebaseSync.pushGlobalAlert(
                        targetUid = chatPeer.uid,
                        alert = GlobalAlert(
                            id = msgId,
                            fromUid = user.uid,
                            fromDisplayName = user.displayName,
                            type = "NUDGE"
                        )
                    )
                    soundEngine.triggerNudge()
                },
                onReplayWinkSound = { wink -> soundEngine.playWinkSound(wink.id) },
                onSendWink = { wink ->
                    val msgId = UUID.randomUUID().toString()
                    val msg = ChatMessage(
                        id = msgId,
                        senderId = user.uid,
                        text = wink.title,
                        type = MessageType.WINK,
                        winkId = wink.id
                    )
                    val updated = activeMessages + msg
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)
                    firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                    firebaseSync.pushGlobalAlert(
                        targetUid = chatPeer.uid,
                        alert = GlobalAlert(
                            id = msgId,
                            fromUid = user.uid,
                            fromDisplayName = user.displayName,
                            type = "WINK",
                            winkId = wink.id
                        )
                    )
                    soundEngine.playWinkSound(wink.id)
                },
                onSendImage = { uri ->
                    scope.launch {
                        val processed = withContext(Dispatchers.IO) {
                            MediaCompressor.compressChatImage(context, uri, networkMode)
                        }
                        if (processed != null) {
                            val msgId = UUID.randomUUID().toString()
                            val msg = ChatMessage(
                                id = msgId,
                                senderId = user.uid,
                                type = MessageType.IMAGE,
                                mediaData = processed.payload,
                                mediaSizeKb = processed.sizeKb
                            )
                            val updated = activeMessages + msg
                            activeMessages = updated
                            localStore.saveMessages(chatPeer.uid, updated)
                            firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                            firebaseSync.pushGlobalAlert(
                                targetUid = chatPeer.uid,
                                alert = GlobalAlert(
                                    id = msgId,
                                    fromUid = user.uid,
                                    fromDisplayName = user.displayName,
                                    type = "IMAGE"
                                )
                            )
                            soundEngine.playMessagePop()
                        }
                    }
                },
                onSendVideo = { uri ->
                    scope.launch {
                        val processed = withContext(Dispatchers.IO) {
                            MediaCompressor.prepareChatVideo(context, uri, networkMode)
                        }
                        if (processed != null) {
                            if (processed.exceededCellularLimit) {
                                Toast.makeText(
                                    context,
                                    "En datos móviles se recomienda enviar videos menores a 6 MB",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            val msgId = UUID.randomUUID().toString()
                            val msg = ChatMessage(
                                id = msgId,
                                senderId = user.uid,
                                type = MessageType.VIDEO,
                                mediaData = processed.payload,
                                mediaSizeKb = processed.sizeKb
                            )
                            val updated = activeMessages + msg
                            activeMessages = updated
                            localStore.saveMessages(chatPeer.uid, updated)
                            firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                            firebaseSync.pushGlobalAlert(
                                targetUid = chatPeer.uid,
                                alert = GlobalAlert(
                                    id = msgId,
                                    fromUid = user.uid,
                                    fromDisplayName = user.displayName,
                                    type = "VIDEO"
                                )
                            )
                            soundEngine.playMessagePop()
                        }
                    }
                }
            )
        }

        else -> {
            ContactsScreen(
                currentUser = user,
                contacts = contacts,
                friendRequests = friendRequests,
                networkMode = networkMode,
                loginBannerText = loginBanner,
                globalNudgeBanner = globalNudgeBanner,
                onDismissNudgeBanner = { globalNudgeBanner = null },
                onOpenChatByUid = { targetUid ->
                    val peer = contacts.firstOrNull { it.uid == targetUid }
                    if (peer != null) {
                        activeMessages = localStore.loadMessages(peer.uid)
                        activeChatContact = peer
                    }
                },
                onOpenAvatarPicker = { showAvatarDialog = true },
                onStatusChange = { newStatus ->
                    val updated = user.copy(status = newStatus)
                    currentUser = updated
                    localStore.saveUser(updated)
                    firebaseSync.syncUserProfile(
                        updated.uid,
                        updated.username,
                        updated.displayName,
                        updated.status,
                        updated.personalMessage,
                        updated.avatarBase64,
                        updated.avatarEmoji
                    )
                },
                onPersonalMessageChange = { newMsg ->
                    val updated = user.copy(personalMessage = newMsg)
                    currentUser = updated
                    localStore.saveUser(updated)
                    firebaseSync.syncUserProfile(
                        updated.uid,
                        updated.username,
                        updated.displayName,
                        updated.status,
                        updated.personalMessage,
                        updated.avatarBase64,
                        updated.avatarEmoji
                    )
                },
                onSendFriendRequest = { targetUsername ->
                    firebaseSync.sendFriendRequest(user, targetUsername) { ok, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        if (ok) {
                            soundEngine.playMessagePop()
                        }
                    }
                },
                onAcceptRequest = { req ->
                    firebaseSync.acceptFriendRequest(user, req) { ok ->
                        if (ok) {
                            soundEngine.playLoginChime()
                            loginBanner = "${req.fromDisplayName} ahora es tu contacto"
                        }
                    }
                },
                onRejectRequest = { req ->
                    firebaseSync.rejectFriendRequest(user.uid, req.fromUid)
                    Toast.makeText(context, "Solicitud rechazada", Toast.LENGTH_SHORT).show()
                },
                onOpenChat = { selected ->
                    if (globalNudgeBanner?.first == selected.uid) {
                        globalNudgeBanner = null
                    }
                    activeMessages = localStore.loadMessages(selected.uid)
                    activeChatContact = selected
                },
                onSignOut = {
                    MsnBackgroundService.stop(context)
                    firebaseSync.signOut(user.uid)
                    localStore.clearSession()
                    currentUser = null
                    activeChatContact = null
                    contacts = emptyList()
                    friendRequests = emptyList()
                    globalNudgeBanner = null
                }
            )
        }
    }

    if (showAvatarDialog) {
        AvatarPickerDialog(
            currentBase64 = currentUser?.avatarBase64 ?: draftAvatarBase64,
            currentEmoji = currentUser?.avatarEmoji ?: draftAvatarEmoji,
            status = currentUser?.status ?: UserStatus.ONLINE,
            onDismiss = { showAvatarDialog = false },
            onPickFromGallery = { avatarGalleryLauncher.launch("image/*") },
            onSelectEmoji = { emoji ->
                val u = currentUser
                if (u != null) {
                    val updated = u.copy(avatarBase64 = "", avatarEmoji = emoji)
                    currentUser = updated
                    localStore.saveUser(updated)
                    firebaseSync.syncUserProfile(
                        updated.uid,
                        updated.username,
                        updated.displayName,
                        updated.status,
                        updated.personalMessage,
                        updated.avatarBase64,
                        updated.avatarEmoji
                    )
                } else {
                    draftAvatarBase64 = ""
                    draftAvatarEmoji = emoji
                }
            },
            onRemovePhoto = {
                val u = currentUser
                if (u != null) {
                    val updated = u.copy(avatarBase64 = "")
                    currentUser = updated
                    localStore.saveUser(updated)
                    firebaseSync.syncUserProfile(
                        updated.uid,
                        updated.username,
                        updated.displayName,
                        updated.status,
                        updated.personalMessage,
                        updated.avatarBase64,
                        updated.avatarEmoji
                    )
                } else {
                    draftAvatarBase64 = ""
                }
            }
        )
    }
}
