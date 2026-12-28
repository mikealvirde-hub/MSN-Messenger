package com.msnmessenger.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.UUID

class FirebaseSyncManager(private val context: Context) {

    companion object {
        const val DATABASE_URL = "https://msn-messenger-75a78-default-rtdb.firebaseio.com"
    }

    private var activeChatRef: DatabaseReference? = null
    private var activeChatListener: ChildEventListener? = null

    private var friendReqRef: DatabaseReference? = null
    private var friendReqListener: ValueEventListener? = null

    private var myContactsRef: DatabaseReference? = null
    private var myContactsListener: ValueEventListener? = null

    private var alertsRef: DatabaseReference? = null
    private var alertsListener: ChildEventListener? = null

    private val contactListeners = mutableMapOf<String, Pair<DatabaseReference, ValueEventListener>>()

    val isCloudConfigured: Boolean
        get() = try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }

    private fun rootRef(): DatabaseReference {
        return FirebaseDatabase.getInstance(DATABASE_URL).reference
    }

    fun signInOrRegister(
        username: String,
        password: String,
        displayName: String,
        status: UserStatus,
        avatarBase64: String,
        avatarEmoji: String,
        isRegistration: Boolean,
        onResult: (user: MsnUser?, error: String?) -> Unit
    ) {
        val cleanUser = username.trim().lowercase().replace("@", "").replace(" ", "")
        if (!isCloudConfigured) {
            onResult(null, "Firebase no está configurado en esta compilación")
            return
        }

        val email = "$cleanUser@msnmessenger.app"
        val safePassword = if (password.length >= 6) password else password.padEnd(6, '0')
        val auth = FirebaseAuth.getInstance()

        val task = if (isRegistration) {
            auth.createUserWithEmailAndPassword(email, safePassword)
        } else {
            auth.signInWithEmailAndPassword(email, safePassword)
        }

        task.addOnSuccessListener { res ->
            val uid = res.user?.uid
            if (uid == null) {
                onResult(null, "No se obtuvo el identificador de usuario")
                return@addOnSuccessListener
            }

            if (isRegistration) {
                val created = MsnUser(
                    uid = uid,
                    username = cleanUser,
                    displayName = displayName,
                    status = status,
                    avatarBase64 = avatarBase64,
                    avatarEmoji = avatarEmoji
                )
                syncUserProfile(uid, cleanUser, displayName, status, "", avatarBase64, avatarEmoji)
                onResult(created, null)
            } else {
                // Restore existing user profile from Firebase so displayName & avatar aren't lost on re-login
                rootRef().child("users").child(uid).get()
                    .addOnSuccessListener { snap ->
                        val restored = if (snap.exists()) {
                            parseUserSnapshot(uid, cleanUser, displayName, snap).copy(status = status)
                        } else {
                            MsnUser(
                                uid = uid,
                                username = cleanUser,
                                displayName = displayName,
                                status = status,
                                avatarBase64 = avatarBase64,
                                avatarEmoji = avatarEmoji
                            )
                        }
                        syncUserProfile(
                            restored.uid,
                            restored.username,
                            restored.displayName,
                            restored.status,
                            restored.personalMessage,
                            restored.avatarBase64,
                            restored.avatarEmoji
                        )
                        onResult(restored, null)
                    }
                    .addOnFailureListener {
                        val fallback = MsnUser(
                            uid = uid,
                            username = cleanUser,
                            displayName = displayName,
                            status = status,
                            avatarBase64 = avatarBase64,
                            avatarEmoji = avatarEmoji
                        )
                        syncUserProfile(uid, cleanUser, displayName, status, "", avatarBase64, avatarEmoji)
                        onResult(fallback, null)
                    }
            }
        }.addOnFailureListener { ex ->
            onResult(null, ex.localizedMessage ?: "No se pudo conectar con Firebase")
        }
    }

    fun syncUserProfile(
        uid: String,
        username: String,
        displayName: String,
        status: UserStatus,
        personalMessage: String,
        avatarBase64: String = "",
        avatarEmoji: String = "🐻"
    ) {
        if (!isCloudConfigured || uid.startsWith("local_")) return
        try {
            val db = rootRef()
            val profileMap = mapOf(
                "uid" to uid,
                "username" to username,
                "displayName" to displayName,
                "status" to status.name,
                "personalMessage" to personalMessage,
                "avatarBase64" to avatarBase64,
                "avatarEmoji" to avatarEmoji
            )
            db.child("users").child(uid).updateChildren(profileMap)
            db.child("usernames").child(username).setValue(uid)
            db.child("users").child(uid).child("status").onDisconnect().setValue(UserStatus.OFFLINE.name)
        } catch (_: Exception) {
            // Mantiene operación estable
        }
    }

    fun sendFriendRequest(
        myUser: MsnUser,
        targetUsername: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val clean = targetUsername.trim().lowercase().replace("@", "").replace(" ", "")
        if (clean.length < 3) {
            onResult(false, "Escribe un @usuario válido")
            return
        }
        if (clean == myUser.username.lowercase()) {
            onResult(false, "No puedes enviarte solicitud a ti mismo")
            return
        }
        if (!isCloudConfigured) {
            onResult(false, "Sin conexión a Firebase")
            return
        }

        val db = rootRef()
        db.child("usernames").child(clean).get()
            .addOnSuccessListener { snap ->
                val targetUid = snap.getValue(String::class.java)
                if (targetUid.isNullOrBlank()) {
                    onResult(false, "El usuario @$clean no existe")
                    return@addOnSuccessListener
                }
                if (targetUid == myUser.uid) {
                    onResult(false, "No puedes agregarte a ti mismo")
                    return@addOnSuccessListener
                }

                val reqPayload = mapOf(
                    "fromUid" to myUser.uid,
                    "fromUsername" to myUser.username,
                    "fromDisplayName" to myUser.displayName,
                    "fromAvatarEmoji" to myUser.avatarEmoji,
                    "timestamp" to System.currentTimeMillis()
                )
                db.child("friend_requests").child(targetUid).child(myUser.uid)
                    .setValue(reqPayload)
                    .addOnSuccessListener {
                        pushGlobalAlert(
                            targetUid = targetUid,
                            alert = GlobalAlert(
                                id = UUID.randomUUID().toString(),
                                fromUid = myUser.uid,
                                fromDisplayName = myUser.displayName,
                                type = "FRIEND_REQUEST"
                            )
                        )
                        onResult(true, "Solicitud de amistad enviada a @$clean")
                    }
                    .addOnFailureListener { ex ->
                        onResult(false, ex.localizedMessage ?: "No se pudo enviar la solicitud")
                    }
            }
            .addOnFailureListener { ex ->
                onResult(false, ex.localizedMessage ?: "Error al buscar @$clean")
            }
    }

    fun observeFriendRequests(myUid: String, onRequestsChanged: (List<FriendRequest>) -> Unit) {
        stopObservingFriendRequests()
        if (!isCloudConfigured || myUid.startsWith("local_")) return

        val ref = rootRef().child("friend_requests").child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<FriendRequest>()
                for (child in snapshot.children) {
                    val fromUid = child.child("fromUid").getValue(String::class.java) ?: child.key ?: continue
                    val fromUsername = child.child("fromUsername").getValue(String::class.java) ?: ""
                    val fromDisplayName = child.child("fromDisplayName").getValue(String::class.java) ?: fromUsername
                    val fromAvatarEmoji = child.child("fromAvatarEmoji").getValue(String::class.java) ?: "🐻"
                    val timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L
                    list.add(
                        FriendRequest(
                            fromUid = fromUid,
                            fromUsername = fromUsername,
                            fromDisplayName = fromDisplayName,
                            fromAvatarEmoji = fromAvatarEmoji,
                            timestamp = timestamp
                        )
                    )
                }
                onRequestsChanged(list.sortedByDescending { it.timestamp })
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        friendReqRef = ref
        friendReqListener = listener
    }

    fun stopObservingFriendRequests() {
        val ref = friendReqRef
        val listener = friendReqListener
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
        friendReqRef = null
        friendReqListener = null
    }

    fun acceptFriendRequest(
        myUser: MsnUser,
        request: FriendRequest,
        onComplete: (Boolean) -> Unit
    ) {
        if (!isCloudConfigured) {
            onComplete(false)
            return
        }
        val db = rootRef()
        val now = System.currentTimeMillis()
        db.child("user_contacts").child(myUser.uid).child(request.fromUid).setValue(now)
        db.child("user_contacts").child(request.fromUid).child(myUser.uid).setValue(now)
        db.child("friend_requests").child(myUser.uid).child(request.fromUid).removeValue()
            .addOnSuccessListener {
                pushGlobalAlert(
                    targetUid = request.fromUid,
                    alert = GlobalAlert(
                        id = UUID.randomUUID().toString(),
                        fromUid = myUser.uid,
                        fromDisplayName = myUser.displayName,
                        type = "FRIEND_ACCEPTED"
                    )
                )
                onComplete(true)
            }
            .addOnFailureListener {
                onComplete(false)
            }
    }

    fun rejectFriendRequest(myUid: String, fromUid: String) {
        if (!isCloudConfigured) return
        rootRef().child("friend_requests").child(myUid).child(fromUid).removeValue()
    }

    fun observeMyContactUids(myUid: String, onContactUidsChanged: (List<String>) -> Unit) {
        stopObservingMyContactUids()
        if (!isCloudConfigured || myUid.startsWith("local_")) return

        val ref = rootRef().child("user_contacts").child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val uids = snapshot.children.mapNotNull { it.key }
                onContactUidsChanged(uids)
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        myContactsRef = ref
        myContactsListener = listener
    }

    fun stopObservingMyContactUids() {
        val ref = myContactsRef
        val listener = myContactsListener
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
        myContactsRef = null
        myContactsListener = null
    }

    fun observeContact(contactUid: String, onUpdate: (MsnUser) -> Unit) {
        if (!isCloudConfigured || contactUid.startsWith("local_") || contactUid.startsWith("contact_")) return
        if (contactListeners.containsKey(contactUid)) return

        val ref = rootRef().child("users").child(contactUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return
                val uname = snapshot.child("username").getValue(String::class.java) ?: ""
                val dname = snapshot.child("displayName").getValue(String::class.java) ?: uname
                onUpdate(parseUserSnapshot(contactUid, uname, dname, snapshot))
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        contactListeners[contactUid] = ref to listener
    }

    fun stopObservingAllContacts() {
        contactListeners.values.forEach { (ref, listener) ->
            ref.removeEventListener(listener)
        }
        contactListeners.clear()
    }

    fun pushGlobalAlert(targetUid: String, alert: GlobalAlert) {
        if (!isCloudConfigured || targetUid.startsWith("local_") || targetUid.startsWith("contact_")) return
        try {
            val payload = mapOf(
                "id" to alert.id,
                "fromUid" to alert.fromUid,
                "fromDisplayName" to alert.fromDisplayName,
                "type" to alert.type,
                "winkId" to alert.winkId,
                "previewText" to alert.previewText,
                "timestamp" to alert.timestamp
            )
            rootRef().child("alerts").child(targetUid).child(alert.id).setValue(payload)
        } catch (_: Exception) {
            // Ignorado
        }
    }

    fun observeGlobalAlerts(myUid: String, onAlertReceived: (GlobalAlert) -> Unit) {
        stopObservingGlobalAlerts()
        if (!isCloudConfigured || myUid.startsWith("local_")) return

        val ref = rootRef().child("alerts").child(myUid)
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                if (!MsnAppState.isAppInForeground) return

                val id = snapshot.child("id").getValue(String::class.java) ?: snapshot.key ?: return
                val fromUid = snapshot.child("fromUid").getValue(String::class.java) ?: ""
                val fromDisplayName = snapshot.child("fromDisplayName").getValue(String::class.java) ?: "Contacto"
                val type = snapshot.child("type").getValue(String::class.java) ?: "MESSAGE"
                val winkId = snapshot.child("winkId").getValue(String::class.java) ?: ""
                val previewText = snapshot.child("previewText").getValue(String::class.java) ?: ""
                val timestamp = snapshot.child("timestamp").getValue(Long::class.java) ?: System.currentTimeMillis()

                snapshot.ref.removeValue()

                onAlertReceived(
                    GlobalAlert(
                        id = id,
                        fromUid = fromUid,
                        fromDisplayName = fromDisplayName,
                        type = type,
                        winkId = winkId,
                        previewText = previewText,
                        timestamp = timestamp
                    )
                )
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addChildEventListener(listener)
        alertsRef = ref
        alertsListener = listener
    }

    fun stopObservingGlobalAlerts() {
        val ref = alertsRef
        val listener = alertsListener
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
        alertsRef = null
        alertsListener = null
    }

    fun startListeningChat(
        myUid: String,
        peerUid: String,
        onIncomingMessage: (ChatMessage) -> Unit
    ) {
        stopListeningChat()
        if (!isCloudConfigured || myUid.startsWith("local_") || peerUid.startsWith("local_") || peerUid.startsWith("contact_")) {
            return
        }

        val chatId = buildChatId(myUid, peerUid)
        val ref = rootRef().child("chats").child(chatId).child("messages")
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val id = snapshot.child("id").getValue(String::class.java) ?: snapshot.key ?: return
                val senderId = snapshot.child("senderId").getValue(String::class.java) ?: ""
                val text = snapshot.child("text").getValue(String::class.java) ?: ""
                val typeStr = snapshot.child("type").getValue(String::class.java) ?: MessageType.TEXT.name
                val winkId = snapshot.child("winkId").getValue(String::class.java) ?: ""
                val mediaData = snapshot.child("mediaData").getValue(String::class.java) ?: ""
                val mediaSizeKb = snapshot.child("mediaSizeKb").getValue(Int::class.java) ?: 0
                val textColorHex = snapshot.child("textColorHex").getValue(Long::class.java) ?: 0xFF1A2B3C
                val timestamp = snapshot.child("timestamp").getValue(Long::class.java) ?: System.currentTimeMillis()

                val msg = ChatMessage(
                    id = id,
                    senderId = senderId,
                    text = text,
                    type = runCatching { MessageType.valueOf(typeStr) }.getOrDefault(MessageType.TEXT),
                    winkId = winkId,
                    mediaData = mediaData,
                    mediaSizeKb = mediaSizeKb,
                    textColorHex = textColorHex,
                    timestamp = timestamp
                )
                onIncomingMessage(msg)
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) = Unit
        }

        ref.addChildEventListener(listener)
        activeChatRef = ref
        activeChatListener = listener
    }

    fun stopListeningChat() {
        val ref = activeChatRef
        val listener = activeChatListener
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
        activeChatRef = null
        activeChatListener = null
    }

    fun pushMessage(myUid: String, peerUid: String, message: ChatMessage) {
        if (!isCloudConfigured || myUid.startsWith("local_") || peerUid.startsWith("local_") || peerUid.startsWith("contact_")) {
            return
        }
        try {
            val chatId = buildChatId(myUid, peerUid)
            val db = rootRef()
            val payload = mapOf(
                "id" to message.id,
                "senderId" to message.senderId,
                "text" to message.text,
                "type" to message.type.name,
                "winkId" to message.winkId,
                "mediaData" to message.mediaData,
                "mediaSizeKb" to message.mediaSizeKb,
                "textColorHex" to message.textColorHex,
                "timestamp" to message.timestamp
            )
            db.child("chats").child(chatId).child("messages").child(message.id).setValue(payload)
        } catch (_: Exception) {
            // Respaldo local ya guardado
        }
    }

    fun stopAllListeners() {
        stopListeningChat()
        stopObservingFriendRequests()
        stopObservingMyContactUids()
        stopObservingGlobalAlerts()
        stopObservingAllContacts()
    }

    fun signOut(uid: String) {
        stopAllListeners()
        if (!isCloudConfigured) return
        try {
            if (!uid.startsWith("local_")) {
                rootRef().child("users").child(uid).child("status").setValue(UserStatus.OFFLINE.name)
            }
            FirebaseAuth.getInstance().signOut()
        } catch (_: Exception) {
            // Ignorado
        }
    }

    private fun buildChatId(uidA: String, uidB: String): String {
        return if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"
    }

    private fun parseUserSnapshot(
        uid: String,
        fallbackUsername: String,
        fallbackDisplayName: String,
        snapshot: DataSnapshot
    ): MsnUser {
        val statusStr = snapshot.child("status").getValue(String::class.java) ?: UserStatus.OFFLINE.name
        return MsnUser(
            uid = uid,
            username = snapshot.child("username").getValue(String::class.java) ?: fallbackUsername,
            displayName = snapshot.child("displayName").getValue(String::class.java) ?: fallbackDisplayName,
            status = runCatching { UserStatus.valueOf(statusStr) }.getOrDefault(UserStatus.OFFLINE),
            personalMessage = snapshot.child("personalMessage").getValue(String::class.java) ?: "",
            avatarBase64 = snapshot.child("avatarBase64").getValue(String::class.java) ?: "",
            avatarEmoji = snapshot.child("avatarEmoji").getValue(String::class.java) ?: "🦆"
        )
    }
}
