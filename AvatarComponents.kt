package com.msnmessenger.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MsnAvatarFrame(
    avatarBase64: String,
    avatarEmoji: String,
    status: UserStatus,
    size: Dp = 56.dp,
    showCameraBadge: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val bitmap: Bitmap? = remember(avatarBase64) {
        MediaCompressor.decodeBase64Bitmap(avatarBase64)
    }

    Box(
        modifier = Modifier
            .size(size)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF72D1FF), Color(0xFF1583E6))
                    )
                )
                .border(2.5.dp, status.color(), RoundedCornerShape(14.dp))
                .padding(3.dp)
                .clip(RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Imagen para mostrar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = avatarEmoji.ifBlank { "🐻" },
                    fontSize = (size.value * 0.48f).sp
                )
            }
        }

        if (showCameraBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, MsnColors.GlassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = "Cambiar foto",
                    tint = MsnColors.SkyDeep,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
fun AvatarPickerDialog(
    currentBase64: String,
    currentEmoji: String,
    status: UserStatus,
    onDismiss: () -> Unit,
    onPickFromGallery: () -> Unit,
    onSelectEmoji: (String) -> Unit,
    onRemovePhoto: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Imagen para mostrar",
                fontWeight = FontWeight.Bold,
                color = MsnColors.TextPrimary
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                MsnAvatarFrame(
                    avatarBase64 = currentBase64,
                    avatarEmoji = currentEmoji,
                    status = status,
                    size = 86.dp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onPickFromGallery,
                    colors = ButtonDefaults.buttonColors(containerColor = MsnColors.SkyMid),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Subir mi propia foto")
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Avatares clásicos",
                    fontSize = 12.sp,
                    color = MsnColors.TextSecondary,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ClassicAssets.avatarEmojis.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFEAF4FD))
                                .border(
                                    1.dp,
                                    if (currentBase64.isBlank() && currentEmoji == emoji) MsnColors.SkyMid else MsnColors.GlassBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectEmoji(emoji) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, fontSize = 20.sp)
                        }
                    }
                }
                if (currentBase64.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRemovePhoto,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Quitar foto", color = Color(0xFFB91C1C))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo", color = MsnColors.SkyDeep, fontWeight = FontWeight.Bold)
            }
        }
    )
}
