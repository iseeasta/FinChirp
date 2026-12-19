@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page
import com.finchirp.app.data.AvatarShape
import com.finchirp.app.data.BubbleColor
import com.finchirp.app.data.BubbleShape
import com.finchirp.app.data.Density
import com.finchirp.app.data.HomeLayout
import com.finchirp.app.data.PreviewLevel
import com.finchirp.app.data.Scenery
import com.finchirp.app.data.ThemeMode
import com.finchirp.app.push.Notifier

@Composable
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        TextButton(onClick = { onChange((hour + 23) % 24) }) { Text("−") }
        Text("%02d:00".format(hour), fontWeight = FontWeight.Medium)
        TextButton(onClick = { onChange((hour + 1) % 24) }) { Text("+") }
    }
}

@Composable
internal fun InfoRow(title: String, value: String, note: String?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(value, color = MaterialTheme.colorScheme.primary)
        }
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ───────────────────────── appearance ─────────────────────────

@Composable
fun AppearanceScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    SettingsPage("Appearance", onBack = { vm.back() }) {
        SubHeading("Preview")
        ChatPreview(s)

        SubHeading("Interface style")
        Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(0, "Expressive", "Scenery, glow and a floating glass bar. The original look."),
                Triple(1, "Professional", "Flat surfaces, tidy cards and a docked bar. Calm and business-like."),
                Triple(2, "Minimal", "No borders or decoration. Just text, space and one accent."),
            ).forEach { (i, name, desc) ->
                val sel = s.uiStyle == i
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(if (i == 0) 20.dp else if (i == 1) 14.dp else 10.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                        .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(if (i == 0) 20.dp else if (i == 1) 14.dp else 10.dp))
                        .clickable {
                            vm.updateSettings {
                                when (i) {
                                    1 -> it.copy(uiStyle = 1, palette = 3, accent = -1, scenery = Scenery.Off, avatarShape = AvatarShape.Rounded, density = Density.Comfortable)
                                    2 -> it.copy(uiStyle = 2, palette = 6, accent = -1, scenery = Scenery.Off, avatarShape = AvatarShape.Circle, density = Density.Compact)
                                    else -> it.copy(uiStyle = 0, scenery = Scenery.Subtle)
                                }
                            }
                        }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, fontWeight = FontWeight.SemiBold, color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (sel) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Footnote("Picking a style also sets a matching colour theme, density and avatar shape. You can still change each one below.")

        SubHeading("App icon")
        AppIconPicker(vm, s)

        SubHeading("Colour theme")
        GroupCard {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Colourways from the app icons. Tints the backgrounds, cards and accent.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Palettes.forEachIndexed { i, p ->
                        val sel = i == s.palette
                        Column(
                            Modifier.clip(RoundedCornerShape(16.dp)).clickable { vm.updateSettings { it.copy(palette = i, accent = -1) } }.padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(56.dp).clip(CircleShape).background(p.surface)
                                    .border(if (sel) 3.dp else 1.dp, if (sel) p.accent else p.border, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(26.dp).clip(CircleShape).background(p.accent))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(p.name, style = MaterialTheme.typography.labelSmall, color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        SubHeading("Theme")
        GroupCard {
            OptionRow(
                "Mode", "Black is pure black, good for OLED screens.",
                listOf(ThemeMode.System to "System", ThemeMode.Light to "Light", ThemeMode.Dark to "Dark", ThemeMode.Black to "Black"),
                s.theme,
            ) { v -> vm.updateSettings { it.copy(theme = v) } }
            RowDivider()
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Accent colour", fontWeight = FontWeight.Medium)
                Text(
                    if (s.accent in Accents.indices) Accents[s.accent].name else "Follows the colour theme (${Palettes[s.palette.coerceIn(0, Palettes.lastIndex)].name})",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Accents.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { a ->
                            val i = Accents.indexOf(a)
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(a.color)
                                    .then(if (i == s.accent) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable { vm.updateSettings { it.copy(accent = i) } },
                                contentAlignment = Alignment.Center,
                            ) { if (i == s.accent) Icon(Icons.Default.Check, null, tint = Color.Black.copy(alpha = 0.7f)) }
                        }
                    }
                }
                if (s.accent != -1) TextButton(onClick = { vm.updateSettings { it.copy(accent = -1) } }) { Text("Use the colour theme's accent") }
            }
            RowDivider()
            OptionRow(
                "Night scenery", "Moon, mountains, torii and petals behind some screens. Dark themes only.",
                listOf(Scenery.Off to "Off", Scenery.Subtle to "Subtle", Scenery.Rich to "Rich"), s.scenery,
            ) { v -> vm.updateSettings { it.copy(scenery = v) } }
        }

        SubHeading("Layout")
        GroupCard {
            OptionRow(
                "Chat list", null,
                listOf(HomeLayout.List to "List", HomeLayout.Grid to "Cards"), s.layout,
            ) { v -> vm.updateSettings { it.copy(layout = v) } }
            RowDivider()
            OptionRow(
                "Row density", "Compact fits more chats on screen (list layout).",
                listOf(Density.Comfortable to "Comfortable", Density.Compact to "Compact"), s.density,
            ) { v -> vm.updateSettings { it.copy(density = v) } }
            RowDivider()
            OptionRow(
                "Avatar shape", null,
                listOf(AvatarShape.Circle to "Circle", AvatarShape.Rounded to "Rounded"), s.avatarShape,
            ) { v -> vm.updateSettings { it.copy(avatarShape = v) } }
            RowDivider()
            SwitchRow("Navigation labels", "Show names under the bottom icons.", s.navLabels) { v -> vm.updateSettings { it.copy(navLabels = v) } }
        }

        if (s.uiStyle == 0) {
        SubHeading("Bottom bar style")
        Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            NavStyleNames.forEachIndexed { i, name ->
                val sel = s.navStyle == i
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                        .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                        .clickable { vm.updateSettings { it.copy(navStyle = i) } }.padding(10.dp),
                ) {
                    Text(name, fontWeight = FontWeight.Medium, color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
                    FcBottomBar(
                        items = listOf(
                            NavItem(Icons.Default.ChatBubble, "Chats"), NavItem(Icons.Default.Search, "Search"),
                            NavItem(Icons.Default.Mail, "Requests"), NavItem(Icons.Default.Person, "Me"),
                        ),
                        selected = 0, showLabels = s.navLabels, onSelect = {}, onPlus = {}, style = i, inset = false,
                    )
                }
            }
        }
        }

        SubHeading("Stories")
        GroupCard {
            SwitchRow("Show stories in chat list", "Off = only your chats, no strip above them.", s.showStories) { v -> vm.updateSettings { it.copy(showStories = v) } }
        }

        SubHeading("Text")
        GroupCard {
            OptionRow(
                "Text size", null,
                listOf(0 to "Small", 1 to "Normal", 2 to "Large", 3 to "Extra large"), s.textSize,
            ) { v -> vm.updateSettings { it.copy(textSize = v) } }
        }
        Footnote("Appearance is stored on this phone only.")
    }
}

