package com.msnmessenger.app

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ChatScreen(
    currentUser: MsnUser,
    contact: MsnUser,
    messages: List<ChatMessage>,
    networkMode: NetworkMode,
    incomingWinkTrigger: Pair<String, WinkItem>? = null,
    incomingNudgeTrigger: String? = null,
    onBack: () -> Unit,
    onSendText: (String, Long) -> Unit,
    onSendNudge: () -> Unit,
    onSendWink: (WinkItem) -> Unit,
    onReplayWinkSound: (WinkItem) -> Unit = {},
    onSendImage: (Uri) -> Unit,
    onSendVideo: (Uri) -> Unit
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var selectedTextColor by remember { mutableStateOf(currentUser.textColorHex) }
    var showEmoticonBar by remember { mutableStateOf(false) }
    var showWinkPicker by remember { mutableStateOf(false) }
    var activeWinkOverlay by remember { mutableStateOf<WinkItem?>(null) }
    var fullscreenImagePath by remember { mutableStateOf<String?>(null) }
    var fullscreenVideoPath by remember { mutableStateOf<String?>(null) }
    var nudgeCooldown by remember { mutableIntStateOf(0) }

    val shakeOffset = remember { Animatable(0f) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) onSendImage(uri)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) onSendVideo(uri)
    }

    fun runShakeAnimation() {
        scope.launch {
            val offsets = listOf(-22f, 22f, -16f, 16f, -10f, 10f, 0f)
            for (x in offsets) {
                shakeOffset.animateTo(x, animationSpec = tween(42))
            }
        }
    }

    // Auto-show fullscreen Wink animation on RECEIVER's phone
    LaunchedEffect(incomingWinkTrigger?.first) {
        if (incomingWinkTrigger != null) {
            activeWinkOverlay = incomingWinkTrigger.second
        }
    }

    // Auto-shake chat screen on RECEIVER's phone when a Nudge arrives
    LaunchedEffect(incomingNudgeTrigger) {
        if (incomingNudgeTrigger != null) {
            runShakeAnimation()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(nudgeCooldown) {
        if (nudgeCooldown > 0) {
            delay(1000L)
            nudgeCooldown -= 1
        }
    }

    LaunchedEffect(activeWinkOverlay) {
        if (activeWinkOverlay != null) {
            delay(2500L)
            activeWinkOverlay = null
        }
    }

    val netProfile = NetworkMonitor.profileFor(networkMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            .background(MsnColors.IceBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Chat Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MsnColors.HeaderGradient)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = Color.White
                    )
                }
                MsnAvatarFrame(
                    avatarBase64 = contact.avatarBase64,
                    avatarEmoji = contact.avatarEmoji,
                    status = contact.status,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.displayName,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "${contact.status.label} • ${netProfile.badgeText}",
                        color = Color(0xFFD2ECFF),
                        fontSize = 11.sp
                    )
                }
            }

            // Messages List
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUser.uid
                    MessageBubble(
                        message = msg,
                        isMine = isMine,
                        onReplayWink = { wink ->
                            activeWinkOverlay = wink
                            onReplayWinkSound(wink)
                        },
                        onOpenImage = { path -> fullscreenImagePath = path },
                        onOpenVideo = { path -> fullscreenVideoPath = path }
                    )
                }
            }

            // Optional Emoticon & Color Strip
            if (showEmoticonBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ClassicAssets.emoticons.forEach { emo ->
                            Text(
                                text = emo,
                                fontSize = 22.sp,
                                modifier = Modifier.clickable { inputText += emo }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Color:", fontSize = 11.sp, color = MsnColors.TextSecondary)
                        ClassicAssets.textColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selectedTextColor == hex) 2.dp else 0.dp,
                                        color = Color.Black,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedTextColor = hex }
                            )
                        }
                    }
                }
            }

            // Classic MSN Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE7F2FC))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolbarChip(
                    label = if (nudgeCooldown > 0) "Zumbido (${nudgeCooldown}s)" else "Zumbido",
                    enabled = nudgeCooldown == 0,
                    onClick = {
                        nudgeCooldown = 10
                        runShakeAnimation()
                        onSendNudge()
                    }
                ) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = "Zumbido",
                        tint = if (nudgeCooldown == 0) MsnColors.NudgeOrange else Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }

                ToolbarChip(label = "Guiños", onClick = { showWinkPicker = true }) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = "Guiños",
                        tint = MsnColors.SkyDeep,
                        modifier = Modifier.size(16.dp)
                    )
                }

                ToolbarChip(label = "Foto", onClick = { imagePicker.launch("image/*") }) {
                    Icon(
                        Icons.Default.PhotoLibrary,
                        contentDescription = "Foto",
                        tint = Color(0xFF15803D),
                        modifier = Modifier.size(16.dp)
                    )
                }

                ToolbarChip(label = "Video", onClick = { videoPicker.launch("video/*") }) {
                    Icon(
                        Icons.Default.Videocam,
                        contentDescription = "Video",
                        tint = Color(0xFF7E22CE),
                        modifier = Modifier.size(16.dp)
                    )
                }

                ToolbarChip(label = "😊", onClick = { showEmoticonBar = !showEmoticonBar }) {}
            }

            // Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Escribe un mensaje...", fontSize = 14.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendText(trimmed, selectedTextColor)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MsnColors.SkyMid)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar",
                        tint = Color.White
                    )
                }
            }
        }

        // Fullscreen Animated Wink Overlay (Shown for BOTH sender and receiver!)
        activeWinkOverlay?.let { wink ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB0A2342))
                    .clickable { activeWinkOverlay = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .padding(horizontal = 32.dp, vertical = 26.dp)
                ) {
                    Text(wink.emoji, fontSize = 72.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = wink.title,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(wink.accentHex)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = wink.phrase,
                        fontSize = 15.sp,
                        color = MsnColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    // 16 Winks Gallery Dialog
    if (showWinkPicker) {
        var selectedCategory by remember { mutableStateOf(WinkCatalog.categories.first()) }
        val categoryWinks = WinkCatalog.all.filter { it.category == selectedCategory }

        AlertDialog(
            onDismissRequest = { showWinkPicker = false },
            title = { Text("Guiños MSN (16)", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WinkCatalog.categories.forEach { cat ->
                            val active = cat == selectedCategory
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) MsnColors.SkyMid else Color(0xFFEAF4FD))
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat,
                                    color = if (active) Color.White else MsnColors.SkyDeep,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(210.dp)
                    ) {
                        items(categoryWinks) { wink ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFFF3F8FD))
                                    .border(1.dp, MsnColors.GlassBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        showWinkPicker = false
                                        activeWinkOverlay = wink
                                        onSendWink(wink)
                                    }
                                    .padding(10.dp)
                            ) {
                                Text(wink.emoji, fontSize = 30.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = wink.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(wink.accentHex),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWinkPicker = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    // Fullscreen Photo Viewer
    fullscreenImagePath?.let { path ->
        Dialog(onDismissRequest = { fullscreenImagePath = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .clickable { fullscreenImagePath = null }
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = MediaCompressor.resolveImageModel(path),
                    contentDescription = "Foto ampliada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                )
            }
        }
    }

    // Native Video Player Dialog
    fullscreenVideoPath?.let { path ->
        Dialog(onDismissRequest = { fullscreenVideoPath = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoPath(path)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { fullscreenVideoPath = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MsnColors.SkyMid)
                ) {
                    Text("Cerrar video")
                }
            }
        }
    }
}

@Composable
private fun ToolbarChip(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        if (label.isNotBlank()) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MsnColors.TextPrimary else Color.Gray
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onReplayWink: (WinkItem) -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenVideo: (String) -> Unit
) {
    val timeStr = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }

    if (message.type == MessageType.NUDGE) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "⚡ ${message.text} • $timeStr",
                color = MsnColors.NudgeOrange,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFFFEFEA))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 275.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isMine) Color(0xFFD9EEFF) else Color.White)
                .border(1.dp, MsnColors.GlassBorder, RoundedCornerShape(16.dp))
                .padding(10.dp)
        ) {
            when (message.type) {
                MessageType.TEXT -> {
                    Text(
                        text = message.text,
                        color = Color(message.textColorHex),
                        fontSize = 14.sp
                    )
                }
                MessageType.WINK -> {
                    val wink = WinkCatalog.findById(message.winkId)
                    if (wink != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(wink.emoji, fontSize = 36.sp)
                            Text(
                                text = wink.title,
                                fontWeight = FontWeight.Bold,
                                color = Color(wink.accentHex),
                                fontSize = 14.sp
                            )
                            Text(wink.phrase, fontSize = 12.sp, color = MsnColors.TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "▶ Reproducir de nuevo",
                                color = MsnColors.SkyDeep,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFEAF4FD))
                                    .clickable { onReplayWink(wink) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                MessageType.IMAGE -> {
                    AsyncImage(
                        model = MediaCompressor.resolveImageModel(message.mediaData),
                        contentDescription = "Foto enviada",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenImage(message.mediaData) }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "📷 Foto optimizada • ${message.mediaSizeKb} KB",
                        fontSize = 11.sp,
                        color = MsnColors.TextSecondary
                    )
                }
                MessageType.VIDEO -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF102A43))
                            .clickable { onOpenVideo(message.mediaData) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MsnColors.SkyMid),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Video de galería", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = "${message.mediaSizeKb} KB • Toca para ver",
                                color = Color(0xFFB8D8F8),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                MessageType.NUDGE -> Unit
            }

            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = timeStr,
                fontSize = 10.sp,
                color = MsnColors.TextSecondary,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}
