@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.finchirp.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page
import com.finchirp.app.data.PollRow
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.FilterChip
import com.finchirp.app.data.MessageEntity
import com.finchirp.app.data.Status

@Composable
fun ChatScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val unsent by vm.unsent.collectAsStateWithLifecycle()
    val chat = chats.firstOrNull { it.chat.roomId == ui.roomId }?.chat
    val state = rememberLazyListState()
    var draft by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var plus by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<MessageEntity?>(null) }
    val clipboard = LocalClipboardManager.current
    val settings by vm.settings.collectAsStateWithLifecycle()

    val query = ui.chatSearch
    val visible = if (!query.isNullOrBlank()) messages.filter { it.body.contains(query, ignoreCase = true) } else messages
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && ui.chatSearch == null) state.animateScrollToItem(messages.lastIndex)
        vm.markRead()
    }

    if (chat == null) { // chat ended or we were removed while it was open
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("This chat is no longer available.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = { vm.back() }) { Text("Back") }
            }
        }
        return
    }

    val wallpapers by vm.wallpapers.collectAsStateWithLifecycle()
    val presenceState = vm.ui.collectAsStateWithLifecycle().value.presence
    Box(Modifier.fillMaxSize()) {
    ChatWallpaperLayer(wallpapers[chat.roomId] ?: 0, Modifier.fillMaxSize())
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)).statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Row(Modifier.weight(1f).clickable { vm.openPage(Page.ChatInfo) }, verticalAlignment = Alignment.CenterVertically) {
                Avatar(chat.emoji, chat.color, 40.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(chat.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val pres = if (chat.isGroup) null else presenceState[chat.partnerUsername]
                    val sub = when {
                        chat.isGroup -> "${chat.memberCount} members"
                        chat.waitingForPartner -> null
                        pres?.online == true -> "Online"
                        pres?.lastSeen != null -> "Last seen ${timeAgo(pres.lastSeen)} ago"
                        else -> "@${chat.partnerUsername}"
                    }
                    if (sub != null) Text(
                        sub, style = MaterialTheme.typography.bodySmall,
                        color = if (pres?.online == true) androidx.compose.ui.graphics.Color(0xFF3DDC84) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                FcMenu(expanded = menu, onDismiss = { menu = false }) {
                    FcMenuItem(Icons.Default.Info, "Chat info") { menu = false; vm.openPage(Page.ChatInfo) }
                    if (!chat.isGroup && chat.partnerUsername != null) FcMenuItem(Icons.Default.Person, "View profile") { menu = false; vm.openProfile(chat.partnerUsername!!) }
                    FcMenuItem(
                        if (chat.muted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                        if (chat.muted) "Unmute notifications" else "Mute notifications",
                    ) { vm.setMuted(chat.roomId, !chat.muted); menu = false }
                }
            }
        }

        if (query != null) {
            OutlinedTextField(
                value = query, onValueChange = { vm.setChatSearch(it) }, singleLine = true,
                placeholder = { Text("Search in this chat") },
                trailingIcon = { TextButton(onClick = { vm.back() }) { Text("Done") } },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            )
            if (query.isNotBlank()) Text(
                "${visible.size} match${if (visible.size == 1) "" else "es"}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        if (chat.waitingForPartner) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Share this code. It works once and expires in 24 hours.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text(chat.code ?: "", fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                Spacer(Modifier.height(8.dp))
                ShareCodeButton(chat.code ?: "")
            }
        }

        ui.extras?.pinnedBody?.let { pb ->
            if (chat.isGroup) Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)).clickable { vm.openPage(Page.ChatInfo) }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Pinned message", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(pb, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (unsent > 0) {
            Text(
                "$unsent message${if (unsent == 1) "" else "s"} not sent yet. Will retry automatically.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            items(visible, key = { it.id }) { m ->
                val mine = m.senderId == ui.myId
                val who = if (chat.isGroup && !mine) ui.people[m.senderId]?.displayName ?: "Member" else null
                when (m.kind) {
                    "announcement" -> AnnouncementCard(m, who ?: "You")
                    "poll" -> PollCard(
                        m, ui.polls[m.id], who, mine,
                        canClose = mine || chat.isAdmin,
                        onVote = { p, i -> vm.vote(p, i) },
                        onClose = { p -> vm.closePoll(p) },
                    )
                    else -> Bubble(m, mine = mine, who = who, person = ui.people[m.senderId], vm = vm, st = settings, onRetry = { vm.retry(m.id) }, onLongPress = { selected = m })
                }
            }
        }

        selected?.let { m ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { draft = "> " + m.body.take(80).replace("\n", " ") + "\n"; selected = null }) { Text("Reply") }
                TextButton(onClick = { clipboard.setText(AnnotatedString(m.body)); selected = null }) { Text("Copy") }
                if (chat.isGroup && chat.isAdmin && m.kind == "text" && m.status == Status.SENT) {
                    TextButton(onClick = { vm.pinMessage(m.id); selected = null }) { Text("Pin") }
                }
                TextButton(onClick = { selected = null }) { Text("Close") }
            }
        }
        if (ui.announce) {
            Text(
                "📢 Announcement mode: this message is highlighted for everyone.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (chat.isGroup) {
                Box {
                    IconButton(onClick = { plus = true }) { Icon(Icons.Default.Add, "More", tint = MaterialTheme.colorScheme.primary) }
                    DropdownMenu(expanded = plus, onDismissRequest = { plus = false }) {
                        DropdownMenuItem(text = { Text("Create poll") }, onClick = { plus = false; vm.openPage(Page.NewPoll) })
                        if (chat.isAdmin) {
                            DropdownMenuItem(
                                text = { Text(if (ui.announce) "Cancel announcement" else "Post announcement") },
                                onClick = { plus = false; vm.toggleAnnounce() },
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(2000) },
                placeholder = { Text("Message") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = if (settings.enterSends) ImeAction.Send else ImeAction.Default,
                ),
                keyboardActions = KeyboardActions(onSend = { if (draft.isNotBlank()) { vm.send(draft); draft = "" } }),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent, focusedBorderColor = Color.Transparent,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = if (draft.isNotBlank()) 1f else 0.4f))
                    .clickable(enabled = draft.isNotBlank()) { vm.send(draft); draft = "" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = MaterialTheme.colorScheme.onPrimary) }
        }
    }
    }
}

