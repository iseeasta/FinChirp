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

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) state.animateScrollToItem(messages.lastIndex)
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

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Row(Modifier.weight(1f).clickable { vm.openPage(Page.ChatInfo) }, verticalAlignment = Alignment.CenterVertically) {
                Avatar(chat.emoji, chat.color, 40.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(chat.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = when {
                        chat.isGroup -> "${chat.memberCount} members"
                        chat.waitingForPartner -> null
                        else -> "@${chat.partnerUsername}"
                    }
                    if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Chat info") }, onClick = { menu = false; vm.openPage(Page.ChatInfo) })
                    DropdownMenuItem(
                        text = { Text(if (chat.muted) "Unmute notifications" else "Mute notifications") },
                        onClick = { vm.setMuted(chat.roomId, !chat.muted); menu = false },
                    )
                }
            }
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
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            items(messages, key = { it.id }) { m ->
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
                    else -> Bubble(m, mine = mine, who = who, onRetry = { vm.retry(m.id) }, onLongPress = { selected = m })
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
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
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
private fun Bubble(m: MessageEntity, mine: Boolean, who: String?, onRetry: () -> Unit, onLongPress: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (mine) scheme.primary.copy(alpha = 0.30f) else scheme.surfaceVariant,
            contentColor = scheme.onSurface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.widthIn(max = 300.dp).combinedClickable(
                onClick = { if (m.status == Status.FAILED) onRetry() },
                onLongClick = onLongPress,
            ),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                if (who != null) Text(who, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                Text(m.body)
                val meta = when (m.status) {
                    Status.PENDING -> "${formatTime(m.createdAt)}  …"
                    Status.FAILED -> "Failed. Tap to retry"
                    else -> "${formatTime(m.createdAt)}${if (mine) "  ✓" else ""}"
                }
                Text(
                    meta,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.End),
                    color = if (m.status == Status.FAILED) scheme.error
                    else scheme.onSurfaceVariant,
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