/** 4x4 grid of the launcher icons. Tapping one switches the home-screen icon; tile 1 is the default. */
@Composable
private fun AppIconPicker(vm: MainViewModel, s: com.finchirp.app.data.AppSettings) {
    val ctx = LocalContext.current
    var current by remember { mutableStateOf(currentIcon(ctx)) }
    GroupCard {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            AppIcons.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { ic ->
                        val sel = ic.index == current
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                            Box(
                                Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                                    .border(if (sel) 3.dp else 0.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(18.dp))
                                    .clickable {
                                        if (!sel) runCatching { setAppIcon(ctx, ic.index) }
                                            .onSuccess { current = ic.index; vm.say("Icon changed. Your launcher may take a moment to update.") }
                                            .onFailure { vm.say("Couldn't change the icon on this phone.") }
                                    },
                            ) {
                                androidx.compose.foundation.Image(
                                    painterResource(ic.tile), ic.name,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().padding(if (sel) 3.dp else 0.dp).clip(RoundedCornerShape(16.dp)),
                                )
                                if (sel) Box(
                                    Modifier.align(Alignment.BottomEnd).padding(4.dp).size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp)) }
                            }
                            Text(
                                ic.name, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            val ic = AppIcons.first { it.index == current }
            androidx.compose.material3.OutlinedButton(
                onClick = { vm.updateSettings { it.copy(palette = ic.palette, accent = -1) } },
                enabled = s.palette != ic.palette || s.accent != -1,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Match app colours to this icon (${Palettes[ic.palette].name})") }
            Footnote("Default is Classic light. Some launchers need a few seconds, or close the app, to show the new icon.")
        }
    }
}