@Composable
private fun ShareCodeButton(code: String) {
    val ctx = LocalContext.current
    OutlinedButton(onClick = {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Chat with me on FinChirp. Code: $code")
        ctx.startActivity(Intent.createChooser(send, "Share code"))
    }) { Text("Share code") }
}

@Composable
private fun Bubble(
    m: MessageEntity, mine: Boolean, who: String?, person: com.finchirp.app.data.PersonRow?, vm: MainViewModel,
    st: com.finchirp.app.data.AppSettings, onRetry: () -> Unit, onLongPress: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val (bg0, fg) = bubbleColorsFor(st, mine)
    val bg = if (mine) bg0 else scheme.surfaceVariant.copy(alpha = 0.55f)
    val shape = if (mine) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 5.dp)
    else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 5.dp, bottomEnd = 20.dp)
    val border = if (mine) scheme.primary.copy(alpha = 0.55f) else scheme.outline.copy(alpha = 0.55f)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (who != null) {
            Avatar(person?.emoji, person?.color ?: 0, 32.dp, circle = true)
            Spacer(Modifier.width(8.dp))
        }
        Surface(
            color = bg,
            contentColor = fg,
            shape = shape,
            border = androidx.compose.foundation.BorderStroke(1.dp, border),
            modifier = Modifier.widthIn(max = 290.dp).combinedClickable(
                onClick = { if (m.status == Status.FAILED) onRetry() },
                onLongClick = onLongPress,
            ),
        ) {
            Column(Modifier.padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)) {
                if (who != null) {
                    if (person != null) NameWithBadges(who, person.username, person.verified, person.isBot, vm, MaterialTheme.typography.labelLarge, FontWeight.SemiBold, scheme.primary)
                    else Text(who, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                }
                // A reply is stored as "> quoted line" then the reply text; show the quote as a block.
                val quote = if (m.body.startsWith("> ")) m.body.substringBefore("\n").removePrefix("> ") else null
                val text = if (quote != null) m.body.substringAfter("\n", "") else m.body
                if (quote != null) Row(Modifier.padding(top = 2.dp, bottom = 4.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(scheme.primary))
                    Spacer(Modifier.width(8.dp))
                    Text(quote, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = fg.copy(alpha = 0.75f))
                }
                Text(text.ifBlank { if (quote != null) "" else m.body })
                val tick = if (mine && st.showTicks && m.status == Status.SENT) "  ✓✓" else ""
                val meta = when (m.status) {
                    Status.PENDING -> (if (st.showTimestamps) formatTime(m.createdAt) else "") + "  …"
                    Status.FAILED -> "Failed. Tap to retry"
                    else -> (if (st.showTimestamps) formatTime(m.createdAt) else "") + tick
                }
                if (meta.isNotBlank()) Text(
                    meta,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                    color = if (m.status == Status.FAILED) scheme.error else fg.copy(alpha = 0.65f),
                )
            }
        }
    }
}

