package com.finchirp.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page
import com.finchirp.app.data.MiniPerson
import com.finchirp.app.data.PostRow
import com.finchirp.app.data.StoryRow
import com.finchirp.app.data.isoMillis
import com.finchirp.app.data.postImageUrl
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val StoryBackgrounds = listOf(
    listOf(Color(0xFF6D4AFF), Color(0xFFB36BFF)),
    listOf(Color(0xFF0F2027), Color(0xFF2C5364)),
    listOf(Color(0xFFFF6B9D), Color(0xFFFFA36C)),
    listOf(Color(0xFF134E5E), Color(0xFF71B280)),
    listOf(Color(0xFF232526), Color(0xFF414345)),
    listOf(Color(0xFFFF512F), Color(0xFFDD2476)),
    listOf(Color(0xFF1D2B64), Color(0xFFF8CDDA)),
    listOf(Color(0xFF42275A), Color(0xFF734B6D)),
)

fun timeAgo(iso: String): String {
    val d = System.currentTimeMillis() - isoMillis(iso)
    val m = d / 60_000
    return when {
        m < 1 -> "now"
        m < 60 -> "${m}m"
        m < 60 * 24 -> "${m / 60}h"
        m < 60 * 24 * 7 -> "${m / (60 * 24)}d"
        else -> DateTimeFormatter.ofPattern("d MMM").format(Instant.ofEpochMilli(isoMillis(iso)).atZone(ZoneId.systemDefault()))
    }
}

fun joinedLabel(iso: String): String = runCatching {
    DateTimeFormatter.ofPattern("MMM yyyy").format(Instant.ofEpochMilli(isoMillis(iso)).atZone(ZoneId.systemDefault()))
}.getOrDefault("")

// ───────────────────────── stories strip ─────────────────────────

/** Stories glide in a row above the chat list. The chevron folds the strip away. */
@Composable
fun StoriesStrip(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    if (!settings.showStories) return
    var open by rememberSaveable { mutableStateOf(true) }
    val byAuthor = ui.stories.groupBy { it.username }
    val mine = byAuthor[ui.me?.username]
    val others = byAuthor.filterKeys { it != ui.me?.username }.values
        .sortedWith(compareBy({ g -> g.all { it.seen } }, { g -> -isoMillis(g.last().createdAt) }))
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 20.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Stories", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Icon(
                if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                if (open) "Hide stories" else "Show stories", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp),
            )
        }
        if (open) {
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                item(key = "me") {
                    val me = ui.me
                    StoryBubble(
                        label = "Your story", emoji = me?.emoji, color = me?.color ?: 0, seen = false,
                        hasStory = mine != null, add = mine == null,
                    ) { if (mine != null) vm.openStories(me!!.username) else vm.openCreate(true) }
                }
                items(others.toList(), key = { it.first().username }) { g ->
                    val a = g.first()
                    StoryBubble(a.displayName.substringBefore(' '), a.emoji, a.color, seen = g.all { it.seen }, hasStory = true, add = false) { vm.openStories(a.username) }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun StoryBubble(label: String, emoji: String?, color: Int, seen: Boolean, hasStory: Boolean, add: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(Modifier.width(66.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                Modifier.size(62.dp).clip(CircleShape)
                    .then(
                        if (hasStory && !seen) Modifier.border(2.5.dp, Brush.sweepGradient(listOf(primary, LocalPalette.current.accent2, primary)), CircleShape)
                        else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) { Avatar(emoji, color, 52.dp, circle = true) }
            if (add) Box(
                Modifier.size(20.dp).clip(CircleShape).background(primary).border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp)) }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ───────────────────────── story viewer ─────────────────────────

@Composable
fun StoryViewerScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val who = ui.storyOf ?: return
    val list = ui.stories.filter { it.username == who }
    if (list.isEmpty()) { LaunchedEffect(Unit) { vm.back() }; return }
    var index by remember(who) { mutableStateOf(list.indexOfFirst { !it.seen }.coerceAtLeast(0).let { if (list.first().mine) 0 else it }) }
    if (index >= list.size) { LaunchedEffect(Unit) { vm.back() }; return }
    val s = list[index]
    var paused by remember { mutableStateOf(false) }
    val progress = remember(s.id) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(s.id) { vm.storySeen(s.id) }
    LaunchedEffect(s.id, paused) {
        if (paused) { progress.stop(); return@LaunchedEffect }
        progress.animateTo(1f, androidx.compose.animation.core.tween(((1f - progress.value) * 5500).toInt(), easing = androidx.compose.animation.core.LinearEasing))
        if (index < list.size - 1) index += 1 else vm.back()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (s.image != null) {
            AsyncImage(postImageUrl(s.image), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            if (s.body.isNotBlank()) Text(
                s.body, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(20.dp).navigationBarsPadding().padding(bottom = 40.dp),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(StoryBackgrounds[s.bg.coerceIn(0, 7)])), contentAlignment = Alignment.Center) {
                Text(s.body, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp))
            }
        }
        // tap left / right
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxSize().clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { if (index > 0) index -= 1 })
            Box(Modifier.weight(2f).fillMaxSize().clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { if (index < list.size - 1) index += 1 else vm.back() })
        }
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                list.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                        Box(Modifier.fillMaxSize(if (i < index) 1f else if (i == index) progress.value else 0f).background(Color.White))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(s.emoji, s.color, 36.dp, circle = true)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (s.mine) "Your story" else s.displayName, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(timeAgo(s.createdAt), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { vm.back() }) { Icon(Icons.Default.Close, "Close", tint = Color.White) }
            }
        }
        if (s.mine) Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val me = ui.me
            if (me?.showStoryViews != false) OutlinedButton(onClick = { vm.openViewers(s.id) }) {
                Icon(Icons.Default.Visibility, null, tint = Color.White); Spacer(Modifier.width(6.dp)); Text("Viewers", color = Color.White)
            }
            OutlinedButton(onClick = { vm.deleteStory(s.id) }) {
                Icon(Icons.Default.Delete, null, tint = Color.White); Spacer(Modifier.width(6.dp)); Text("Delete", color = Color.White)
            }
        }
    }
}

