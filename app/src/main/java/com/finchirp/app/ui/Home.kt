@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.ChatItem
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page
import com.finchirp.app.Tab
import com.finchirp.app.data.HomeLayout
import com.finchirp.app.data.RequestRow
import com.finchirp.app.data.SearchHit

@Composable
fun HomeScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val badge by vm.requestBadge.collectAsStateWithLifecycle()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val unreadTotal = chats.sumOf { it.unread }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                NavigationBarItem(
                    selected = ui.tab == Tab.Chats, onClick = { vm.selectTab(Tab.Chats) },
                    icon = {
                        BadgedBox(badge = { if (unreadTotal > 0) Badge() }) { Icon(Icons.Default.Email, "Chats") }
                    },
                    label = { Text("Chats") },
                )
                NavigationBarItem(
                    selected = ui.tab == Tab.Search, onClick = { vm.selectTab(Tab.Search) },
                    icon = { Icon(Icons.Default.Search, "Search") }, label = { Text("Search") },
                )
                NavigationBarItem(
                    selected = ui.tab == Tab.Requests, onClick = { vm.selectTab(Tab.Requests) },
                    icon = {
                        BadgedBox(badge = { if (badge > 0) Badge { Text("$badge") } }) { Icon(Icons.Default.Notifications, "Requests") }
                    },
                    label = { Text("Requests") },
                )
                NavigationBarItem(
                    selected = ui.tab == Tab.Me, onClick = { vm.selectTab(Tab.Me) },
                    icon = { Icon(Icons.Default.Person, "Me") }, label = { Text("Me") },
                )
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (ui.tab) {
                Tab.Chats -> ChatsTab(vm, chats)
                Tab.Search -> SearchTab(vm)
                Tab.Requests -> RequestsTab(vm)
                Tab.Me -> MeTab(vm)
            }
        }
    }
}

// ───────────────────────── chats ─────────────────────────

@Composable
private fun ChatsTab(vm: MainViewModel, chats: List<ChatItem>) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Chats", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.openPage(Page.Invite) }) { Icon(Icons.Default.Add, "Invite code") }
        }
        if (chats.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No chats yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Find someone by username in Search, or tap + to share an invite code.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (settings.layout == HomeLayout.Grid) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(chats, key = { it.chat.roomId }) { ChatCard(it) { vm.openChat(it.chat.roomId) } }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(chats, key = { it.chat.roomId }) { ChatRowItem(it) { vm.openChat(it.chat.roomId) } }
            }
        }
    }
}

/** Card height varies with the amount of text, which is what gives the grid its staggered look. */
@Composable
private fun ChatCard(item: ChatItem, onClick: () -> Unit) {
    val c = item.chat
    val tint = avatarColor(c.partnerColor)
    val lines = if (c.waitingForPartner) 2 else 2 + (c.roomId.hashCode().and(0x7fffffff) % 3) * 2
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(if (c.waitingForPartner) "⏳" else c.partnerEmoji, c.partnerColor, 44.dp)
                Spacer(Modifier.weight(1f))
                if (c.muted) Text("muted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.unread > 0) {
                    Spacer(Modifier.width(6.dp))
                    UnreadPill(item.unread)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (c.waitingForPartner) "Waiting for someone" else (c.partnerName ?: "Chat"),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (c.waitingForPartner) "Code ${c.code ?: ""}" else "@${c.partnerUsername}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                item.lastBody ?: if (c.waitingForPartner) "Share the code to start chatting." else "Say hi.",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = lines, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChatRowItem(item: ChatItem, onClick: () -> Unit) {
    val c = item.chat
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(if (c.waitingForPartner) "⏳" else c.partnerEmoji, c.partnerColor, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (c.waitingForPartner) "Waiting for someone" else (c.partnerName ?: "Chat"),
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item.lastBody ?: if (c.waitingForPartner) "Code ${c.code ?: ""}" else "@${c.partnerUsername}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.unread > 0) UnreadPill(item.unread)
        }
    }
}

