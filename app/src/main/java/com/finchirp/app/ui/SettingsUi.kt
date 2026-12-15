@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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

// ───────────────────────── hub ─────────────────────────

private class Entry(val title: String, val subtitle: String, val keywords: String, val page: Page, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val Entries = listOf(
    Entry("Account", "Username, name, session", "account profile username name role session recovery", Page.Account, Icons.Default.Person),
    Entry("Appearance", "Theme, accent, layout, text size, scenery", "appearance theme dark light black accent colour color layout density avatar shape text size font scenery night labels navigation", Page.Appearance, Icons.Default.Palette),
    Entry("Chat", "Bubbles, timestamps, ticks, Enter key", "chat bubble shape colour timestamps ticks enter send preview unread badge", Page.ChatSettings, Icons.Default.ChatBubble),
    Entry("Notifications", "Messages, groups, previews, quiet hours", "notifications messages groups requests preview quiet hours sound vibration", Page.Notifications, Icons.Default.Notifications),
    Entry("Privacy & Security", "Findability, blocked, app lock, screenshots", "privacy security find findable discoverable blocked block app lock fingerprint biometric screenshot secure", Page.Privacy, Icons.Default.Lock),
    Entry("Storage and Data", "Cache, recent searches, what is stored where", "storage data cache messages download recent searches clear rebuild", Page.Storage, Icons.Default.Storage),
    Entry("About", "Version, your data, honest limits", "about version data privacy limits", Page.About, Icons.Default.Info),
)

@Composable
fun SettingsHub(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    NightScreen {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp).statusBarsPadding(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.IconButton(onClick = { vm.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Text(
                    "Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                    color = if (LocalDark.current) NightAccent2 else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.IconButton(onClick = { searching = !searching; if (!searching) q = "" }) {
                    Icon(if (searching) Icons.Default.Close else Icons.Default.Search, "Search settings")
                }
            }
            if (searching) {
                TextField(
                    value = q, onValueChange = { q = it.take(30) }, singleLine = true,
                    placeholder = { Text("Search settings") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                val words = q.trim().lowercase().split(" ").filter { it.isNotEmpty() }
                val shown = Entries.filter { e -> words.all { w -> (e.title + " " + e.subtitle + " " + e.keywords).lowercase().contains(w) } }
                if (shown.isEmpty()) Footnote("Nothing matches \"$q\".")
                GroupCard {
                    shown.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        NavRow(e.icon, e.title, e.subtitle) { vm.openPage(e.page) }
                    }
                }
                Spacer(Modifier.height(24.dp).navigationBarsPadding())
            }
        }
    }
}

// ───────────────────────── account ─────────────────────────

@Composable
fun AccountScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val me = ui.me
    SettingsPage("Account", onBack = { vm.back() }) {
        if (me != null) {
            GroupCard {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(me.emoji, me.color, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(me.displayName, fontWeight = FontWeight.SemiBold)
                        Text("@${me.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RowDivider()
                NavRow(Icons.Default.Edit, "Edit profile", "Name, avatar, colour, bio") { vm.openPage(Page.EditProfile) }
            }
            SubHeading("Details")
            GroupCard {
                InfoRow("Username", "@${me.username}", "Fixed. It can't be changed after signing up.")
                RowDivider()
                InfoRow("Role", me.role.replaceFirstChar { it.uppercase() }, "Set on the server only. The app can't grant it.")
                RowDivider()
                InfoRow("Sign-in", "Anonymous (this phone)", "Clearing app data or uninstalling loses the account until Google sign-in and recovery are added.")
            }
            if (me.role != "user") {
                SubHeading("Staff")
                GroupCard { NavRow(Icons.Default.AdminPanelSettings, "Staff & roles", "Admins and moderators") { vm.openPage(Page.Staff) } }
            }
        }
    }
}

@Composable
private fun InfoRow(title: String, value: String, note: String?) {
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
                Text(Accents.getOrNull(s.accent)?.name ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            SwitchRow(
                "Findable by username",
                "Off = nobody can find you in search. People can still reach you with an invite code, or add you to a group if you're already their contact.",
                ui.me?.discoverable ?: true, Icons.Default.PersonSearch,
            ) { v -> vm.setDiscoverable(v) }
            RowDivider()
            NavRow(Icons.Default.Block, "Blocked people", "See and unblock") { vm.openPage(Page.Blocked) }
        }
        SubHeading("This phone")
        GroupCard {
            SwitchRow(
                "App lock", "Ask for fingerprint, face or screen lock each time the app opens.",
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
                "Hide app content", "Blocks screenshots and screen recording, and hides the app in the recent-apps view.",
                s.secureScreen, Icons.Default.VisibilityOff,
            ) { v -> vm.updateSettings { it.copy(secureScreen = v) } }
        }
        SubHeading("Honest limits")
        Footnote(
            "Messages are protected in transit and by access rules, but they are not end-to-end encrypted yet, " +
                "so the server operator could technically read them. End-to-end encryption, device management and backups are planned, not built."
        )
    }
}

// ───────────────────────── storage ─────────────────────────

@Composable
fun StorageScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val count by vm.messageCount.collectAsStateWithLifecycle()
    SettingsPage("Storage and Data", onBack = { vm.back() }) {
        SubHeading("On this phone")
        GroupCard {
            InfoRow("Messages cached", "$count", "Kept so chats open instantly and work offline.")
            RowDivider()
            NavRow(Icons.Default.Refresh, "Rebuild message cache", "Deletes the local copy and downloads it again. Unsent messages are kept.") { vm.rebuildCache() }
            RowDivider()
            NavRow(Icons.Default.History, "Clear recent searches", if (ui.recent.isEmpty()) "Nothing to clear" else "${ui.recent.size} saved") { vm.clearRecent() }
        }
        SubHeading("On the server")
        GroupCard {
            InfoRow("Profile", "Username, name, avatar, bio", null)
            RowDivider()
            InfoRow("Messages", "Until a chat ends", "Ending a chat deletes its messages for everyone in it.")
            RowDivider()
            InfoRow("Photos, files, voice", "Coming", "Will arrive with limits per file and per person, and automatic deletion after 7 days.")
        }
        SubHeading("Never leaves your phone")
        Footnote("Every setting in this app, per-chat wallpapers, read state and muted chats.")
    }
}

// ───────────────────────── about ─────────────────────────

@Composable
fun AboutScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
    SettingsPage("About", onBack = { vm.back() }) {
        GroupCard {
            InfoRow("FinChirp", "v$version", "Simple chats, kept private.")
            RowDivider()
            InfoRow("Signed in as", "@${ui.me?.username ?: ""}", null)
        }
        SubHeading("Your data")
        Footnote(
            "On the server: your username, display name, avatar, bio, and chat messages (deleted for everyone when a chat ends). " +
                "On this phone only: appearance, notification and privacy settings, wallpapers, muted chats, read state and your login."
        )
        Footnote("The account is anonymous for now: if you clear app data or uninstall, it can't be recovered. Google sign-in and recovery are next.")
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