@Composable
fun ViewersScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    SettingsPage("Story viewers", onBack = { vm.back() }) {
        if (ui.viewers.isEmpty()) EmptyState("No views yet", "People who open your story show up here. Anyone who hides their views isn't listed.") { IconBadge(Icons.Default.Visibility, 72.dp) }
        else GroupCard {
            ui.viewers.forEachIndexed { i, v ->
                if (i > 0) RowDivider()
                Row(Modifier.fillMaxWidth().clickable { vm.openProfile(v.username) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(v.emoji, v.color, 40.dp, circle = true)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.displayName, fontWeight = FontWeight.Medium)
                        Text("@${v.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(timeAgo(v.viewedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ───────────────────────── posts ─────────────────────────

@Composable
fun PostCard(p: PostRow, vm: MainViewModel) {
    var menu by remember { mutableStateOf(false) }
    GroupCard {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable { vm.openProfile(p.username) }) { Avatar(p.emoji, p.color, 40.dp, circle = true) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).clickable { vm.openProfile(p.username) }) {
                    Text(p.displayName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("@${p.username} · ${timeAgo(p.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (p.mine) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Delete post", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; vm.deletePost(p.id) })
                    }
                }
            }
            if (p.body.isNotBlank()) { Spacer(Modifier.height(10.dp)); Text(p.body) }
            if (p.image != null) {
                Spacer(Modifier.height(10.dp))
                AsyncImage(
                    postImageUrl(p.image), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).clip(RoundedCornerShape(16.dp)),
                )
            }
        }
    }
}

// ───────────────────────── profile page ─────────────────────────