/** Real bubbles drawn with the user's current settings, so changes are visible before leaving the page. */
@Composable
private fun ChatPreview(s: com.finchirp.app.data.AppSettings) {
    GroupCard {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewBubble(s, false, "Konnichiwa! Are you free tonight?", "21:04")
            PreviewBubble(s, true, "Yes. Moon is out, let's talk.", "21:05")
            PreviewBubble(s, false, "Perfect.", "21:05")
        }
    }
}

@Composable
private fun PreviewBubble(s: com.finchirp.app.data.AppSettings, mine: Boolean, text: String, time: String) {
    val (bg, fg) = bubbleColorsFor(s, mine)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.clip(bubbleShapeFor(s, mine)).background(bg).padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(text, color = fg)
            if (s.showTimestamps || (mine && s.showTicks)) {
                Text(
                    (if (s.showTimestamps) time else "") + (if (mine && s.showTicks) "  ✓✓" else ""),
                    fontSize = 11.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

// ───────────────────────── chat ─────────────────────────

@Composable
fun ChatSettingsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    SettingsPage("Chat", onBack = { vm.back() }) {
        SubHeading("Preview")
        ChatPreview(s)
        SubHeading("Bubbles")
        GroupCard {
            OptionRow(
                "Shape", null,
                listOf(BubbleShape.Round to "Round", BubbleShape.Soft to "Soft tail", BubbleShape.Square to "Square"), s.bubbleShape,
            ) { v -> vm.updateSettings { it.copy(bubbleShape = v) } }
            RowDivider()
            OptionRow(
                "Your bubble colour", "Other people's bubbles stay neutral.",
                listOf(BubbleColor.Accent to "Accent tint", BubbleColor.Neutral to "Neutral", BubbleColor.Solid to "Solid accent"), s.bubbleColor,
            ) { v -> vm.updateSettings { it.copy(bubbleColor = v) } }
            RowDivider()
            SwitchRow("Show time", "Time under each message.", s.showTimestamps) { v -> vm.updateSettings { it.copy(showTimestamps = v) } }
            RowDivider()
            SwitchRow("Show delivery ticks", "A tick on your messages once the server has them.", s.showTicks) { v -> vm.updateSettings { it.copy(showTicks = v) } }
        }
        SubHeading("Typing")
        GroupCard {
            SwitchRow("Enter key sends", "Off = Enter adds a new line; use the send button.", s.enterSends) { v ->
                vm.updateSettings { it.copy(enterSends = v) }
            }
        }
        SubHeading("Chat list")
        GroupCard {
            SwitchRow("Show message previews", "Off = the list shows @username instead of the last message.", s.showPreviews) { v ->
                vm.updateSettings { it.copy(showPreviews = v) }
            }
            RowDivider()
            SwitchRow("Unread counters", "Number badges and bold names for unread chats.", s.showUnreadBadges) { v ->
                vm.updateSettings { it.copy(showUnreadBadges = v) }
            }
        }
        Footnote("Per-chat wallpaper and mute are in each chat's info page.")
    }
}

// ───────────────────────── notifications ─────────────────────────

@Composable
fun NotificationsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    SettingsPage("Notifications", onBack = { vm.back() }) {
        SubHeading("What to notify")
        GroupCard {
            SwitchRow("Direct messages", null, s.notifyMessages, Icons.Default.ChatBubble) { v -> vm.updateSettings { it.copy(notifyMessages = v) } }
            RowDivider()
            SwitchRow("Group messages", "Off = groups stay silent, direct chats still notify.", s.notifyGroups, Icons.Default.Groups) { v -> vm.updateSettings { it.copy(notifyGroups = v) } }
            RowDivider()
            SwitchRow("Chat requests", null, s.notifyRequests, Icons.Default.Mail) { v -> vm.updateSettings { it.copy(notifyRequests = v) } }
        }
        SubHeading("What a notification shows")
        GroupCard {
            OptionRow(
                "Content", "Pushes never carry message text. Your phone downloads the message, then builds the notification locally.",
                listOf(PreviewLevel.Hidden to "Nothing", PreviewLevel.Sender to "Sender", PreviewLevel.Full to "Sender + message"), s.preview,
            ) { v -> vm.updateSettings { it.copy(preview = v) } }
        }
        SubHeading("Quiet hours")
        GroupCard {
            SwitchRow("Quiet hours", "No notifications during this window.", s.quietEnabled, Icons.Default.Bedtime) { v ->
                vm.updateSettings { it.copy(quietEnabled = v) }
            }
            if (s.quietEnabled) {
                RowDivider()
                HourStepper("From", s.quietStart) { h -> vm.updateSettings { it.copy(quietStart = h) } }
                HourStepper("Until", s.quietEnd) { h -> vm.updateSettings { it.copy(quietEnd = h) } }
            }
        }
        SubHeading("System")
        GroupCard {
            NavRow(Icons.Default.VolumeUp, "Sound & vibration", "Opens your phone's channel settings") {
                runCatching { ctx.startActivity(Notifier.channelSettingsIntent(ctx, requests = false)) }
            }
            RowDivider()
            NavRow(Icons.Default.NotificationsActive, "Allow or block notifications", "Opens your phone's app settings") {
                runCatching {
                    ctx.startActivity(
                        Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, ctx.packageName)
                    )
                }
            }
        }
        Footnote("Mute a single chat from its info page.")
    }
}

