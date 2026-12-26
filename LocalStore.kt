package com.msnmessenger.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalStore(context: Context) {

    private val prefs = context.getSharedPreferences("msn_messenger_local", Context.MODE_PRIVATE)

    fun saveUser(user: MsnUser) {
        val obj = JSONObject().apply {
            put("uid", user.uid)
            put("username", user.username)
            put("displayName", user.displayName)
            put("status", user.status.name)
            put("personalMessage", user.personalMessage)
            put("avatarBase64", user.avatarBase64)
            put("avatarEmoji", user.avatarEmoji)
            put("textColorHex", user.textColorHex)
        }
        prefs.edit().putString("current_user", obj.toString()).apply()
    }

    fun loadUser(): MsnUser? {
        val raw = prefs.getString("current_user", null) ?: return null
        return try {
            val obj = JSONObject(raw)
            MsnUser(
                uid = obj.optString("uid"),
                username = obj.optString("username"),
                displayName = obj.optString("displayName"),
                status = runCatching { UserStatus.valueOf(obj.optString("status")) }
                    .getOrDefault(UserStatus.ONLINE),
                personalMessage = obj.optString("personalMessage"),
                avatarBase64 = obj.optString("avatarBase64"),
                avatarEmoji = obj.optString("avatarEmoji", "🐻"),
                textColorHex = obj.optLong("textColorHex", 0xFF1A2B3C)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clearSession() {
        prefs.edit().remove("current_user").apply()
    }

    fun saveContacts(contacts: List<MsnUser>) {
        val arr = JSONArray()
        contacts.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("uid", c.uid)
                    put("username", c.username)
                    put("displayName", c.displayName)
                    put("status", c.status.name)
                    put("personalMessage", c.personalMessage)
                    put("avatarBase64", c.avatarBase64)
                    put("avatarEmoji", c.avatarEmoji)
                }
            )
        }
        prefs.edit().putString("contacts_list", arr.toString()).apply()
    }

    fun loadContacts(): List<MsnUser> {
        val raw = prefs.getString("contacts_list", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<MsnUser>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    MsnUser(
                        uid = obj.optString("uid"),
                        username = obj.optString("username"),
                        displayName = obj.optString("displayName"),
                        status = runCatching { UserStatus.valueOf(obj.optString("status")) }
                            .getOrDefault(UserStatus.OFFLINE),
                        personalMessage = obj.optString("personalMessage"),
                        avatarBase64 = obj.optString("avatarBase64"),
                        avatarEmoji = obj.optString("avatarEmoji", "🦆")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMessages(contactId: String, messages: List<ChatMessage>) {
        val arr = JSONArray()
        messages.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("senderId", m.senderId)
                    put("text", m.text)
                    put("type", m.type.name)
                    put("winkId", m.winkId)
                    put("mediaData", m.mediaData)
                    put("mediaSizeKb", m.mediaSizeKb)
                    put("textColorHex", m.textColorHex)
                    put("timestamp", m.timestamp)
                }
            )
        }
        prefs.edit().putString("chat_$contactId", arr.toString()).apply()
    }

    fun loadMessages(contactId: String): List<ChatMessage> {
        val raw = prefs.getString("chat_$contactId", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ChatMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ChatMessage(
                        id = obj.optString("id"),
                        senderId = obj.optString("senderId"),
                        text = obj.optString("text"),
                        type = runCatching { MessageType.valueOf(obj.optString("type")) }
                            .getOrDefault(MessageType.TEXT),
                        winkId = obj.optString("winkId"),
                        mediaData = obj.optString("mediaData"),
                        mediaSizeKb = obj.optInt("mediaSizeKb", 0),
                        textColorHex = obj.optLong("textColorHex", 0xFF1A2B3C),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