@Composable
fun ProfileScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = ui.card
    var tab by rememberSaveable { mutableStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    NightScreen {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 12.dp))
                if (c != null && !c.isMe) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Block @${c.username}", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; vm.blockFromProfile(c.username) })
                    }
                }
            }
            if (c == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }; return@Column }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(20.dp))) {
                    ProfileBanner(c.banner, Modifier.fillMaxWidth().height(150.dp), fade = false)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).offset(y = (-44).dp), verticalAlignment = Alignment.Bottom) {
                    BorderedAvatar(c.border, 96.dp) { Avatar(c.emoji, c.color, 96.dp, circle = true) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f).padding(bottom = 6.dp)) {
                        Text(c.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("@${c.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp).offset(y = (-34).dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        if (c.isMe) {
                            Button(onClick = { vm.openPage(Page.EditProfile) }, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Edit, null); Spacer(Modifier.width(8.dp)); Text("Edit profile")
                            }
                        } else {
                            if (c.iFollow) OutlinedButton(onClick = { vm.toggleFollow() }, enabled = !ui.busy, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Check, null); Spacer(Modifier.width(8.dp)); Text("Following")
                            } else Button(onClick = { vm.toggleFollow() }, enabled = !ui.busy, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PersonAdd, null); Spacer(Modifier.width(8.dp)); Text("Follow")
                            }
                            OutlinedButton(onClick = { vm.messageFromProfile(c.username) }, shape = RoundedCornerShape(20.dp)) {
                                Icon(Icons.Default.ChatBubbleOutline, null); Spacer(Modifier.width(8.dp)); Text("Message")
                            }
                        }
                    }
                    if (c.bio.isNotBlank()) { Spacer(Modifier.height(14.dp)); Text(c.bio, style = MaterialTheme.typography.bodyLarge) }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (c.location.isNotBlank()) MetaChip(Icons.Default.LocationOn, c.location)
                        if (c.joined.isNotBlank()) MetaChip(Icons.Default.CalendarMonth, "Joined ${joinedLabel(c.joined)}")
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Stat("${c.posts}", "Posts", Modifier.weight(1f)) { tab = 0 }
                        Stat("${c.followers}", "Followers", Modifier.weight(1f)) { vm.openFollowList("followers") }
                        Stat("${c.following}", "Following", Modifier.weight(1f)) { vm.openFollowList("following") }
                    }
                    Spacer(Modifier.height(14.dp))
                    ChipRow(listOf(0 to "Posts", 1 to "Media"), tab) { tab = it }
                    Spacer(Modifier.height(12.dp))
                    val posts = ui.cardPosts
                    if (tab == 0) {
                        if (posts.isEmpty()) Text("No posts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        posts.forEach { PostCard(it, vm); Spacer(Modifier.height(10.dp)) }
                    } else {
                        val media = posts.filter { it.image != null }
                        if (media.isEmpty()) Text("No photos yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        media.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                                row.forEach { m -> AsyncImage(postImageUrl(m.image!!), null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))) }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    if (!c.isMe && ui.cardMutuals.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        GroupCard {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Mutual friends", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text("${ui.cardMutuals.size} mutual", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ui.cardMutuals.take(5).forEach { m ->
                                        Box(Modifier.clickable { vm.openProfile(m.username) }) { Avatar(m.emoji, m.color, 46.dp, circle = true) }
                                    }
                                    if (ui.cardMutuals.size > 5) Box(
                                        Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center,
                                    ) { Text("+${ui.cardMutuals.size - 5}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        }
                    }
                    if (c.age != null || c.location.isNotBlank() || c.interests.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        GroupCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(if (c.isMe) "More about you" else "More about them", fontWeight = FontWeight.SemiBold)
                                if (c.age != null) AboutLine(Icons.Default.Cake, "${c.age} years old")
                                if (c.location.isNotBlank()) AboutLine(Icons.Default.LocationOn, c.location)
                                if (c.interests.isNotBlank()) AboutLine(Icons.Default.FavoriteBorder, c.interests)
                            }
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun MetaChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AboutLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun FollowListScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    SettingsPage(if (ui.followKind == "followers") "Followers" else "Following", onBack = { vm.back() }) {
        if (ui.followList.isEmpty()) EmptyState("Nobody yet", "") { IconBadge(Icons.Default.Groups, 72.dp) }
        else GroupCard {
            ui.followList.forEachIndexed { i, m ->
                if (i > 0) RowDivider()
                Row(Modifier.fillMaxWidth().clickable { vm.openProfile(m.username) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(m.emoji, m.color, 44.dp, circle = true)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.displayName, fontWeight = FontWeight.Medium)
                        Text("@${m.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ───────────────────────── create post / story ─────────────────────────

@Composable
fun CreateScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var story by rememberSaveable { mutableStateOf(ui.createStory) }
    var text by rememberSaveable { mutableStateOf("") }
    var bg by rememberSaveable { mutableStateOf(0) }
    var photo by remember { mutableStateOf<Pair<ByteArray, android.graphics.Bitmap>?>(null) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) prepareJpeg(ctx, uri, 1080, if (story) 9f / 16f else 4f / 3f)?.let { photo = it } ?: vm.say("Couldn't read that image.") }
    val max = if (story) 200 else 500
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        ScreenHeader(if (story) "New story" else "New post", onBack = { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ChipRow(listOf(false to "Post", true to "Story"), story) { story = it; photo = null }
            Spacer(Modifier.height(14.dp))
            if (story && photo == null) {
                Box(
                    Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(StoryBackgrounds[bg])),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = text, onValueChange = { text = it.take(max) },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(color = Color.White, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                        modifier = Modifier.padding(24.dp),
                        decorationBox = { inner -> if (text.isEmpty()) Text("Type your story", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.headlineSmall); inner() },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StoryBackgrounds.forEachIndexed { i, g ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Brush.linearGradient(g))
                                .border(if (bg == i) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape).clickable { bg = i },
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(max) },
                    placeholder = { Text(if (story) "Add a caption (optional)" else "What's on your mind?") },
                    supportingText = { Text("${text.length}/$max") },
                    minLines = if (story) 1 else 4, maxLines = 8, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
            }
            photo?.let { (_, bmp) ->
                Spacer(Modifier.height(10.dp))
                Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp).clip(RoundedCornerShape(20.dp)))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = RoundedCornerShape(16.dp),
                ) { Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text(if (photo == null) "Add photo" else "Change photo") }
                if (photo != null) TextButton(onClick = { photo = null }) { Text("Remove") }
            }
            Footnote(
                if (story) "Stories are seen by people who follow you or chat with you, and disappear after 24 hours."
                else "Posts are public: anyone who can find your profile can see them."
            )
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        }
        Button(
            onClick = { vm.publish(story, text, photo?.first, bg) },
            enabled = (text.isNotBlank() || photo != null) && !ui.busy,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) { Text(if (ui.busy) "Posting…" else if (story) "Share story" else "Post") }
    }
}