// ───────────────────────── privacy & security ─────────────────────────

@Composable
fun PrivacyScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    SettingsPage("Privacy & Security", onBack = { vm.back() }) {
        SubHeading("Who can find you")
        GroupCard {
            val findable = ui.me?.discoverable ?: true
            SwitchRow(
                "Show me in search",
                if (findable) "Others can find you by @${ui.me?.username ?: "username"}" else "Hidden. Invite codes still work.",
                findable, Icons.Default.PersonSearch,
            ) { v -> vm.setDiscoverable(v) }
            RowDivider()
            NavRow(Icons.Default.Block, "Blocked people", "See and unblock") { vm.openPage(Page.Blocked) }
        }
        SubHeading("Activity")
        GroupCard {
            val me = ui.me
            SwitchRow("Show when I'm online", "Green dot next to your name", me?.showOnline ?: true, Icons.Default.Circle) { v -> vm.setPresenceSettings(online = v) }
            RowDivider()
            SwitchRow("Show last seen", "When you were last active", me?.showLastSeen ?: true, Icons.Default.Schedule) { v -> vm.setPresenceSettings(lastSeen = v) }
            RowDivider()
            SwitchRow("Show story views", "Off = you can't see who viewed yours, and they can't see you viewed theirs", me?.showStoryViews ?: true, Icons.Default.Visibility) { v -> vm.setPresenceSettings(storyViews = v) }
        }
        SubHeading("This phone")
        GroupCard {
            SwitchRow(
                "App lock", "Fingerprint, face or screen lock",
                s.appLock, Icons.Default.Fingerprint,
            ) { v ->
                if (!v) vm.updateSettings { it.copy(appLock = false) }
                else {
                    val can = BiometricManager.from(ctx).canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    if (can == BiometricManager.BIOMETRIC_SUCCESS) vm.updateSettings { it.copy(appLock = true) }
                    else vm.say("Set up a fingerprint or screen lock in your phone's settings first.")
                }
            }
            RowDivider()
            SwitchRow(
                "Hide app content", "No screenshots, hidden in recent apps",
                s.secureScreen, Icons.Default.VisibilityOff,
            ) { v -> vm.updateSettings { it.copy(secureScreen = v) } }
        }
    }
}