@Composable
private fun UnreadPill(n: Int) {
    Box(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (n > 99) "99+" else "$n", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
    }
}

// ───────────────────────── search ─────────────────────────

@Composable
private fun SearchTab(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Text("Find people", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 12.dp))
        OutlinedTextField(
            value = ui.query,
            onValueChange = { vm.setQuery(it) },
            placeholder = { Text("username") },
            prefix = { Text("@") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.search() }),
            trailingIcon = { IconButton(onClick = { vm.search() }, enabled = !ui.busy) { Icon(Icons.Default.Search, "Search") } },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        val results = ui.results
        when {
            results == null -> Text(
                "Type the start of a username (3+ characters). People can switch off being findable, so an empty result doesn't mean someone doesn't exist.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp),
            )
            results.isEmpty() -> Text("No one found.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(results, key = { it.username }) { hit -> HitCard(hit, ui.busy, onRequest = { vm.sendRequest(hit.username) }) }
            }
        }
    }
}

@Composable
private fun HitCard(hit: SearchHit, busy: Boolean, onRequest: () -> Unit) {
    PersonCard(hit.displayName, hit.username, hit.emoji, hit.color, hit.bio) {
        when (hit.relation) {
            "chatting" -> Text("Chatting", color = MaterialTheme.colorScheme.onSurfaceVariant)
            "requested" -> Text("Requested", color = MaterialTheme.colorScheme.onSurfaceVariant)
            "incoming" -> Text("Wants to chat. See Requests", color = MaterialTheme.colorScheme.primary)
            else -> Button(onClick = onRequest, enabled = !busy) { Text("Request chat") }
        }
    }
}

@Composable
fun PersonCard(name: String, username: String, emoji: String, color: Int, bio: String, actions: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(emoji, color, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("@$username", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (bio.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(bio, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) { actions() }
        }
    }
}

// ───────────────────────── requests ─────────────────────────

@Composable
private fun RequestsTab(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val incoming = ui.requests.filter { it.direction == "incoming" }
    val outgoing = ui.requests.filter { it.direction == "outgoing" }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text("Requests", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 12.dp)) }
        if (ui.requests.isEmpty()) {
            item { Text("Nothing pending.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp)) }
        }
        if (incoming.isNotEmpty()) {
            item { SectionLabel("Wants to chat with you") }
            items(incoming, key = { it.id }) { r -> IncomingCard(r, ui.busy, vm) }
        }
        if (outgoing.isNotEmpty()) {
            item { SectionLabel("Sent by you") }
            items(outgoing, key = { it.id }) { r ->
                PersonCard(r.displayName, r.username, r.emoji, r.color, r.bio) {
                    OutlinedButton(onClick = { vm.cancelRequest(r.id) }, enabled = !ui.busy) { Text("Cancel") }
                }
            }
        }
    }
}

@Composable
private fun IncomingCard(r: RequestRow, busy: Boolean, vm: MainViewModel) {
    PersonCard(r.displayName, r.username, r.emoji, r.color, r.bio) {
        TextButton(onClick = { vm.respond(r.id, "block") }, enabled = !busy) {
            Text("Block", color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = { vm.respond(r.id, "decline") }, enabled = !busy) { Text("Decline") }
        Spacer(Modifier.width(4.dp))
        Button(onClick = { vm.respond(r.id, "accept") }, enabled = !busy) { Text("Accept") }
    }
}

// ───────────────────────── me ─────────────────────────

@Composable
private fun MeTab(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val me = ui.me ?: return
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Avatar(me.emoji, me.color, 112.dp)
        Spacer(Modifier.height(16.dp))
        Text(me.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("@${me.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (me.bio.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(me.bio, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (me.discoverable) "Findable by username" else "Hidden from search",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = { vm.openPage(Page.EditProfile) }, modifier = Modifier.fillMaxWidth()) { Text("Edit profile") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { vm.openPage(Page.Settings) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Settings, null)
            Spacer(Modifier.width(8.dp))
            Text("Settings")
        }
    }
}
