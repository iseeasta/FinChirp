@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.withStyle
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.ChatFilter
import com.finchirp.app.ChatItem
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page
import com.finchirp.app.Tab
import com.finchirp.app.data.ChatEntity
import com.finchirp.app.data.Density
import com.finchirp.app.data.HomeLayout
import com.finchirp.app.data.RequestRow
import com.finchirp.app.data.SearchHit

@Composable
fun HomeScreen(vm: MainViewModel) {
    var showPlus by remember { mutableStateOf(false) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val badge by vm.requestBadge.collectAsStateWithLifecycle()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (ui.tab) {
            Tab.Chats -> ChatsTab(vm, chats)
            Tab.Search -> SearchTab(vm, chats)
            Tab.Requests -> RequestsTab(vm)
            Tab.Me -> MeTab(vm)
        }
        FcBottomBar(
            items = listOf(
                NavItem(Icons.Default.ChatBubble, "Chats", dot = chats.any { it.unread > 0 }),
                NavItem(Icons.Default.Search, "Search"),
                NavItem(Icons.Default.Mail, "Requests", badge = badge),
                NavItem(Icons.Default.Person, "Me"),
            ),
            selected = ui.tab.ordinal,
            showLabels = settings.navLabels,
            style = settings.navStyle,
            onSelect = { vm.selectTab(Tab.entries[it]) },
            onPlus = { showPlus = true },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        if (showPlus) ModalBottomSheet(onDismissRequest = { showPlus = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("Create", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { showPlus = false; vm.openCreate(false) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBadge(Icons.Default.Edit, 44.dp); Spacer(Modifier.width(14.dp))
                    Column { Text("Write a post", fontWeight = FontWeight.Medium); Text("Share text and a photo with everyone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { showPlus = false; vm.openNewProject() }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBadge(Icons.Default.Folder, 44.dp); Spacer(Modifier.width(14.dp))
                    Column { Text("Add a project", fontWeight = FontWeight.Medium); Text("Show off what you're building", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

// ───────────────────────── chats ─────────────────────────

private val ChatEntity.subtitle: String
    get() = when {
        isGroup -> "$memberCount members"
        waitingForPartner -> "Code ${code ?: ""}"
        else -> "@$partnerUsername"
    }

@Composable
private fun ChatsTab(vm: MainViewModel, chats: List<ChatItem>) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val shown = when (ui.filter) {
        ChatFilter.All -> chats
        ChatFilter.Unread -> chats.filter { it.unread > 0 }
        ChatFilter.Groups -> chats.filter { it.chat.isGroup }
        ChatFilter.Direct -> chats.filter { !it.chat.isGroup }
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val logo = remember { runCatching { AppIcons[currentIcon(ctx)].tile }.getOrNull() }
    val visible = if (q.isBlank()) shown else shown.filter {
        val k = q.trim().lowercase()
        it.chat.title.lowercase().contains(k) || (it.chat.partnerUsername ?: "").lowercase().contains(k) || (it.lastBody ?: "").lowercase().contains(k)
    }
    Column(Modifier.fillMaxSize()) {
        if (searching) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { searching = false; q = "" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search") }
                TextField(
                    value = q, onValueChange = { q = it.take(40) }, placeholder = { Text("Search chats and groups") },
                    singleLine = true, shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (logo != null) {
                    androidx.compose.foundation.Image(painterResource(logo), null, Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)))
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        withStyle(androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.onBackground)) { append("Fin") }
                        withStyle(androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("Chirp") }
                    },
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                )
                HeaderAction(Icons.Default.Search, "Search chats") { searching = true }
                var more by remember { mutableStateOf(false) }
                Box {
                    HeaderAction(Icons.Default.MoreVert, "More") { more = true }
                    FcMenu(expanded = more, onDismiss = { more = false }) {
                        FcMenuItem(Icons.Default.GroupAdd, "New group", "Chat with up to 30 people") { more = false; vm.openPage(Page.NewGroup) }
                        FcMenuItem(Icons.Default.VpnKey, "Invite code", "Share a one-time code") { more = false; vm.openPage(Page.Invite) }
                        FcMenuItem(Icons.Default.PersonAdd, "Find people", "Search by username") { more = false; vm.selectTab(Tab.Search) }
                    }
                }
            }
            StoriesStrip(vm)
        }
        val unread = chats.count { it.unread > 0 }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                ChatFilter.All to "All ${chats.size}",
                ChatFilter.Unread to "Unread $unread",
                ChatFilter.Groups to "Groups",
                ChatFilter.Direct to "Contacts",
            ).forEach { (f, label) -> FcChip(label, ui.filter == f) { vm.setFilter(f) } }
        }
        if (visible.isEmpty()) {
            EmptyState(
                if (chats.isEmpty()) "No chats yet" else "Nothing here",
                if (chats.isEmpty()) "Find someone by username in Search, or tap + to start a group or share an invite code."
                else "No chats match this filter.",
            ) { Icon(Icons.Default.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp)) }
        } else if (settings.layout == HomeLayout.Grid) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = FloatingBarSpace),
                verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(visible, key = { it.chat.roomId }) { ChatCard(it, settings.showPreviews, settings.showUnreadBadges) { vm.openChat(it.chat.roomId) } }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = FloatingBarSpace), modifier = Modifier.fillMaxSize()) {
                items(visible, key = { it.chat.roomId }) {
                    ChatRowItem(
                        it, settings.density == Density.Compact, settings.showPreviews, settings.showUnreadBadges,
                        online = if (it.chat.isGroup) null else ui.presence[it.chat.partnerUsername]?.online,
                        showDot = !it.chat.isGroup && ui.presence.containsKey(it.chat.partnerUsername),
                    ) { vm.openChat(it.chat.roomId) }
                }
            }
        }
    }
}

