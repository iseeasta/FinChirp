@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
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
    var confirmEnd by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) state.animateScrollToItem(messages.lastIndex)
        vm.markRead()
    }

    if (chat == null) { // chat ended by the other side while open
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
            Avatar(if (chat.waitingForPartner) "⏳" else chat.partnerEmoji, chat.partnerColor, 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (chat.waitingForPartner) "Waiting for someone" else (chat.partnerName ?: "Chat"),
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (!chat.waitingForPartner) {
                    Text("@${chat.partnerUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (chat.muted) "Unmute notifications" else "Mute notifications") },
                        onClick = { vm.setMuted(chat.roomId, !chat.muted); menu = false },
                    )
                    DropdownMenuItem(
                        text = { Text("End chat…", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; confirmEnd = true },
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
                Bubble(m, mine = m.senderId == ui.myId, onRetry = { vm.retry(m.id) })
            }
        }

        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(4000) },
                placeholder = { Text("Message") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { vm.send(draft); draft = "" },
                enabled = draft.isNotBlank(),
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = MaterialTheme.colorScheme.primary) }
        }
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End this chat?") },
            text = { Text("The conversation is deleted from the server for both of you. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmEnd = false; vm.leaveChat(chat.roomId) }) {
                    Text("End chat", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Cancel") } },
        )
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
private fun Bubble(m: MessageEntity, mine: Boolean, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (mine) scheme.primary else scheme.surfaceVariant,
            contentColor = if (mine) scheme.onPrimary else scheme.onSurface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.widthIn(max = 300.dp).then(
                if (m.status == Status.FAILED) Modifier.clickable(onClick = onRetry) else Modifier
            ),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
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
                    else (if (mine) scheme.onPrimary else scheme.onSurfaceVariant).copy(alpha = 0.8f),
                )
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
