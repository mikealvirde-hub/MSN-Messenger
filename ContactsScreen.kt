package com.msnmessenger.app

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ContactsScreen(
    currentUser: MsnUser,
    contacts: List<MsnUser>,
    friendRequests: List<FriendRequest>,
    networkMode: NetworkMode,
    loginBannerText: String?,
    globalNudgeBanner: Pair<String, String>?, // Pair(fromUid, fromDisplayName)
    onDismissNudgeBanner: () -> Unit,
    onOpenChatByUid: (String) -> Unit,
    onOpenAvatarPicker: () -> Unit,
    onStatusChange: (UserStatus) -> Unit,
    onPersonalMessageChange: (String) -> Unit,
    onSendFriendRequest: (username: String) -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onRejectRequest: (FriendRequest) -> Unit,
    onOpenChat: (MsnUser) -> Unit,
    onSignOut: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusExpanded by remember { mutableStateOf(false) }
    var showEditMessageDialog by remember { mutableStateOf(false) }
    var showAddContactDialog by remember { mutableStateOf(false) }
    var onlineSectionOpen by remember { mutableStateOf(true) }
    var offlineSectionOpen by remember { mutableStateOf(true) }

    val filtered = contacts.filter {
        searchQuery.isBlank() ||
            it.displayName.contains(searchQuery, ignoreCase = true) ||
            it.username.contains(searchQuery, ignoreCase = true)
    }
    val onlineContacts = filtered.filter { it.status != UserStatus.OFFLINE }
    val offlineContacts = filtered.filter { it.status == UserStatus.OFFLINE }
    val netProfile = NetworkMonitor.profileFor(networkMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MsnColors.IceBg)
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Classic MSN Aero Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MsnColors.HeaderGradient)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MSN Messenger",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Android Live Messenger",
                            color = Color(0xFFD2ECFF),
                            fontSize = 11.sp
                        )
                    }
                    Row {
                        IconButton(onClick = { showAddContactDialog = true }) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Agregar contacto", tint = Color.White)
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(Icons.Default.ExitToApp, contentDescription = "Cerrar sesión", tint = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    MsnAvatarFrame(
                        avatarBase64 = currentUser.avatarBase64,
                        avatarEmoji = currentUser.avatarEmoji,
                        status = currentUser.status,
                        size = 62.dp,
                        showCameraBadge = true,
                        onClick = onOpenAvatarPicker
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentUser.displayName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box {
                                Text(
                                    text = "(${currentUser.status.label}) ▾",
                                    color = Color(0xFFE0F4FF),
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { statusExpanded = true }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                DropdownMenu(
                                    expanded = statusExpanded,
                                    onDismissRequest = { statusExpanded = false }
                                ) {
                                    UserStatus.entries.forEach { st ->
                                        DropdownMenuItem(
                                            text = { Text(st.label) },
                                            onClick = {
                                                onStatusChange(st)
                                                statusExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = currentUser.personalMessage.ifBlank { "<Escribe un mensaje personal>" },
                            color = Color(0xFFEAF6FF),
                            fontStyle = FontStyle.Italic,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clickable { showEditMessageDialog = true }
                                .padding(vertical = 2.dp)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "@${currentUser.username}  •  ${netProfile.badgeText}",
                            color = Color(0xFFC4E6FF),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Global Nudge Alert Banner (when a nudge arrives while chat is closed)
            if (globalNudgeBanner != null) {
                val (fromUid, fromName) = globalNudgeBanner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFFEFEA))
                        .border(1.5.dp, MsnColors.NudgeOrange, RoundedCornerShape(14.dp))
                        .clickable {
                            onDismissNudgeBanner()
                            onOpenChatByUid(fromUid)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MsnColors.NudgeOrange,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "⚡ ¡$fromName te ha enviado un zumbido!",
                            color = Color(0xFFB83210),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Toca aquí para abrir el chat",
                            color = MsnColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar contacto...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )

            // Contacts & Friend Requests List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                if (friendRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "Solicitudes de amistad (${friendRequests.size})",
                            color = Color(0xFFB45309),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    items(friendRequests, key = { "req_${it.fromUid}" }) { req ->
                        FriendRequestCard(
                            request = req,
                            onAccept = { onAcceptRequest(req) },
                            onReject = { onRejectRequest(req) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }

                item {
                    SectionHeader(
                        title = "Conectados (${onlineContacts.size})",
                        expanded = onlineSectionOpen,
                        onToggle = { onlineSectionOpen = !onlineSectionOpen }
                    )
                }
                if (onlineSectionOpen) {
                    items(onlineContacts, key = { it.uid }) { contact ->
                        ContactRow(contact = contact, onClick = { onOpenChat(contact) })
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionHeader(
                        title = "Sin conexión (${offlineContacts.size})",
                        expanded = offlineSectionOpen,
                        onToggle = { offlineSectionOpen = !offlineSectionOpen }
                    )
                }
                if (offlineSectionOpen) {
                    items(offlineContacts, key = { it.uid }) { contact ->
                        ContactRow(contact = contact, onClick = { onOpenChat(contact) })
                    }
                }

                if (contacts.isEmpty() && friendRequests.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Aún no tienes contactos",
                                color = MsnColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Toca + arriba y escribe el @usuario para enviar solicitud",
                                color = MsnColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Classic Floating Sign-In Toast Banner
        if (!loginBannerText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xF5FFFFFF))
                    .border(1.dp, MsnColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = loginBannerText,
                    color = MsnColors.SkyDeep,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showEditMessageDialog) {
        var draft by remember { mutableStateOf(currentUser.personalMessage) }
        AlertDialog(
            onDismissRequest = { showEditMessageDialog = false },
            title = { Text("Mensaje personal") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Ej. 🎵 Escuchando música...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onPersonalMessageChange(draft.trim())
                    showEditMessageDialog = false
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditMessageDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Simplified Add Contact Dialog: ONLY @usuario (sends real friend request)
    if (showAddContactDialog) {
        var targetUser by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddContactDialog = false },
            title = { Text("Enviar solicitud de amistad", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Escribe únicamente el @usuario de la persona. Recibirá tu solicitud al instante.",
                        fontSize = 12.sp,
                        color = MsnColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = targetUser,
                        onValueChange = { targetUser = it },
                        label = { Text("Usuario") },
                        prefix = { Text("@", color = MsnColors.SkyDeep, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = targetUser.trim().lowercase().replace("@", "").replace(" ", "")
                    if (clean.length >= 3) {
                        onSendFriendRequest(clean)
                        showAddContactDialog = false
                    }
                }) {
                    Text("Enviar solicitud", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddContactDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun FriendRequestCard(
    request: FriendRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFFFBEB))
            .border(1.dp, Color(0xFFFCD34D), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(request.fromAvatarEmoji.ifBlank { "🐻" }, fontSize = 26.sp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${request.fromDisplayName} quiere agregarte",
                    fontWeight = FontWeight.Bold,
                    color = MsnColors.TextPrimary,
                    fontSize = 14.sp
                )
                Text(
                    text = "@${request.fromUsername}",
                    color = MsnColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Aceptar", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onReject,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Rechazar", color = Color(0xFFB91C1C), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (expanded) "▾ $title" else "▸ $title",
            color = MsnColors.SkyDeep,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun ContactRow(
    contact: MsnUser,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MsnAvatarFrame(
            avatarBase64 = contact.avatarBase64,
            avatarEmoji = contact.avatarEmoji,
            status = contact.status,
            size = 46.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = contact.displayName,
                    color = MsnColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(contact.status.color())
                )
            }
            Text(
                text = contact.personalMessage.ifBlank { "@${contact.username}" },
                color = MsnColors.TextSecondary,
                fontSize = 12.sp,
                fontStyle = if (contact.personalMessage.isNotBlank()) FontStyle.Italic else FontStyle.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
