package com.msnmessenger.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LoginScreen(
    avatarBase64: String,
    avatarEmoji: String,
    errorMessage: String?,
    onOpenAvatarPicker: () -> Unit,
    onSubmit: (username: String, password: String, displayName: String, status: UserStatus, isRegister: Boolean) -> Unit
) {
    var isRegister by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(UserStatus.ONLINE) }
    var statusMenuOpen by remember { mutableStateOf(false) }

    val cleanUsername = username.trim().lowercase().replace("@", "").replace(" ", "")
    val isUsernameValid = cleanUsername.length >= 3 && cleanUsername.all { it.isLetterOrDigit() || it == '_' || it == '.' }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MsnColors.HeaderGradient)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "MSN Messenger",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "Android Live Messenger",
            color = Color(0xFFD6EEFF),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(20.dp))

        MsnAvatarFrame(
            avatarBase64 = avatarBase64,
            avatarEmoji = avatarEmoji,
            status = selectedStatus,
            size = 92.dp,
            showCameraBadge = true,
            onClick = onOpenAvatarPicker
        )

        Spacer(modifier = Modifier.height(22.dp))

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xF8FFFFFF)),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFEAF4FD))
                        .padding(4.dp)
                ) {
                    TabPill(
                        label = "Iniciar sesión",
                        selected = !isRegister,
                        modifier = Modifier.weight(1f),
                        onClick = { isRegister = false }
                    )
                    TabPill(
                        label = "Crear usuario",
                        selected = isRegister,
                        modifier = Modifier.weight(1f),
                        onClick = { isRegister = true }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Usuario (@apodo)") },
                    singleLine = true,
                    prefix = { Text("@", color = MsnColors.SkyDeep, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (username.isNotBlank()) {
                    Text(
                        text = if (isUsernameValid) "Usuario válido: @$cleanUsername" else "Usa al menos 3 letras o números sin espacios",
                        fontSize = 11.sp,
                        color = if (isUsernameValid) Color(0xFF15803D) else Color(0xFFB91C1C),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (isRegister) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Nombre visible") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña o PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF3F8FD))
                            .clickable { statusMenuOpen = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(selectedStatus.color())
                            )
                            Spacer(modifier = Modifier.size(10.dp))
                            Text(
                                text = "Iniciar como: ${selectedStatus.label}",
                                fontSize = 13.sp,
                                color = MsnColors.TextPrimary
                            )
                        }
                        Text("▾", color = MsnColors.TextSecondary)
                    }

                    DropdownMenu(
                        expanded = statusMenuOpen,
                        onDismissRequest = { statusMenuOpen = false }
                    ) {
                        UserStatus.entries.forEach { status ->
                            DropdownMenuItem(
                                text = { Text(status.label) },
                                onClick = {
                                    selectedStatus = status
                                    statusMenuOpen = false
                                }
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMessage,
                        color = Color(0xFFB91C1C),
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        if (isUsernameValid && password.length >= 4) {
                            val finalName = displayName.trim().ifBlank { cleanUsername }
                            onSubmit(cleanUsername, password, finalName, selectedStatus, isRegister)
                        }
                    },
                    enabled = isUsernameValid && password.length >= 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MsnColors.SkyMid),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (isRegister) "Crear cuenta y entrar" else "Iniciar sesión",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MsnColors.SkyDeep else MsnColors.TextSecondary
        )
    }
}
