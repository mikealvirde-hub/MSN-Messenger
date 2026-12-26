package com.msnmessenger.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object MsnColors {
    val SkyTop = Color(0xFF42B8FF)
    val SkyMid = Color(0xFF1583E6)
    val SkyDeep = Color(0xFF0A5BB5)
    val IceBg = Color(0xFFF1F7FD)
    val CardWhite = Color(0xFFFFFFFF)
    val GlassBorder = Color(0xFFC5DFF5)
    val TextPrimary = Color(0xFF15293D)
    val TextSecondary = Color(0xFF5A738C)
    val NudgeOrange = Color(0xFFFF7043)

    val HeaderGradient = Brush.verticalGradient(
        colors = listOf(SkyTop, SkyMid, SkyDeep)
    )
}

private val MsnLightScheme = lightColorScheme(
    primary = MsnColors.SkyMid,
    onPrimary = Color.White,
    secondary = Color(0xFF49C943),
    background = MsnColors.IceBg,
    surface = MsnColors.CardWhite,
    onBackground = MsnColors.TextPrimary,
    onSurface = MsnColors.TextPrimary
)

@Composable
fun MsnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MsnLightScheme,
        content = content
    )
}
