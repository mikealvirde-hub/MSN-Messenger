package com.msnmessenger.app

import androidx.compose.ui.graphics.Color

enum class UserStatus(val label: String, val colorHex: Long) {
    ONLINE("Disponible", 0xFF49C943),
    BUSY("Ocupado", 0xFFE84545),
    AWAY("Ausente", 0xFFF5A623),
    OFFLINE("Sin conexión", 0xFF9AA5B1);

    fun color(): Color = Color(colorHex)
}

enum class NetworkMode {
    WIFI,
    CELLULAR,
    OFFLINE
}

data class MediaCompressionProfile(
    val maxImageDimension: Int,
    val webpQuality: Int,
    val maxVideoBytes: Long,
    val badgeText: String
)

enum class MessageType {
    TEXT,
    NUDGE,
    WINK,
    IMAGE,
    VIDEO
}

data class MsnUser(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val status: UserStatus = UserStatus.ONLINE,
    val personalMessage: String = "",
    val avatarBase64: String = "",
    val avatarEmoji: String = "🐻",
    val textColorHex: Long = 0xFF1A2B3C
)

data class FriendRequest(
    val fromUid: String = "",
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val fromAvatarEmoji: String = "🐻",
    val timestamp: Long = System.currentTimeMillis()
)

data class GlobalAlert(
    val id: String = "",
    val fromUid: String = "",
    val fromDisplayName: String = "",
    val type: String = "NUDGE",
    val winkId: String = "",
    val previewText: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: String = "",
    val senderId: String = "",
    val text: String = "",
    val type: MessageType = MessageType.TEXT,
    val winkId: String = "",
    val mediaData: String = "",
    val mediaSizeKb: Int = 0,
    val textColorHex: Long = 0xFF1A2B3C,
    val timestamp: Long = System.currentTimeMillis()
)

data class WinkItem(
    val id: String,
    val emoji: String,
    val title: String,
    val category: String,
    val phrase: String,
    val accentHex: Long
)

object WinkCatalog {
    val all: List<WinkItem> = listOf(
        // Cariño
        WinkItem("te_amo", "❤️", "Te amo", "Cariño", "¡Te amo muchísimo!", 0xFFE63963),
        WinkItem("te_quiero", "🥰", "Te quiero mucho", "Cariño", "¡Te quiero muchísimo!", 0xFFF06292),
        WinkItem("beso", "😘", "Beso volado", "Cariño", "¡Un beso gigante para ti!", 0xFFD81B60),
        WinkItem("abrazo", "🤗", "Abrazo fuerte", "Cariño", "¡Te mando un abrazo enorme!", 0xFFFF8A65),
        // Saludos
        WinkItem("buen_dia", "☀️", "Buen día", "Saludos", "¡Que tengas un excelente día!", 0xFFF5A623),
        WinkItem("buenas_noches", "🌙", "Buenas noches", "Saludos", "¡Descansa, dulces sueños!", 0xFF3949AB),
        WinkItem("hasta_manana", "👋", "Hasta mañana", "Saludos", "¡Nos vemos mañana!", 0xFF1E88E5),
        WinkItem("gracias", "🙏", "Gracias", "Saludos", "¡Muchas gracias de corazón!", 0xFF00897B),
        // Emociones
        WinkItem("risa", "😂", "Jajaja", "Emociones", "¡No puedo parar de reír!", 0xFFFFB300),
        WinkItem("sorpresa", "😮", "¡Wow!", "Emociones", "¡No me lo puedo creer!", 0xFF8E24AA),
        WinkItem("enojado", "😤", "Enojado", "Emociones", "¡Grrr! ¡Qué coraje!", 0xFFE53935),
        WinkItem("triste", "😢", "Te extraño", "Emociones", "¡Ya te extraño por aquí!", 0xFF5C6BC0),
        // Celebración
        WinkItem("fiesta", "🎉", "¡Fiesta!", "Celebración", "¡A celebrar en grande!", 0xFF43A047),
        WinkItem("aplausos", "👏", "Aplausos", "Celebración", "¡Bravo, excelente trabajo!", 0xFF00ACC1),
        WinkItem("estrella", "⭐", "¡Genial!", "Celebración", "¡Eres una estrella!", 0xFFFDD835),
        WinkItem("guitarra", "🎸", "¡Rock!", "Celebración", "¡Sube el volumen!", 0xFF6D4C41)
    )

    val categories: List<String> = listOf("Cariño", "Saludos", "Emociones", "Celebración")

    fun findById(id: String): WinkItem? = all.firstOrNull { it.id == id }
}

object ClassicAssets {
    val avatarEmojis = listOf("🦆", "🌴", "🐶", "♟️", "🦋", "🐻")
    val emoticons = listOf("😊", "😂", "😉", "😍", "😎", "😮", "😢", "😡", "❤️", "👍", "🎵", "🌟")
    val textColors = listOf(
        0xFF1A2B3C,
        0xFF0D6EC4,
        0xFF15803D,
        0xFFB91C1C,
        0xFF7E22CE,
        0xFFC2410C
    )
}
