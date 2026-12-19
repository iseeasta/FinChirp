@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page

private val GroupEmojis = listOf(
    "👥", "📚", "🎮", "🎧", "🏠", "💼", "🚀", "🔥", "🌍", "🍕", "⚽", "🎬",
    "💻", "🎨", "🎵", "📷", "✈️", "🍜", "🏋️", "🌸", "🐱", "☕", "💡", "🎓",
)

/** Create (editing = false) or rename (editing = true) a group. */
@Composable
fun GroupForm(vm: MainViewModel, editing: Boolean) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val cur = if (editing) chats.firstOrNull { it.chat.roomId == ui.roomId }?.chat else null
    var name by rememberSaveable { mutableStateOf(cur?.groupName ?: "") }
    var emoji by rememberSaveable { mutableStateOf(cur?.groupEmoji ?: GroupEmojis.first()) }
    var color by rememberSaveable { mutableStateOf(cur?.groupColor ?: 4) }
    var desc by rememberSaveable { mutableStateOf(ui.extras?.description ?: "") }
    var query by rememberSaveable { mutableStateOf("") }
    val picked = remember { mutableStateListOf<String>() }
    val scheme = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { if (!editing) vm.loadContacts() }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (editing) "Edit group" else "New group", onBack = { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            // live preview
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(AvatarColors[color].copy(alpha = 0.55f), scheme.surfaceVariant.copy(alpha = 0.4f)))),
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(emoji, color, 92.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        name.ifBlank { "Group name" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        color = if (name.isBlank()) scheme.onSurfaceVariant else scheme.onSurface,
                    )
                    Text(
                        if (editing) "Editing" else "${picked.size + 1} ${if (picked.isEmpty()) "member" else "members"} · you are the admin",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(40) },
                label = { Text("Group name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                supportingText = { Text("${name.length}/40", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End) },
            )
            OutlinedTextField(
                value = desc, onValueChange = { desc = it.take(200) },
                label = { Text("Description (optional)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = RoundedCornerShape(16.dp), minLines = 2, maxLines = 4,
                supportingText = { Text("${desc.length}/200", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End) },
            )
            SectionLabel("Icon")
            GroupEmojis.chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { e ->
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                                .background(if (e == emoji) scheme.primary.copy(alpha = 0.18f) else scheme.surfaceVariant.copy(alpha = 0.5f))
                                .then(if (e == emoji) Modifier.border(2.dp, scheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 24.sp) }
                    }
                }
            }
            SectionLabel("Colour")
            AvatarColors.indices.toList().chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { i ->
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(AvatarColors[i])
                                .then(if (i == color) Modifier.border(3.dp, scheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = i },
                            contentAlignment = Alignment.Center,
                        ) { if (i == color) Icon(Icons.Default.Check, null, tint = scheme.surface, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
            if (!editing) {
                SectionLabel("Add people")
                if (ui.contacts.isEmpty()) {
                    Text(
                        "You can only add people you already chat with. Start a chat first, then add them from the group page.",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                } else {
                    if (picked.isNotEmpty()) {
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            items(picked.toList().size) { idx ->
                                val u = picked[idx]
                                val c = ui.contacts.firstOrNull { it.username == u }
                                Row(
                                    Modifier.clip(RoundedCornerShape(50)).background(scheme.primary.copy(alpha = 0.16f))
                                        .clickable { picked.remove(u) }.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Avatar(c?.emoji, c?.color ?: 0, 24.dp, circle = true)
                                    Spacer(Modifier.width(6.dp))
                                    Text(c?.displayName ?: u, style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.Close, "Remove", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search your contacts") }, shape = RoundedCornerShape(16.dp),
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                    )
                    Spacer(Modifier.height(6.dp))
                    val q = query.trim().lowercase()
                    ui.contacts.filter { q.isEmpty() || it.displayName.lowercase().contains(q) || it.username.lowercase().contains(q) }.forEach { c ->
                        val on = c.username in picked
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                                if (on) picked.remove(c.username) else if (picked.size < 29) picked.add(c.username)
                            }.padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(c.emoji, c.color, 42.dp, circle = true)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.displayName, fontWeight = FontWeight.Medium)
                                Text("@${c.username}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            }
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .background(if (on) scheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                                    .border(2.dp, if (on) scheme.primary else scheme.outline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { if (on) Icon(Icons.Default.Check, null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Groups hold up to 30 people. You can add or remove members any time.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
        }
        Button(
            onClick = { if (editing) vm.updateGroup(name, emoji, color, desc) else vm.createGroup(name, emoji, color, picked.toList()) },
            enabled = !ui.busy && name.isNotBlank(),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) {
            Text(
                if (ui.busy) "Please wait…" else if (editing) "Save"
                else if (picked.isEmpty()) "Create group" else "Create group with ${picked.size} ${if (picked.size == 1) "person" else "people"}",
            )
        }
    }
}

/** Info page for both chat kinds: mute, members (groups), leave/end. */
@Composable
fun ChatInfoScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val chat = chats.firstOrNull { it.chat.roomId == ui.roomId }?.chat
    var confirm by remember { mutableStateOf(false) }
    var addDialog by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }

    if (chat == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { Button(onClick = { vm.back() }) { Text("Back") } }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
        val partner = if (chat.isGroup) null else ui.partner
        Box(Modifier.fillMaxWidth()) {
            if (chat.isGroup) Box(
                Modifier.matchParentSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(AvatarColors[chat.color.coerceIn(0, AvatarColors.lastIndex)].copy(alpha = 0.6f), MaterialTheme.colorScheme.background)),
                ),
            ) else ProfileBanner(partner?.banner ?: "p:night", Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ScreenHeader(if (chat.isGroup) "Group info" else "Chat info", onBack = { vm.back() })
                Spacer(Modifier.height(10.dp))
                if (partner != null) BorderedAvatar(partner.border, 104.dp) { Avatar(partner.emoji, partner.color, 104.dp, circle = true) }
                else Avatar(chat.emoji, chat.color, 104.dp)
                Spacer(Modifier.height(24.dp))
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(chat.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (!chat.isGroup && !chat.waitingForPartner) {
                Text("@${chat.partnerUsername}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!chat.partnerBio.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(chat.partnerBio!!)
                }
            }
            if (chat.isGroup) {
                Text("${chat.memberCount} members", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoTile(Icons.Default.Search, "Search", Modifier.weight(1f)) { vm.startChatSearch() }
                InfoTile(
                    if (chat.muted) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                    if (chat.muted) "Unmute" else "Mute", Modifier.weight(1f), selected = chat.muted,
                ) { vm.setMuted(chat.roomId, !chat.muted) }
                InfoTile(Icons.Default.Wallpaper, "Wallpaper", Modifier.weight(1f)) { vm.openPage(Page.ChatWallpaper) }
                if (chat.isGroup && chat.isAdmin) InfoTile(Icons.Default.Edit, "Edit", Modifier.weight(1f)) { vm.openPage(Page.EditGroup) }
            }
            if (chat.isGroup) {
                Spacer(Modifier.height(10.dp))
                GroupCard {
                    Column(Modifier.padding(16.dp)) {
                        Text("Group description", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            ui.extras?.description?.takeIf { it.isNotBlank() } ?: if (chat.isAdmin) "No description yet. Add one with Edit." else "No description.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ui.extras?.pinnedBody?.let { pb ->
                        RowDivider()
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Pinned message${ui.extras?.pinnedBy?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.labelLarge)
                                Text(pb, maxLines = 4, overflow = androidx.compose.ui.text.overflow.TextOverflow.Ellipsis)
                            }
                            if (chat.isAdmin) TextButton(onClick = { vm.pinMessage(null) }) { Text("Unpin") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            GroupCard {
                SwitchRow(
                    "Notifications", if (chat.muted) "Muted: no alerts from this chat" else "On",
                    !chat.muted, Icons.Default.Notifications,
                ) { vm.setMuted(chat.roomId, !it) }
            }

            if (chat.isGroup) {
                SectionLabel("Members · ${ui.members.size}")
                if (chat.isAdmin) {
                    Button(
                        onClick = { vm.loadContacts(); addDialog = true }, modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) { Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Add members") }
                    Spacer(Modifier.height(8.dp))
                }
                var filter by remember { mutableStateOf(0) }
                var mq by remember { mutableStateOf("") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("All", "Admins").forEachIndexed { i, t ->
                        androidx.compose.material3.FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(t) })
                    }
                }
                OutlinedTextField(
                    value = mq, onValueChange = { mq = it }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    placeholder = { Text("Search members") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    shape = RoundedCornerShape(16.dp),
                )
                val q = mq.trim().lowercase()
                ui.members.filter {
                    (filter == 0 || it.role == "admin") && (q.isEmpty() || it.displayName.lowercase().contains(q) || it.username.lowercase().contains(q))
                }.sortedByDescending { it.role == "admin" }.forEach { m ->
                    var menu by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(m.emoji, m.color, 44.dp, circle = true)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.displayName + if (m.isMe) " (you)" else "", fontWeight = FontWeight.Medium)
                            Text("@${m.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (m.role == "admin") Text(
                            "Admin", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                        if (chat.isAdmin && !m.isMe) {
                            Box {
                                androidx.compose.material3.IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Member options") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(if (m.role == "admin") "Remove admin" else "Make admin") },
                                        onClick = { menu = false; vm.setRole(m.username, if (m.role == "admin") "member" else "admin") },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Remove from group", color = MaterialTheme.colorScheme.error) },
                                        onClick = { menu = false; vm.removeMember(m.username) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            GroupCard {
                NavRow(Icons.Default.DeleteSweep, "Clear chat", "Removes the messages from this phone only", danger = true) { confirmClear = true }
                if (!chat.isGroup && !chat.waitingForPartner && chat.partnerUsername != null) {
                    RowDivider()
                    NavRow(Icons.Default.Block, "Block @${chat.partnerUsername}", "Ends this chat and stops requests", danger = true) { confirmBlock = true }
                }
                RowDivider()
                NavRow(
                    if (chat.isGroup) Icons.AutoMirrored.Filled.ExitToApp else Icons.Default.Close,
                    if (chat.isGroup) "Leave group" else "End chat for both of us", null, danger = true,
                ) { confirm = true }
            }
            if (chat.isGroup && chat.isAdmin) {
                Spacer(Modifier.height(8.dp))
                var confirmEnd by remember { mutableStateOf(false) }
                TextButton(onClick = { confirmEnd = true }) { Text("Delete group for everyone", color = MaterialTheme.colorScheme.error) }
                if (confirmEnd) {
                    AlertDialog(
                        onDismissRequest = { confirmEnd = false },
                        title = { Text("Delete this group?") },
                        text = { Text("All messages are deleted for every member. This can't be undone.") },
                        confirmButton = { TextButton(onClick = { confirmEnd = false; vm.endGroup(chat.roomId) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
                        dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Cancel") } },
                    )
                }
            }
            Spacer(Modifier.height(24.dp).navigationBarsPadding())
        }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (chat.isGroup) "Leave this group?" else "End this chat?") },
            text = {
                Text(
                    if (chat.isGroup) "You stop receiving messages. The group continues for everyone else."
                    else "The conversation is deleted from the server for both of you. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirm = false; vm.leaveChat(chat.roomId) }) {
                    Text(if (chat.isGroup) "Leave" else "End chat", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear this chat?") },
            text = { Text("Messages are removed from this phone only. The other side keeps theirs, and new messages still arrive.") },
            confirmButton = { TextButton(onClick = { confirmClear = false; vm.clearLocalChat(chat.roomId) }) { Text("Clear", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
    if (confirmBlock && chat.partnerUsername != null) {
        AlertDialog(
            onDismissRequest = { confirmBlock = false },
            title = { Text("Block @${chat.partnerUsername}?") },
            text = { Text("The chat is deleted for both of you and they can't send you requests. You can unblock them in Privacy & Security.") },
            confirmButton = { TextButton(onClick = { confirmBlock = false; vm.blockPartner(chat.partnerUsername!!) }) { Text("Block", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text("Cancel") } },
        )
    }

    if (addDialog) {
        val inGroup = ui.members.map { it.username }.toSet()
        val candidates = ui.contacts.filter { it.username !in inGroup }
        AlertDialog(
            onDismissRequest = { addDialog = false },
            title = { Text("Add from your contacts") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (candidates.isEmpty()) {
                        Text("Everyone you chat with is already in. You can only add people you have a direct chat with.")
                    }
                    candidates.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !ui.busy) { vm.addMember(c.username) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(c.emoji, c.color, 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(c.displayName, fontWeight = FontWeight.Medium)
                                Text("@${c.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addDialog = false }) { Text("Done") } },
        )
    }
}

@Composable
fun PollForm(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var question by rememberSaveable { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var multi by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("New poll", onBack = { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            OutlinedTextField(
                value = question, onValueChange = { question = it.take(200) },
                label = { Text("Question") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
            )
            SectionLabel("Options")
            options.forEachIndexed { i, v ->
                OutlinedTextField(
                    value = v, onValueChange = { options[i] = it.take(80) },
                    label = { Text("Option ${i + 1}") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                )
            }
            if (options.size < 8) TextButton(onClick = { options.add("") }) { Text("+ Add option") }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Allow multiple answers", fontWeight = FontWeight.Medium)
                }
                Switch(checked = multi, onCheckedChange = { multi = it })
            }
            Spacer(Modifier.height(8.dp))
            Text("Polls aren't anonymous: group members can see who voted.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(
            onClick = { vm.createPoll(question, options.toList(), multi) },
            enabled = !ui.busy,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp),
        ) { Text(if (ui.busy) "Please wait…" else "Post poll") }
    }
}


@Composable
private fun InfoTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, selected: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(if (selected) scheme.primary.copy(alpha = 0.2f) else scheme.surfaceVariant)
            .clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = scheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun ChatWallpaperScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val wallpapers by vm.wallpapers.collectAsStateWithLifecycle()
    val room = ui.roomId ?: return
    val current = wallpapers[room] ?: 0
    SettingsPage("Wallpaper", onBack = { vm.back() }) {
        Footnote("Only you see this, and it's stored on this phone.")
        WallpaperNames.chunked(3).forEachIndexed { r, names ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                names.forEachIndexed { c, name ->
                    val i = r * 3 + c
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp))
                                .border(if (i == current) 3.dp else 1.dp, if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .clickable { vm.setWallpaper(room, i) },
                        ) { ChatWallpaperLayer(i, Modifier.fillMaxSize()) }
                        Spacer(Modifier.height(4.dp))
                        Text(name, style = MaterialTheme.typography.labelMedium, color = if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
