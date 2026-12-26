package com.msnmessenger.app

import android.net.Uri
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : ComponentActivity() {

    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var localStore: LocalStore
    private lateinit var soundEngine: SoundAndNudgeEngine
    private lateinit var firebaseSync: FirebaseSyncManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        networkMonitor = NetworkMonitor(this)
        networkMonitor.start()

        localStore = LocalStore(this)
        soundEngine = SoundAndNudgeEngine(this)
        firebaseSync = FirebaseSyncManager(this)

        setContent {
            MsnTheme {
                MsnRootApp(
                    networkMonitor = networkMonitor,
                    localStore = localStore,
                    soundEngine = soundEngine,
                    firebaseSync = firebaseSync
                )
            }
        }
    }

    override fun onDestroy() {
        firebaseSync.stopListeningChat()
        firebaseSync.stopObservingAllContacts()
        networkMonitor.stop()
        super.onDestroy()
    }
}

@Composable
private fun MsnRootApp(
    networkMonitor: NetworkMonitor,
    localStore: LocalStore,
    soundEngine: SoundAndNudgeEngine,
    firebaseSync: FirebaseSyncManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val networkMode by networkMonitor.networkMode.collectAsState()

    var currentUser by remember { mutableStateOf(localStore.loadUser()) }
    var draftAvatarBase64 by remember { mutableStateOf("") }
    var draftAvatarEmoji by remember { mutableStateOf("🐻") }
    var loginError by remember { mutableStateOf<String?>(null) }

    var contacts by remember { mutableStateOf(localStore.loadContacts()) }
    var activeChatContact by remember { mutableStateOf<MsnUser?>(null) }
    var activeMessages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var loginBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(loginBanner) {
        if (loginBanner != null) {
            delay(3200L)
            loginBanner = null
        }
    }

    // Observe real-time status & profile changes for all saved contacts
    LaunchedEffect(contacts.map { it.uid }) {
        contacts.forEach { contact ->
            firebaseSync.observeContact(contact.uid) { updatedContact ->
                val prev = contacts.firstOrNull { it.uid == updatedContact.uid }
                if (prev != null && prev.status == UserStatus.OFFLINE && updatedContact.status != UserStatus.OFFLINE) {
                    soundEngine.playLoginChime()
                    loginBanner = "${updatedContact.displayName} acaba de iniciar sesión"
                }
                val nextList = contacts.map { if (it.uid == updatedContact.uid) updatedContact else it }
                contacts = nextList
                localStore.saveContacts(nextList)
                if (activeChatContact?.uid == updatedContact.uid) {
                    activeChatContact = updatedContact
                }
            }
        }
    }

    // Real-time chat listener when a conversation is open
    val user = currentUser
    val chatPeer = activeChatContact

    DisposableEffect(user?.uid, chatPeer?.uid) {
        if (user != null && chatPeer != null) {
            firebaseSync.startListeningChat(user.uid, chatPeer.uid) { incoming ->
                if (activeMessages.none { it.id == incoming.id }) {
                    val updated = (activeMessages + incoming).sortedBy { it.timestamp }
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)
                    if (incoming.senderId != user.uid) {
                        when (incoming.type) {
                            MessageType.NUDGE -> soundEngine.triggerNudge()
                            MessageType.WINK -> soundEngine.playWinkSound(incoming.winkId)
                            else -> soundEngine.playMessagePop()
                        }
                    }
                }
            }
        }
        onDispose {
            firebaseSync.stopListeningChat()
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
                    ) { uid, err ->
                        if (uid != null) {
                            val loggedUser = MsnUser(
                                uid = uid,
                                username = username,
                                displayName = displayName,
                                status = status,
                                avatarBase64 = draftAvatarBase64,
                                avatarEmoji = draftAvatarEmoji
                            )
                            currentUser = loggedUser
                            localStore.saveUser(loggedUser)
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
                onBack = { activeChatContact = null },
                onSendText = { text, colorHex ->
                    val msg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        senderId = user.uid,
                        text = text,
                        type = MessageType.TEXT,
                        textColorHex = colorHex
                    )
                    val updated = activeMessages + msg
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)
                    firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                    soundEngine.playMessagePop()
                },
                onSendNudge = {
                    val msg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        senderId = user.uid,
                        text = "${user.displayName} ha enviado un zumbido",
                        type = MessageType.NUDGE
                    )
                    val updated = activeMessages + msg
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)
                    firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                    soundEngine.triggerNudge()
                },
                onReplayWinkSound = { wink -> soundEngine.playWinkSound(wink.id) },
                onSendWink = { wink ->
                    val msg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        senderId = user.uid,
                        text = wink.title,
                        type = MessageType.WINK,
                        winkId = wink.id
                    )
                    val updated = activeMessages + msg
                    activeMessages = updated
                    localStore.saveMessages(chatPeer.uid, updated)
                    firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
                    soundEngine.playWinkSound(wink.id)
                },
                onSendImage = { uri ->
                    scope.launch {
                        val processed = withContext(Dispatchers.IO) {
                            MediaCompressor.compressChatImage(context, uri, networkMode)
                        }
                        if (processed != null) {
                            val msg = ChatMessage(
                                id = UUID.randomUUID().toString(),
                                senderId = user.uid,
                                type = MessageType.IMAGE,
                                mediaData = processed.payload,
                                mediaSizeKb = processed.sizeKb
                            )
                            val updated = activeMessages + msg
                            activeMessages = updated
                            localStore.saveMessages(chatPeer.uid, updated)
                            firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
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
                            val msg = ChatMessage(
                                id = UUID.randomUUID().toString(),
                                senderId = user.uid,
                                type = MessageType.VIDEO,
                                mediaData = processed.payload,
                                mediaSizeKb = processed.sizeKb
                            )
                            val updated = activeMessages + msg
                            activeMessages = updated
                            localStore.saveMessages(chatPeer.uid, updated)
                            firebaseSync.pushMessage(user.uid, chatPeer.uid, msg)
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
                networkMode = networkMode,
                loginBannerText = loginBanner,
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
                onAddContact = { username, displayName ->
                    firebaseSync.findUserByUsername(username, displayName) { found, err ->
                        if (found != null) {
                            if (contacts.none { it.uid == found.uid }) {
                                val updatedList = contacts + found
                                contacts = updatedList
                                localStore.saveContacts(updatedList)
                                soundEngine.playLoginChime()
                                loginBanner = "${found.displayName} agregado a tus contactos"
                            } else {
                                Toast.makeText(context, "Ese contacto ya está en tu lista", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, err ?: "Usuario no encontrado", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onOpenChat = { selected ->
                    activeMessages = localStore.loadMessages(selected.uid)
                    activeChatContact = selected
                },
                onSignOut = {
                    firebaseSync.signOut(user.uid)
                    localStore.clearSession()
                    currentUser = null
                    activeChatContact = null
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