// ───────────────────────── storage ─────────────────────────

@Composable
fun StorageScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val count by vm.messageCount.collectAsStateWithLifecycle()
    var confirmMessages by remember { mutableStateOf(false) }
    var confirmAccount by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    val username = ui.me?.username ?: ""
    SettingsPage("Storage and Data", onBack = { vm.back() }) {
        SubHeading("On this phone")
        GroupCard {
            InfoRow("Messages cached", "$count", "Kept so chats open instantly and work offline.")
            RowDivider()
            NavRow(Icons.Default.Refresh, "Rebuild message cache", "Download everything again. Unsent messages are kept.") { vm.rebuildCache() }
            RowDivider()
            NavRow(Icons.Default.History, "Clear recent searches", if (ui.recent.isEmpty()) "Nothing to clear" else "${ui.recent.size} saved") { vm.clearRecent() }
        }
        SubHeading("On the server")
        GroupCard {
            InfoRow("Profile", "Name, photo, bio", null)
            RowDivider()
            InfoRow("Messages", "Kept until a chat ends", null)
            RowDivider()
            InfoRow("Photos, files, voice", "Coming soon", null)
        }
        SubHeading("Delete your data")
        GroupCard {
            NavRow(Icons.Default.DeleteSweep, "Delete my messages", "Removes every message you sent from the server", danger = true) { confirmMessages = true }
            RowDivider()
            NavRow(Icons.Default.PersonRemove, "Delete my account", "Erases your profile, chats and messages", danger = true) { typed = ""; confirmAccount = true }
        }
    }
    if (confirmMessages) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmMessages = false },
        title = { Text("Delete your messages?") },
        text = { Text("Every message you sent is removed from the server and disappears for the people in those chats. Copies already on other people's phones can't be removed. Your account and chats stay.") },
        confirmButton = { TextButton(onClick = { confirmMessages = false; vm.deleteMyMessages() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmMessages = false }) { Text("Cancel") } },
    )
    if (confirmAccount) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmAccount = false },
        title = { Text("Delete your account?") },
        text = {
            Column {
                Text("This permanently erases your profile, your photos, your chats and every message you sent. It can't be undone, and @$username becomes available to anyone. Copies already on other people's phones can't be removed.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(typed, { typed = it }, singleLine = true, label = { Text("Type $username to confirm") })
            }
        },
        confirmButton = {
            TextButton(enabled = typed.trim().equals(username, ignoreCase = true) && !ui.busy, onClick = { confirmAccount = false; vm.deleteAccount() }) {
                Text("Delete forever", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirmAccount = false }) { Text("Cancel") } },
    )
}

// ───────────────────────── about ─────────────────────────

