package com.finchirp.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.ui.unit.sp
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

/** Stories glide in a row above the chat list. "Your story" opens the gallery / camera sheet. */
@Composable
fun StoriesStrip(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    if (!settings.showStories) return
    var sheet by remember { mutableStateOf(false) }
    val byAuthor = ui.stories.groupBy { it.username }
    val mine = byAuthor[ui.me?.username]
    val others = byAuthor.filterKeys { it != ui.me?.username }.values
        .sortedWith(compareBy({ g -> g.all { it.seen } }, { g -> -isoMillis(g.last().createdAt) }))
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "me") {
            val me = ui.me
            StoryBubble(
                label = "Your story", emoji = me?.emoji, color = me?.color ?: 0, seen = false, hasStory = mine != null, add = true,
                onAdd = { sheet = true },
            ) { if (mine != null) vm.openStories(me!!.username) else sheet = true }
        }
        items(others.toList(), key = { it.first().username }) { g ->
            val a = g.first()
            StoryBubble(a.displayName.substringBefore(' '), a.emoji, a.color, seen = g.all { it.seen }, hasStory = true, add = false, onAdd = {}) { vm.openStories(a.username) }
        }
    }
    if (sheet) StoryAddSheet(vm) { sheet = false }
}

@Composable
private fun StoryBubble(label: String, emoji: String?, color: Int, seen: Boolean, hasStory: Boolean, add: Boolean, onAdd: () -> Unit, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(Modifier.width(80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                Modifier.size(76.dp).clip(CircleShape).clickable(onClick = onClick)
                    .then(
                        if (hasStory && !seen) Modifier.border(2.5.dp, Brush.sweepGradient(listOf(primary, LocalPalette.current.accent2, primary)), CircleShape)
                        else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) { Avatar(emoji, color, 66.dp, circle = true) }
            if (add) Box(
                Modifier.size(26.dp).clip(CircleShape).background(primary).border(2.dp, MaterialTheme.colorScheme.background, CircleShape).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Add, "Add to story", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp)) }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Slides up from the bottom: pick from the gallery, take a photo right away, or open story settings. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun StoryAddSheet(vm: MainViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    fun stage(uri: android.net.Uri) {
        val r = prepareJpeg(ctx, uri, 1080, 9f / 16f)
        if (r == null) vm.say("Couldn't read that image.") else { onClose(); vm.stageStory(r.first) }
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) stage(uri) }
    val shot = remember {
        java.io.File(ctx.cacheDir, "shots").apply { mkdirs() }.let { java.io.File(it, "story.jpg") }
    }
    val shotUri = remember { androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", shot) }
    val cam = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture()
    ) { ok -> if (ok) stage(shotUri) }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("Create story", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text("Share a moment. It disappears after 24 hours.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SheetTile(Icons.Default.PhotoLibrary, "From gallery", "Choose a photo", Modifier.weight(1f)) {
                    pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                SheetTile(Icons.Default.PhotoCamera, "Take photo", "Capture right away", Modifier.weight(1f)) { cam.launch(shotUri) }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onClose(); vm.openPage(Page.StorySettings) }.padding(vertical = 14.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Text("Story settings", modifier = Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SheetTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(vertical = 20.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ───────────────────────── compose a story ─────────────────────────

@Composable
fun StoryComposeScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val bytes = ui.storyDraft
    if (bytes == null) { LaunchedEffect(Unit) { vm.back() }; return }
    val bmp = remember(bytes) { android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
    var caption by rememberSaveable { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color.Black).imePadding()) {
        if (bmp != null) Image(bmp, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.Default.Close, "Discard", tint = Color.White) }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .navigationBarsPadding().padding(16.dp),
        ) {
            androidx.compose.material3.TextField(
                value = caption, onValueChange = { caption = it.take(200) },
                placeholder = { Text("Add a caption…") }, singleLine = false, maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = Color.White.copy(alpha = 0.16f), unfocusedContainerColor = Color.White.copy(alpha = 0.16f),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedPlaceholderColor = Color.White.copy(alpha = 0.6f), unfocusedPlaceholderColor = Color.White.copy(alpha = 0.6f),
                    cursorColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            ui.error?.let { Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { vm.publish(true, caption, bytes, 0) }, enabled = !ui.busy,
                shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Icon(Icons.Default.Send, null); Spacer(Modifier.width(8.dp)); Text(if (ui.busy) "Sharing…" else "Share to your story") }
        }
    }
}

@Composable
fun StorySettingsScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    SettingsPage("Story settings", onBack = { vm.back() }) {
        SubHeading("Viewing")
        GroupCard {
            SwitchRow("Show stories in chat list", "Off = only your chats, no row above them.", s.showStories, Icons.Default.ViewCarousel) { v -> vm.updateSettings { it.copy(showStories = v) } }
            RowDivider()
            SwitchRow(
                "Story views", "Off = you can't see who watched yours, and they can't see you watched theirs.",
                ui.me?.showStoryViews ?: true, Icons.Default.Visibility,
            ) { v -> vm.setPresenceSettings(storyViews = v) }
        }
        SubHeading("Your stories")
        GroupCard {
            InfoRow("Who can see them", "Followers and people you chat with", null)
            RowDivider()
            InfoRow("How long they last", "24 hours", null)
            RowDivider()
            NavRow(Icons.Default.Block, "Blocked people", "Blocked people never see your stories") { vm.openPage(Page.Blocked) }
            RowDivider()
            NavRow(Icons.Default.DeleteSweep, "Delete my active stories", "Removes them right now", danger = true) { confirm = true }
        }
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete your stories?") },
        text = { Text("All your active stories are removed immediately.") },
        confirmButton = { TextButton(onClick = { confirm = false; vm.deleteMyStories() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

// ───────────────────────── story viewer ─────────────────────────

private val ReactionEmojis = listOf("❤️", "😂", "😮", "😢", "👏", "🔥")

@Composable
fun StoryViewerScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val who = ui.storyOf ?: return
    val list = ui.stories.filter { it.username == who }
    if (list.isEmpty()) { LaunchedEffect(Unit) { vm.back() }; return }
    val mine = list.first().mine
    var index by remember(who) { mutableStateOf(if (mine) 0 else list.indexOfFirst { !it.seen }.coerceAtLeast(0)) }
    var ended by remember(who) { mutableStateOf(false) }
    if (ended) { StoryEndCard(vm, who, list.first(), onReplay = { index = 0; ended = false }); return }
    if (index >= list.size) index = list.size - 1
    val s = list[index]
    fun next() { if (index < list.size - 1) index += 1 else if (mine) vm.back() else ended = true }
    fun prev() { if (index > 0) index -= 1 }

    var holding by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var reactions by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var reply by remember(s.id) { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    val paused = holding || focused || reactions || menu
    val progress = remember(s.id) { androidx.compose.animation.core.Animatable(0f) }
    val ctx = LocalContext.current
    val hasChat = chats.any { !it.chat.isGroup && it.chat.partnerUsername == who }

    LaunchedEffect(s.id) { vm.storySeen(s.id) }
    LaunchedEffect(note) { if (note != null) { kotlinx.coroutines.delay(1600); note = null } }
    LaunchedEffect(s.id, paused) {
        if (paused) { progress.stop(); return@LaunchedEffect }
        progress.animateTo(1f, androidx.compose.animation.core.tween(((1f - progress.value) * 5500).toInt(), easing = androidx.compose.animation.core.LinearEasing))
        next()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (s.image != null) {
            AsyncImage(postImageUrl(s.image), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            if (s.body.isNotBlank()) Text(
                s.body, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(StoryBackgrounds[s.bg.coerceIn(0, 7)])), contentAlignment = Alignment.Center) {
                Text(s.body, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp))
            }
        }
        // tap: left third = back, rest = next. Press and hold pauses.
        Box(
            Modifier.fillMaxSize().pointerInput(s.id) {
                detectTapGestures(
                    onPress = { holding = true; tryAwaitRelease(); holding = false },
                    onTap = { off -> if (off.x < size.width / 3f) prev() else next() },
                )
            }
        )
        // top: progress, who, menu, close
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                .statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                list.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                        Box(Modifier.fillMaxSize(if (i < index) 1f else if (i == index) progress.value else 0f).background(Color.White))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(s.emoji, s.color, 36.dp, circle = true)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (s.mine) "Your story" else s.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(timeAgo(s.createdAt), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                }
                if (mine) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More", tint = Color.White) }
                    FcMenu(expanded = menu, onDismiss = { menu = false }) {
                        if (ui.me?.showStoryViews != false) FcMenuItem(Icons.Default.Visibility, "Who watched", "People who viewed this story") { menu = false; vm.openViewers(s.id) }
                        FcMenuItem(Icons.Default.Delete, "Delete story", danger = true) { menu = false; vm.deleteStory(s.id) }
                    }
                }
                IconButton(onClick = { vm.back() }) { Icon(Icons.Default.Close, "Close", tint = Color.White) }
            }
        }
        // bottom: reply, like, share (only on other people's stories)
        if (!mine) Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                .navigationBarsPadding().imePadding().padding(12.dp),
        ) {
            if (reactions) Row(
                Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ReactionEmojis.forEach { e ->
                    Text(e, fontSize = androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp), modifier = Modifier.clip(CircleShape).clickable {
                        reactions = false
                        note = if (vm.replyToStory(who, "$e Reacted to your story")) "Sent $e" else "Request a chat first"
                    }.padding(8.dp))
                }
            }
            if (reactions) Spacer(Modifier.height(8.dp))
            note?.let { Text(it, color = Color.White, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp), style = MaterialTheme.typography.labelLarge) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasChat) {
                    androidx.compose.material3.TextField(
                        value = reply, onValueChange = { reply = it.take(500) },
                        placeholder = { Text("Send a message…") }, singleLine = true, shape = RoundedCornerShape(26.dp),
                        colors = androidx.compose.material3.TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = Color.White.copy(alpha = 0.16f), unfocusedContainerColor = Color.White.copy(alpha = 0.16f),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedPlaceholderColor = Color.White.copy(alpha = 0.65f), unfocusedPlaceholderColor = Color.White.copy(alpha = 0.65f),
                            cursorColor = Color.White,
                        ),
                        modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                    )
                } else {
                    OutlinedButton(
                        onClick = { vm.messageFromProfile(who) },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(26.dp),
                    ) { Text("Request a chat to reply", color = Color.White) }
                }
                IconButton(onClick = { reactions = !reactions }, enabled = hasChat) {
                    Icon(Icons.Default.FavoriteBorder, "React", tint = Color.White.copy(alpha = if (hasChat) 1f else 0.4f))
                }
                IconButton(onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, "Find @$who on FinChirp, a simple private chat app.")
                    }
                    ctx.startActivity(android.content.Intent.createChooser(send, "Share with").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Icon(Icons.Default.Share, "Share", tint = Color.White) }
                if (reply.isNotBlank()) IconButton(onClick = {
                    if (vm.replyToStory(who, "↩ Replied to your story: ${reply.trim()}")) { note = "Sent"; reply = "" }
                }) { Icon(Icons.Default.Send, "Send", tint = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

/** After the last story: offer Follow if you aren't friends yet, plus the other stories to jump to. */
@Composable
private fun StoryEndCard(vm: MainViewModel, who: String, first: StoryRow, onReplay: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var friend by remember(who) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(who) { friend = vm.isFriend(who) }
    val others = ui.stories.filter { it.username != who && !it.mine }.groupBy { it.username }.values
        .sortedWith(compareBy({ g -> g.all { it.seen } }, { g -> -isoMillis(g.last().createdAt) }))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHigh, Color.Black)))) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.Default.Close, "Close", tint = Color.White) }
        }
        Column(Modifier.align(Alignment.Center).padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(first.emoji, first.color, 96.dp, circle = true)
            Spacer(Modifier.height(14.dp))
            Text("That's all from ${first.displayName}", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text("@$who", color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.height(20.dp))
            if (friend == false) Button(onClick = { vm.followFromStory(who); friend = true }, shape = RoundedCornerShape(20.dp)) {
                Icon(Icons.Default.PersonAdd, null); Spacer(Modifier.width(8.dp)); Text("Follow")
            }
            TextButton(onClick = onReplay) { Text("Watch again", color = Color.White) }
        }
        if (others.isNotEmpty()) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
            Text("More stories", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(others, key = { it.first().username }) { g ->
                    val a = g.first()
                    Column(Modifier.width(80.dp).clickable { vm.openStories(a.username) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(76.dp).clip(CircleShape)
                                .border(2.5.dp, if (g.all { it.seen }) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary, CircleShape).padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) { Avatar(a.emoji, a.color, 66.dp, circle = true) }
                        Text(a.displayName.substringBefore(' '), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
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

/** Display name with the Verified tick and/or BOT pill. The BOT pill opens an info sheet. */
@Composable
fun NameWithBadges(
    name: String, username: String, verified: Boolean, isBot: Boolean, vm: MainViewModel,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    weight: FontWeight = FontWeight.SemiBold, color: Color = Color.Unspecified, owner: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = style, fontWeight = weight, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (owner) {
            Spacer(Modifier.width(4.dp))
            OwnerCrown(16.dp, Modifier.clickable { vm.showBadge(username) })
        }
        if (verified) {
            Spacer(Modifier.width(4.dp))
            VerifiedSeal(16.dp, modifier = Modifier.clickable { vm.showBadge(username) })
        }
        if (isBot) {
            Spacer(Modifier.width(6.dp))
            BotPill(Modifier.clickable { vm.showBadge(username) })
        }
    }
}

@Composable
fun BadgeSheetHost(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val b = ui.badgeSheet ?: return
    val owner = b.owner
    val title = when { owner -> "Platform owner"; b.isBot -> "Bot account"; else -> "Verified account" }
    val lines: List<String> = when {
        owner -> listOf("Runs FinChirp", "Can verify accounts and moderate", "Every admin action is logged")
        b.isBot -> listOf("Automated account", "Clearly labelled as a bot", "Does not pose as a person")
        else -> listOf("Authentic account", "Identity checked by FinChirp", "Granted by the platform owner")
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { vm.hideBadge() },
        shape = RoundedCornerShape(24.dp),
        confirmButton = { androidx.compose.material3.TextButton(onClick = { vm.hideBadge() }) { Text("Close") } },
        icon = {
            when {
                owner -> OwnerCrown(56.dp)
                b.isBot -> BotEmblem(64.dp)
                else -> VerifiedSeal(56.dp)
            }
        },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                lines.forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.CheckCircle, null, tint = if (b.isBot && !owner) BotPurple else BadgeBlue, modifier = Modifier.size(18.dp))
                        Text(l)
                    }
                }
                if (b.isBot && !b.botCategory.isNullOrBlank()) Text("Category: ${b.botCategory}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (b.isBot && !b.botDescription.isNullOrBlank()) Text(b.botDescription!!, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (b.verified && !b.verifiedCategory.isNullOrBlank()) Text("Category: ${b.verifiedCategory}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
fun PostCard(p: PostRow, vm: MainViewModel, detail: Boolean = false) {
    var menu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    GroupCard {
        Column(Modifier.padding(14.dp).then(if (detail) Modifier else Modifier.clickable { vm.openPost(p) })) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable { vm.openProfile(p.username) }) { Avatar(p.emoji, p.color, 40.dp, circle = true) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).clickable { vm.openProfile(p.username) }) {
                    NameWithBadges(p.displayName, p.username, p.verified, p.isBot, vm)
                    Text("@${p.username} · ${timeAgo(p.createdAt)}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                if (p.mine) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                    FcMenu(expanded = menu, onDismiss = { menu = false }) {
                        FcMenuItem(Icons.Default.Delete, "Delete post", danger = true) { menu = false; vm.deletePost(p.id); if (detail) vm.back() }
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
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).clickable { vm.toggleLike(p) }.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (p.likedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Like",
                        tint = if (p.likedByMe) androidx.compose.ui.graphics.Color(0xFFE5484D) else scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${p.likeCount}", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).clickable(enabled = !detail) { vm.openPost(p) }.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, "Comments", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${p.commentCount}", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun PostScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val p = ui.openPost
    var text by rememberSaveable { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(scheme.background).imePadding()) {
        ScreenHeader("Post", onBack = { vm.back() })
        if (p == null) { Box(Modifier.weight(1f)) {}; return@Column }
        androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item { PostCard(p, vm, detail = true) }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Comments · ${ui.comments.size}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    listOf("new" to "Newest", "old" to "Oldest").forEach { (k, t) ->
                        androidx.compose.material3.FilterChip(
                            selected = ui.commentSort == k, onClick = { vm.setCommentSort(k) }, label = { Text(t) },
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                if (ui.comments.isEmpty()) Text("No comments yet. Say something.", color = scheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            }
            items(ui.comments.size) { i ->
                val c = ui.comments[i]
                var menu by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.clickable { vm.openProfile(c.username) }) { Avatar(c.emoji, c.color, 34.dp, circle = true) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NameWithBadges(c.displayName, c.username, c.verified, c.isBot, vm, MaterialTheme.typography.bodyMedium)
                            Text("  ${timeAgo(c.createdAt)}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        Text(c.body)
                    }
                    if (c.mine || p.mine) Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.MoreVert, "More", modifier = Modifier.size(18.dp)) }
                        FcMenu(expanded = menu, onDismiss = { menu = false }) {
                            FcMenuItem(Icons.Default.Delete, "Delete comment", danger = true) { menu = false; vm.deleteComment(c.id) }
                        }
                    }
                }
            }
        }
        if (p.commentsOff) Text(
            "Comments are turned off for this post.", color = scheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), textAlign = TextAlign.Center,
        ) else Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(300) }, modifier = Modifier.weight(1f),
                placeholder = { Text("Write a comment…") }, shape = RoundedCornerShape(28.dp), maxLines = 3,
            )
            IconButton(onClick = { vm.addComment(text); text = "" }, enabled = text.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = if (text.isNotBlank()) scheme.primary else scheme.onSurfaceVariant)
            }
        }
    }
}

