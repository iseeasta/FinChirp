package com.finchirp.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
import com.finchirp.app.data.ProjectRow

/** Muted cover gradients, 8 presets. */
fun coverBrush(i: Int): Brush {
    val h = (i.coerceIn(0, 7) * 45f + 215f) % 360f
    return Brush.linearGradient(listOf(Color.hsv(h, 0.45f, 0.42f), Color.hsv((h + 40f) % 360f, 0.5f, 0.62f)))
}

private fun statusLabel(s: String) = when (s) { "idea" -> "Idea"; "released" -> "Released"; else -> "In progress" }

@Composable
fun StackChips(stack: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        stack.take(4).forEach {
            Text(
                it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
fun ProjectCard(p: ProjectRow, vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    GroupCard {
        Column(Modifier.clickable { vm.openProject(p) }) {
            Box(Modifier.fillMaxWidth().height(96.dp).background(coverBrush(p.cover)), contentAlignment = Alignment.BottomStart) {
                Text(
                    statusLabel(p.status) + (p.version?.let { " · v$it" } ?: ""), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(12.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Column(Modifier.padding(14.dp)) {
                Text(p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (p.summary.isNotBlank()) Text(p.summary, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                if (p.stack.isNotEmpty()) { Spacer(Modifier.height(8.dp)); StackChips(p.stack) }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p.emoji, p.color, 24.dp, circle = true)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) { NameWithBadges(p.displayName, p.username, p.verified, p.isBot, vm, MaterialTheme.typography.bodySmall) }
                    Icon(if (p.likedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                    Text(" ${p.likeCount}   ", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Icon(Icons.Default.ChatBubbleOutline, null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                    Text(" ${p.commentCount}", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ProjectScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val p = ui.openProject
    val ctx = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(scheme.background).imePadding()) {
        ScreenHeader("Project", onBack = { vm.back() })
        if (p == null) { Box(Modifier.weight(1f)) {}; return@Column }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                Box(Modifier.fillMaxWidth().height(150.dp).background(coverBrush(p.cover)), contentAlignment = Alignment.BottomStart) {
                    Text(
                        statusLabel(p.status) + (p.version?.let { " · v$it" } ?: ""), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(16.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(p.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.clickable { vm.openProfile(p.username) }, verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.emoji, p.color, 36.dp, circle = true)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            NameWithBadges(p.displayName, p.username, p.verified, p.isBot, vm)
                            Text("@${p.username} · ${timeAgo(p.createdAt)}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        if (p.mine) Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                            FcMenu(expanded = menu, onDismiss = { menu = false }) {
                                FcMenuItem(Icons.Default.Delete, "Delete project", danger = true) { menu = false; vm.deleteProject(p.id); vm.back() }
                            }
                        }
                    }
                    if (p.isBot) Text(
                        "Sample project from an automated account.", style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                    )
                    if (p.summary.isNotBlank()) { Spacer(Modifier.height(14.dp)); Text(p.summary, style = MaterialTheme.typography.titleSmall) }
                    if (p.description.isNotBlank()) { Spacer(Modifier.height(10.dp)); Text(p.description) }
                    if (p.stack.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("Tech stack", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            p.stack.forEach {
                                Text(it, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(scheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                    }
                    if (!p.repoUrl.isNullOrBlank() || !p.demoUrl.isNullOrBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            p.repoUrl?.let { u -> OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }) { Icon(Icons.Default.Code, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Repository") } }
                            p.demoUrl?.let { u -> OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }) { Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Demo") } }
                        }
                    }
                    if (p.changelog.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Text("What's new", fontWeight = FontWeight.SemiBold)
                        Text(p.changelog, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = p.likedByMe, onClick = { vm.toggleProjectLike(p) }, label = { Text("${p.likeCount}") },
                            leadingIcon = { Icon(if (p.likedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, modifier = Modifier.size(18.dp)) },
                        )
                        FilterChip(
                            selected = p.savedByMe, onClick = { vm.toggleProjectSave(p) }, label = { Text("${p.saveCount}") },
                            leadingIcon = { Icon(if (p.savedByMe) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, null, modifier = Modifier.size(18.dp)) },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "${p.title} by @${p.username} on FinChirp") }
                                runCatching { ctx.startActivity(Intent.createChooser(send, "Share")) }
                            },
                            label = { Text("Share") }, leadingIcon = { Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp)) },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Comments · ${ui.projectComments.size}", fontWeight = FontWeight.SemiBold)
                    if (ui.projectComments.isEmpty()) Text("No comments yet.", color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            }
            items(ui.projectComments.size) { i ->
                val c = ui.projectComments[i]
                var m by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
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
                        IconButton(onClick = { m = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.MoreVert, "More", modifier = Modifier.size(18.dp)) }
                        FcMenu(expanded = m, onDismiss = { m = false }) {
                            FcMenuItem(Icons.Default.Delete, "Delete comment", danger = true) { m = false; vm.deleteProjectComment(c.id) }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(300) }, modifier = Modifier.weight(1f),
                placeholder = { Text("Write a comment…") }, shape = RoundedCornerShape(28.dp), maxLines = 3,
            )
            IconButton(onClick = { vm.addProjectComment(text); text = "" }, enabled = text.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = if (text.isNotBlank()) scheme.primary else scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun NewProjectScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var summary by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var stack by rememberSaveable { mutableStateOf("") }
    var repo by rememberSaveable { mutableStateOf("") }
    var demo by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("in_progress") }
    var version by rememberSaveable { mutableStateOf("") }
    var log by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf(0) }
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(scheme.background).imePadding()) {
        ScreenHeader("New project", onBack = { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(20.dp)).background(coverBrush(cover)), contentAlignment = Alignment.BottomStart) {
                Text(title.ifBlank { "Project title" }, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (0..7).forEach { i ->
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(coverBrush(i))
                            .then(if (i == cover) Modifier.border(2.dp, scheme.onSurface, CircleShape) else Modifier).clickable { cover = i },
                    )
                }
            }
            OutlinedTextField(title, { title = it.take(80) }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(summary, { summary = it.take(160) }, label = { Text("One-line summary") }, modifier = Modifier.fillMaxWidth(), supportingText = { Text("${summary.length}/160") })
            OutlinedTextField(desc, { desc = it.take(2000) }, label = { Text("Description") }, minLines = 4, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(stack, { stack = it.take(120) }, label = { Text("Tech stack (comma separated, max 8)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("idea" to "Idea", "in_progress" to "In progress", "released" to "Released").forEach { (k, t) ->
                    FilterChip(selected = status == k, onClick = { status = k }, label = { Text(t) })
                }
            }
            OutlinedTextField(version, { version = it.take(20) }, label = { Text("Version (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(repo, { repo = it.take(200) }, label = { Text("Repository link (https://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(demo, { demo = it.take(200) }, label = { Text("Demo link (https://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(log, { log = it.take(1000) }, label = { Text("What's new (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            ui.error?.let { Text(it, color = scheme.error) }
            Spacer(Modifier.height(4.dp))
        }
        Button(
            onClick = { vm.createProject(title, summary, desc, stack.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(8), repo, demo, status, version, log, cover) },
            enabled = title.isNotBlank() && !ui.busy, shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) { Text(if (ui.busy) "Publishing…" else "Publish project") }
    }
}