@Composable
private fun ChatCard(item: ChatItem, showPreview: Boolean, showBadge: Boolean, onClick: () -> Unit) {
    val c = item.chat
    val lines = if (c.waitingForPartner) 2 else 2 + (c.roomId.hashCode().and(0x7fffffff) % 3) * 2
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(c.emoji, c.color, 44.dp)
                Spacer(Modifier.weight(1f))
                if (c.muted) Icon(Icons.Default.VolumeOff, "Muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                if (showBadge && item.unread > 0) { Spacer(Modifier.width(6.dp)); UnreadPill(item.unread) }
            }
            Spacer(Modifier.height(10.dp))
            Text(c.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(c.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showPreview) {
                Spacer(Modifier.height(8.dp))
                Text(
                    item.lastBody ?: if (c.waitingForPartner) "Share the code to start chatting." else "Say hi.",
                    style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ChatRowItem(item: ChatItem, compact: Boolean, showPreview: Boolean, showBadge: Boolean, online: Boolean? = null, showDot: Boolean = false, onClick: () -> Unit) {
    val c = item.chat
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = if (compact) 7.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Avatar(c.emoji, c.color, if (compact) 42.dp else 52.dp)
            if (showDot) Box(
                Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background).padding(2.dp).clip(CircleShape)
                    .background(if (online == true) Color(0xFF3DDC84) else Color(0xFF6B6880)),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(c.title, fontWeight = if (item.unread > 0 && showBadge) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (showPreview) item.lastBody ?: c.subtitle else c.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatTime(item.lastAt), style = MaterialTheme.typography.labelSmall,
                color = if (item.unread > 0 && showBadge) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            if (showBadge && item.unread > 0) UnreadPill(item.unread)
            else if (c.muted) Icon(Icons.Default.VolumeOff, "Muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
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

private enum class SearchMode { People, Posts, MyChats }

@Composable
private fun SearchTab(vm: MainViewModel, chats: List<ChatItem>) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(SearchMode.People) }
    var local by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        TabHeader("Search")
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            val people = mode == SearchMode.People
            val posts = mode == SearchMode.Posts
            TextField(
                value = if (people) ui.query else local,
                onValueChange = { if (people) vm.setQuery(it) else { local = it.take(40); if (posts) vm.searchPosts(local) else Unit } },
                placeholder = { Text(if (people) "Search by username" else if (posts) "Search posts" else "Search your chats") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                prefix = if (people) ({ Text("@") }) else null,
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (people) vm.search() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(SearchMode.People to "People", SearchMode.Posts to "Posts", SearchMode.MyChats to "Chats").forEach { (m, t) ->
                    androidx.compose.material3.FilterChip(selected = mode == m, onClick = { mode = m; local = ""; vm.searchPosts("") }, label = { Text(t) })
                }
            }
            Spacer(Modifier.height(4.dp))
            if (posts) {
                val hits = ui.postHits
                when {
                    local.isBlank() -> Text("Type to search posts.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                    hits == null -> Unit
                    hits.isEmpty() -> Text("No posts match.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(top = 8.dp, bottom = FloatingBarSpace)) {
                        items(hits, key = { "hit-" + it.id }) { PostCard(it, vm) }
                    }
                }
                return@Column
            }
            if (!people) {
                val q = local.trim().lowercase()
                val hits = if (q.isEmpty()) emptyList() else chats.filter {
                    it.chat.title.lowercase().contains(q) || (it.chat.partnerUsername ?: "").lowercase().contains(q) ||
                        (it.lastBody ?: "").lowercase().contains(q)
                }
                when {
                    q.isEmpty() -> Unit
                    hits.isEmpty() -> Text("No chats match.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                    else -> LazyColumn { items(hits, key = { it.chat.roomId }) {
                        ChatRowItem(it, settings.density == Density.Compact, true, settings.showUnreadBadges) { vm.openChat(it.chat.roomId) }
                    } }
                }
                return@Column
            }
            val results = ui.results
            when {
                results == null -> LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = FloatingBarSpace)) {
                    if (ui.recent.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Recent searches", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = { vm.clearRecent() }) { Text("Clear") }
                            }
                        }
                        items(ui.recent, key = { it }) { q ->
                            Row(
                                Modifier.fillMaxWidth().clickable { vm.searchFor(q) }.padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(14.dp))
                                Text("@$q")
                            }
                        }
                    }
                    item {
                        Text("Quick links", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QuickTile("Contacts", Icons.Default.Contacts, Modifier.weight(1f)) { vm.openPage(Page.Contacts) }
                            QuickTile("Groups", Icons.Default.Groups, Modifier.weight(1f)) { vm.openPage(Page.Groups) }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QuickTile("Invite code", Icons.Default.VpnKey, Modifier.weight(1f)) { vm.openPage(Page.Invite) }
                            QuickTile("Blocked", Icons.Default.Block, Modifier.weight(1f)) { vm.openPage(Page.Blocked) }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("For you", "Following", "Popular").forEachIndexed { i, t ->
                                androidx.compose.material3.FilterChip(selected = ui.feedMode == i, onClick = { vm.setFeedMode(i) }, label = { Text(t) })
                            }
                            androidx.compose.material3.FilterChip(selected = ui.feedMode == 3, onClick = { vm.setFeedMode(3) }, label = { Text("Projects") })
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp).clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant).clickable { vm.openCreate(false) }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Edit, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Text("What's on your mind?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (ui.feedMode == 3 && ui.projects.isEmpty()) Text("No projects yet. Tap + to add one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ui.feedMode != 3 && ui.feed.isEmpty()) Text(
                            if (ui.feedMode == 1) "Nothing here. Follow people to see their posts." else "No posts yet. Be the first: tap + to write one.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (ui.feedMode == 3) items(ui.projects, key = { "proj-" + it.id }) { p ->
                        Box(Modifier.padding(bottom = 10.dp)) { ProjectCard(p, vm) }
                    } else items(ui.feed, key = { "post-" + it.id }) { p ->
                        Box(Modifier.padding(bottom = 10.dp)) { PostCard(p, vm) }
                    }
                }
                results.isEmpty() -> Text("No one found.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(top = 8.dp, bottom = FloatingBarSpace)) {
                    items(results, key = { it.username }) { hit -> HitCard(hit, ui.busy, onOpen = { vm.openProfile(hit.username) }, onRequest = { vm.sendRequest(hit.username) }) }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier,
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, 36.dp)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun PersonCard(name: String, username: String, emoji: String, color: Int, bio: String, onOpen: (() -> Unit)? = null, actions: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier) {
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



@Composable
private fun HitCard(hit: SearchHit, busy: Boolean, onOpen: () -> Unit, onRequest: () -> Unit) {
    PersonCard(hit.displayName, hit.username, hit.emoji, hit.color, hit.bio, onOpen) {
        when (hit.relation) {
            "chatting" -> Text("Chatting", color = MaterialTheme.colorScheme.onSurfaceVariant)
            "requested" -> Text("Requested", color = MaterialTheme.colorScheme.onSurfaceVariant)
            "incoming" -> Text("Wants to chat. See Requests", color = MaterialTheme.colorScheme.primary)
            else -> Button(onClick = onRequest, enabled = !busy) { Text("Request chat") }
        }
    }
}


@Composable
private fun RequestCard(r: RequestRow, incoming: Boolean, busy: Boolean, vm: MainViewModel) {
    var menu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    GroupCard {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable { vm.openProfile(r.username) }) { Avatar(r.emoji, r.color, 52.dp, circle = true) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.displayName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text("@${r.username}", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    val ago = if (r.createdAt.isNotBlank()) timeAgo(r.createdAt) else ""
                    Text(
                        if (incoming) ago.ifBlank { "Wants to chat" } else "Request sent" + if (ago.isNotBlank()) " · $ago" else "",
                        color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!incoming) Text(
                    "Pending", color = androidx.compose.ui.graphics.Color(0xFFB7791F), style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color(0xFFFFF1D6)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            if (r.bio.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(r.bio, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(12.dp))
            if (incoming) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { vm.respond(r.id, "accept") }, enabled = !busy, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f)) { Text("Accept") }
                    OutlinedButton(onClick = { vm.respond(r.id, "decline") }, enabled = !busy, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f)) { Text("Decline") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        FcMenu(expanded = menu, onDismiss = { menu = false }) {
                            FcMenuItem(Icons.Default.Person, "View profile") { menu = false; vm.openProfile(r.username) }
                            FcMenuItem(Icons.Default.Block, "Block", "They can't message or follow you", danger = true) { menu = false; vm.respond(r.id, "block") }
                        }
                    }
                }
            } else {
                OutlinedButton(onClick = { vm.cancelRequest(r.id) }, enabled = !busy, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Withdraw request")
                }
            }
        }
    }
}

// ───────────────────────── requests ─────────────────────────

@Composable
private fun RequestsTab(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val incoming = ui.requests.filter { it.direction == "incoming" }
    val outgoing = ui.requests.filter { it.direction == "outgoing" }
    var tab by rememberSaveable { mutableStateOf(0) }
    // Sent requests disappear once the other person answers, so keep this list fresh while it is open.
    LaunchedEffect(Unit) { while (true) { vm.refreshRequests(); kotlinx.coroutines.delay(15_000) } }
    NightScreen {
        Column(Modifier.fillMaxSize()) {
            TabHeader("Requests")
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ChipRow(listOf(0 to "Received ${incoming.size}", 1 to "Sent ${outgoing.size}"), tab) { tab = it }
            }
            val list = if (tab == 0) incoming else outgoing
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = FloatingBarSpace),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (list.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                            if (tab == 0) EmptyState("No requests", "When someone asks to chat, it will appear here.") { EnvelopeArt() }
                            else EmptyState("Nothing sent", "Requests you send wait here until the person answers.") { EnvelopeArt() }
                        }
                    }
                }
                if (tab == 0) items(incoming, key = { it.id }) { r -> RequestCard(r, true, ui.busy, vm) }
                else items(outgoing, key = { it.id }) { r -> RequestCard(r, false, ui.busy, vm) }
                item {
                    GroupCard(Modifier.clickable { vm.selectTab(Tab.Search) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.Send, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Grow your network", fontWeight = FontWeight.SemiBold)
                                Text("Find people by username and ask to chat", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── me ─────────────────────────

/** The Me tab is the profile itself; the gear opens every app setting. */
@Composable
private fun MeTab(vm: MainViewModel) {
    LaunchedEffect(Unit) { vm.loadMyCard() }
    ProfileScreen(vm, embedded = true)
}

/** Every setting in one place, reached from the gear on the profile. */
@Composable
fun SettingsHubScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val me = ui.me ?: return
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Settings", onBack = { vm.back() })
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            GroupCard {
                NavRow(Icons.Default.Edit, "Edit profile", "Name, photo, banner, border, bio") { vm.openPage(Page.EditProfile) }
            }
            Spacer(Modifier.height(14.dp))
            GroupCard {
                NavRow(Icons.Default.Palette, "Appearance", "${s.theme.name} · ${Accents.getOrNull(s.accent)?.name ?: Palettes[s.palette.coerceIn(0, Palettes.lastIndex)].name}") { vm.openPage(Page.Appearance) }
                RowDivider()
                NavRow(Icons.Default.ChatBubble, "Chat", "Bubbles, time, ticks, Enter key") { vm.openPage(Page.ChatSettings) }
                RowDivider()
                NavRow(Icons.Default.Notifications, "Notifications", "Manage alerts") { vm.openPage(Page.Notifications) }
                RowDivider()
                NavRow(Icons.Default.Lock, "Privacy & Security", "Findability, app lock, blocked") { vm.openPage(Page.Privacy) }
                RowDivider()
                NavRow(Icons.Default.Storage, "Storage and Data", "Manage your data") { vm.openPage(Page.Storage) }
                RowDivider()
                NavRow(Icons.Default.VpnKey, "Invite a friend", "One-time code for people who aren't searchable") { vm.openPage(Page.Invite) }
                if (me.role != "user") {
                    RowDivider()
                    NavRow(Icons.Default.AdminPanelSettings, "Staff & roles", "Admins and moderators") { vm.openPage(Page.Staff) }
                    if (me.role == "admin") {
                        RowDivider()
                        NavRow(Icons.Default.Verified, "Badges and audit", "Verify accounts, mark bots, review history") { vm.openPage(Page.BadgeAdmin) }
                    }
                }
                RowDivider()
                NavRow(Icons.Default.Info, "About", "FinChirp, your account, honest limits") { vm.openPage(Page.About) }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}