// ───────────────────────── profile page ─────────────────────────

@Composable
fun ProfileScreen(vm: MainViewModel, embedded: Boolean = false) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = ui.card.takeIf { !embedded || it?.isMe == true }
    var tab by rememberSaveable { mutableStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    NightScreen {
        Column(Modifier.fillMaxSize()) {
            if (embedded) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 16.dp))
                    IconButton(onClick = { vm.openPage(Page.SettingsHub) }) { Icon(Icons.Default.Settings, "Settings") }
                }
            } else {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 12.dp))
                if (c != null && !c.isMe) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                    FcMenu(expanded = menu, onDismiss = { menu = false }) {
                        FcMenuItem(Icons.Default.Block, "Block @${c.username}", "They can't message or follow you", danger = true) { menu = false; vm.blockFromProfile(c.username) }
                    }
                }
            }
            }
            if (c == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }; return@Column }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(20.dp)).then(if (c.isMe) Modifier.clickable { vm.openPage(Page.EditProfile) } else Modifier)) {
                    ProfileBanner(c.banner, Modifier.fillMaxWidth().height(150.dp), fade = false)
                    if (c.isMe) Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)).padding(6.dp)) {
                        Icon(Icons.Default.Edit, "Edit banner", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).offset(y = (-44).dp), verticalAlignment = Alignment.Bottom) {
                    Box {
                        BorderedAvatar(c.border, 96.dp) { Avatar(c.emoji, c.color, 96.dp, circle = true) }
                        if (c.isMe) Box(
                            Modifier.align(Alignment.BottomEnd).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                                .clickable { vm.openPage(Page.EditProfile) }.padding(7.dp),
                        ) { Icon(Icons.Default.CameraAlt, "Edit photo", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp)) }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f).padding(bottom = 6.dp)) {
                        NameWithBadges(c.displayName, c.username, c.verified, c.isBot, vm, MaterialTheme.typography.titleLarge, FontWeight.Bold, owner = c.owner)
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
                    ChipRow(listOf(0 to "Posts", 2 to "Projects", 1 to "Media"), tab) { tab = it }
                    Spacer(Modifier.height(12.dp))
                    val posts = ui.cardPosts
                    if (tab == 0) {
                        if (posts.isEmpty()) Text("No posts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        posts.forEach { PostCard(it, vm); Spacer(Modifier.height(10.dp)) }
                    } else if (tab == 2) {
                        if (ui.cardProjects.isEmpty()) Text("No projects yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        ui.cardProjects.forEach { ProjectCard(it, vm); Spacer(Modifier.height(10.dp)) }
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
                    Spacer(Modifier.height(if (embedded) 120.dp else 40.dp))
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

// ───────────────────────── create post ─────────────────────────

@Composable
fun CreateScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var commentsOff by rememberSaveable { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Pair<ByteArray, android.graphics.Bitmap>?>(null) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) prepareJpeg(ctx, uri, 1080, 4f / 3f)?.let { photo = it } ?: vm.say("Couldn't read that image.") }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        ScreenHeader("New post", onBack = { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(500) },
                placeholder = { Text("What's on your mind?") },
                supportingText = { Text("${text.length}/500") },
                minLines = 4, maxLines = 8, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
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
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Turn off comments")
                    Text("People can still like the post.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(checked = commentsOff, onCheckedChange = { commentsOff = it })
            }
            Footnote("Posts are public: anyone who can find your profile can see them. Stories are added from the row above your chats.")
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        }
        Button(
            onClick = { vm.publish(false, text, photo?.first, 0, commentsOff) },
            enabled = (text.isNotBlank() || photo != null) && !ui.busy,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) { Text(if (ui.busy) "Posting…" else "Post") }
    }
}
