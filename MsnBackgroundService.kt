package com.msnmessenger.app

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase

object MsnAppState {
    @Volatile
    var isAppInForeground: Boolean = false
}

class MsnBackgroundService : Service() {

    private var alertsRef: DatabaseReference? = null
    private var alertsListener: ChildEventListener? = null
    private var listeningUid: String? = null
    private lateinit var soundEngine: SoundAndNudgeEngine

    override fun onCreate() {
        super.onCreate()
        soundEngine = SoundAndNudgeEngine(applicationContext)
        NotificationHelper.ensureChannels(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val localStore = LocalStore(applicationContext)
        val user = localStore.loadUser()
        if (user == null || user.uid.startsWith("local_")) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = NotificationHelper.buildServiceNotification(applicationContext, user.username)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
            )
        } else {
            startForeground(NotificationHelper.SERVICE_NOTIFICATION_ID, notification)
        }

        attachAlertsListener(user.uid)
        return START_STICKY
    }

    private fun attachAlertsListener(uid: String) {
        if (listeningUid == uid && alertsListener != null) return
        detachAlertsListener()

        val hasFirebase = try {
            FirebaseApp.getApps(applicationContext).isNotEmpty()
        } catch (_: Exception) {
            false
        }
        if (!hasFirebase) return

        val ref = FirebaseDatabase.getInstance(FirebaseSyncManager.DATABASE_URL)
            .reference
            .child("alerts")
            .child(uid)

        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                // If app is open in foreground, MainActivity handles the alert live
                if (MsnAppState.isAppInForeground) return

                val id = snapshot.child("id").getValue(String::class.java) ?: snapshot.key ?: return
                val fromUid = snapshot.child("fromUid").getValue(String::class.java) ?: ""
                val fromDisplayName = snapshot.child("fromDisplayName").getValue(String::class.java) ?: "Contacto"
                val type = snapshot.child("type").getValue(String::class.java) ?: "MESSAGE"
                val winkId = snapshot.child("winkId").getValue(String::class.java) ?: ""
                val previewText = snapshot.child("previewText").getValue(String::class.java) ?: ""
                val timestamp = snapshot.child("timestamp").getValue(Long::class.java) ?: System.currentTimeMillis()

                // Remove after consuming in background so it doesn't duplicate when app opens
                snapshot.ref.removeValue()

                val alert = GlobalAlert(
                    id = id,
                    fromUid = fromUid,
                    fromDisplayName = fromDisplayName,
                    type = type,
                    winkId = winkId,
                    previewText = previewText,
                    timestamp = timestamp
                )

                NotificationHelper.showAlertNotification(applicationContext, alert)

                when (type) {
                    "NUDGE" -> soundEngine.triggerNudge()
                    "WINK" -> soundEngine.playWinkSound(winkId)
                    "FRIEND_REQUEST" -> soundEngine.playFriendRequestChime()
                    "FRIEND_ACCEPTED" -> soundEngine.playLoginChime()
                    else -> soundEngine.playMessagePop()
                }
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) = Unit
        }

        ref.addChildEventListener(listener)
        alertsRef = ref
        alertsListener = listener
        listeningUid = uid
    }

    private fun detachAlertsListener() {
        val ref = alertsRef
        val listener = alertsListener
        if (ref != null && listener != null) {
            ref.removeEventListener(listener)
        }
        alertsRef = null
        alertsListener = null
        listeningUid = null
    }

    override fun onDestroy() {
        detachAlertsListener()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            try {
                val intent = Intent(context, MsnBackgroundService::class.java)
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Evita crasheo si el sistema restringe el arranque en segundo plano
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, MsnBackgroundService::class.java))
            } catch (_: Exception) {
                // Ignorado
            }
        }
    }
}
