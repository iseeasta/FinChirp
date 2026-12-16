package com.finchirp.app.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page

@Composable
fun GroupsScreen(vm: MainViewModel) {
    val chats by vm.chats.collectAsStateWithLifecycle()
    val groups = chats.filter { it.chat.isGroup }
    SettingsPage("Groups", onBack = { vm.back() }) {
        Button(onClick = { vm.openPage(Page.NewGroup) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Create new group")
        }
        if (groups.isEmpty()) {
            EmptyState("No groups yet", "Create one and add people from your contacts. Groups hold up to 30 people.") {
                IconBadge(Icons.Default.Groups, 72.dp)
            }
        } else {
            SubHeading("Your groups (${groups.size})")
            GroupCard {
                groups.forEachIndexed { i, g ->
                    if (i > 0) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.openChat(g.chat.roomId) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(g.chat.emoji, g.chat.color, 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.chat.title, fontWeight = FontWeight.Medium)
                            Text("${g.chat.memberCount} members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContactsScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val me = ui.me?.username ?: ""
    SettingsPage("Contacts", onBack = { vm.back() }) {
        GroupCard {
            Column(Modifier.padding(16.dp)) {
                Text("Invite a friend to FinChirp", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Sends a short text message with your username. No link, nothing else shared.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    val text = "Hey! I'm using FinChirp, a simple private chat app.\n\n" +
                        "Install it, then search for @$me and send me a chat request.\n\n" +
                        "See you there."
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                    ctx.startActivity(Intent.createChooser(send, "Invite with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) {
                    Icon(Icons.Default.Share, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Send invite message")
                }
            }
        }
        SubHeading("On FinChirp (${ui.contacts.size})")
        if (ui.contacts.isEmpty()) {
            EmptyState("No contacts yet", "People you chat with show up here.") { IconBadge(Icons.Default.Groups, 72.dp) }
        } else {
            GroupCard {
                ui.contacts.forEachIndexed { i, c ->
                    if (i > 0) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            val existing = chats.firstOrNull { !it.chat.isGroup && it.chat.partnerUsername == c.username }
                            if (existing != null) vm.openChat(existing.chat.roomId) else vm.sendRequest(c.username)
                        }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(c.emoji, c.color, 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.displayName, fontWeight = FontWeight.Medium)
                            Text("@${c.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