@Composable
private fun AnnouncementCard(m: MessageEntity, who: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.primaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("📢 Announcement from $who", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(m.body)
            Spacer(Modifier.height(4.dp))
            Text(
                if (m.status == Status.PENDING) "${formatTime(m.createdAt)}  …" else if (m.status == Status.FAILED) "Failed to send" else formatTime(m.createdAt),
                fontSize = 11.sp, color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PollCard(
    m: MessageEntity, poll: PollRow?, who: String?, mine: Boolean, canClose: Boolean,
    onVote: (PollRow, Int) -> Unit, onClose: (PollRow) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceVariant, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "📊 Poll" + (if (who != null) " by $who" else "") + (if (poll?.closed == true) " · closed" else ""),
                style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(m.body, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            if (poll == null) {
                Text("Loading options…", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                val total = poll.counts.sum()
                poll.options.forEachIndexed { i, label ->
                    val n = poll.counts.getOrElse(i) { 0 }
                    val picked = i in poll.mine
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !poll.closed) { onVote(poll, i) }
                            .padding(vertical = 4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text((if (picked) "● " else "○ ") + label, modifier = Modifier.weight(1f), fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal)
                            Text("$n", color = scheme.onSurfaceVariant)
                        }
                        LinearProgressIndicator(
                            progress = { if (total == 0) 0f else n.toFloat() / total },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            color = scheme.primary, trackColor = scheme.outline,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$total vote${if (total == 1) "" else "s"}" + (if (poll.multi) " · multiple choice" else "") + " · not anonymous",
                        style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                    )
                    if (canClose && !poll.closed) TextButton(onClick = { onClose(poll) }) { Text("Close poll") }
                }
            }
        }
    }
}

// ───────────────────────── invite codes ─────────────────────────

@Composable
fun InviteScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var code by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Invite code", onBack = { vm.back() })
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(
                "For people who aren't searchable: make a one-time code and send it to them, or enter a code you were given.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionLabel("Share a code")
            val created = ui.inviteCode
            if (created == null) {
                Button(onClick = { vm.createInvite() }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Generate code")
                }
            } else {
                Text(created, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                Text("Works once, expires in 24 hours. The chat appears in your list when someone joins.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                ShareCodeButton(created)
            }
            SectionLabel("Enter a code")
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                label = { Text("8-character code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = { vm.joinWithCode(code) }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) { Text("Join") }
        }
    }
}

// ───────────────────────── blocked ─────────────────────────

@Composable
fun BlockedScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Blocked people", onBack = { vm.back() })
        if (ui.blocks.isEmpty()) {
            Text("No one is blocked.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
        }
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(ui.blocks, key = { it.username }) { b ->
                PersonCard(b.displayName, b.username, b.emoji, b.color, "") {
                    OutlinedButton(onClick = { vm.unblock(b.username) }, enabled = !ui.busy) { Text("Unblock") }
                }
            }
        }
    }
}