@Composable
fun AboutScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
    var tab by rememberSaveable { mutableStateOf(0) }
    val icon = remember { runCatching { AppIcons[currentIcon(ctx)].tile }.getOrNull() }
    SettingsPage("About", onBack = { vm.back() }) {
        GroupCard {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    androidx.compose.foundation.Image(painterResource(icon), null, Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)))
                    Spacer(Modifier.width(16.dp))
                }
                Column {
                    Text("FinChirp", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Version $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Simple chats, kept private.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        ChipRow(listOf(0 to "Features", 1 to "Coming soon", 2 to "Account"), tab) { tab = it }
        Spacer(Modifier.height(12.dp))
        when (tab) {
            0 -> GroupCard {
                AboutItem(Icons.Default.AlternateEmail, "Usernames, not phone numbers", "Find people by @username and send a chat request. They accept, decline or block.")
                RowDivider()
                AboutItem(Icons.Default.Groups, "Chats and groups", "One-to-one chats and groups of up to 30, with admins and roles.")
                RowDivider()
                AboutItem(Icons.Default.Poll, "Polls and announcements", "Ask the group a question, vote live, pin an announcement.")
                RowDivider()
                AboutItem(Icons.Default.CloudOff, "Works offline", "Messages are saved on your phone first and sent when you're back online.")
                RowDivider()
                AboutItem(Icons.Default.Search, "Search, mute, wallpapers", "Search inside a chat, mute it, block people, and set a wallpaper per chat.")
                RowDivider()
                AboutItem(Icons.Default.Brush, "Make it yours", "Profile banners, animated borders and photos, 16 app icons and 7 colour themes.")
                RowDivider()
                AboutItem(Icons.Default.Fingerprint, "App lock and screen privacy", "Unlock with fingerprint, face or screen lock. Block screenshots.")
                RowDivider()
                AboutItem(Icons.Default.NotificationsOff, "Quiet hours", "Choose what notifies you and when, down to message previews.")
            }
            1 -> GroupCard {
                AboutItem(Icons.Default.PermMedia, "Photos, voice, files", "Planned, with size limits and automatic deletion after 7 days.")
                RowDivider()
                AboutItem(Icons.Default.Lock, "End-to-end encryption", "Planned. Today messages are protected in transit and by access rules, but the server operator could technically read them.")
                RowDivider()
                AboutItem(Icons.Default.Flag, "Reporting and moderation", "Planned: report a message and have staff review it.")
            }
            else -> GroupCard {
                InfoRow("Signed in as", "@${ui.me?.username ?: ""}", "Your username is fixed.")
                RowDivider()
                InfoRow("Role", (ui.me?.role ?: "user").replaceFirstChar { it.uppercase() }, null)
                RowDivider()
                InfoRow("This phone", "Linked", "One account per phone. A second account can't be created on this phone, and a copy of the app data won't work on another phone.")
                RowDivider()
                InfoRow(
                    "Google backup", if (ui.googleLinked) "Connected" else "Not connected",
                    if (ui.googleLinked) (ui.googleEmail ?: "Your account can be restored on a new phone.")
                    else "Without it, clearing app data or losing this phone loses the account.",
                )
                if (!ui.googleLinked) {
                    androidx.compose.material3.Button(
                        onClick = { vm.startGoogleLink() }, enabled = !ui.googleBusy,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp),
                    ) { Text(if (ui.googleBusy) "Opening Google…" else "Connect Google") }
                }
            }
        }
    }
}

@Composable
private fun AboutItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        IconBadge(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ───────────────────────── staff ─────────────────────────

@Composable
fun StaffScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var target by rememberSaveable { mutableStateOf("") }
    val isAdmin = ui.me?.role == "admin"
    SettingsPage("Staff & roles", onBack = { vm.back() }) {
        SubHeading("Staff")
        if (ui.staff.isEmpty()) Footnote("Loading…")
        GroupCard {
            ui.staff.forEachIndexed { i, m ->
                if (i > 0) RowDivider()
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.displayName, fontWeight = FontWeight.Medium)
                        Text("@${m.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(m.role.replaceFirstChar { it.uppercase() }, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (isAdmin) {
            SubHeading("Change a role")
            OutlinedTextField(
                value = target, onValueChange = { target = it.lowercase().filter { c -> c != '@' && c != ' ' }.take(20) },
                label = { Text("Username") }, prefix = { Text("@") }, singleLine = true,
                keyboardOptions = KeyboardOptions.Default, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.setUserRole(target, "user") }, enabled = target.isNotEmpty() && !ui.busy) { Text("User") }
                OutlinedButton(onClick = { vm.setUserRole(target, "moderator") }, enabled = target.isNotEmpty() && !ui.busy) { Text("Moderator") }
                OutlinedButton(onClick = { vm.setUserRole(target, "admin") }, enabled = target.isNotEmpty() && !ui.busy) { Text("Admin") }
            }
            Footnote("The server checks your role on every change. You can't change your own role.")
        }
    }
}
