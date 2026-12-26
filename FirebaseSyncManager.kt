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

class FirebaseSyncManager(private val context: Context) {

    companion object {
        private const val DATABASE_URL = "https://msn-messenger-75a78-default-rtdb.firebaseio.com"
    }

    private var activeChatRef: DatabaseReference? = null
    private var activeChatListener: ChildEventListener? = null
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
        onResult: (uid: String?, error: String?) -> Unit
    ) {
        val cleanUser = username.trim().lowercase().replace("@", "").replace(" ", "")
        if (!isCloudConfigured) {
            onResult("local_$cleanUser", null)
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
            val uid = res.user?.uid ?: "local_$cleanUser"
            syncUserProfile(uid, cleanUser, displayName, status, "", avatarBase64, avatarEmoji)
            onResult(uid, null)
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
            // Mantiene operación local estable
        }
    }

    fun findUserByUsername(
        username: String,
        fallbackDisplayName: String,
        onResult: (MsnUser?, String?) -> Unit
    ) {
        val clean = username.trim().lowercase().replace("@", "").replace(" ", "")
        if (!isCloudConfigured) {
            onResult(
                MsnUser(
                    uid = "contact_$clean",
                    username = clean,
                    displayName = fallbackDisplayName.ifBlank { clean },
                    status = UserStatus.ONLINE
                ),
                null
            )
            return
        }

        val db = rootRef()
        db.child("usernames").child(clean).get()
            .addOnSuccessListener { snap ->
                val uid = snap.getValue(String::class.java)
                if (uid.isNullOrBlank()) {
                    onResult(null, "No existe el usuario @$clean en MSN Messenger")
                } else {
                    db.child("users").child(uid).get()
                        .addOnSuccessListener { userSnap ->
                            val user = parseUserSnapshot(uid, clean, fallbackDisplayName, userSnap)
                            onResult(user, null)
                        }
                        .addOnFailureListener {
                            onResult(
                                MsnUser(
                                    uid = uid,
                                    username = clean,
                                    displayName = fallbackDisplayName.ifBlank { clean },
                                    status = UserStatus.ONLINE
                                ),
                                null
                            )
                        }
                }
            }
            .addOnFailureListener { ex ->
                onResult(null, ex.localizedMessage ?: "Error al buscar usuario")
            }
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
            // Respaldo local ya guardado en LocalStore
        }
    }

    fun signOut(uid: String) {
        stopListeningChat()
        stopObservingAllContacts()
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
