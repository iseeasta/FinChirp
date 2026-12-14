@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page
import com.finchirp.app.data.HomeLayout
import com.finchirp.app.data.PreviewLevel
import com.finchirp.app.data.ThemeMode
import com.finchirp.app.push.Notifier

@Composable
private fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) ->
            FilterChip(selected = v == selected, onClick = { onSelect(v) }, label = { Text(label) })
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(60.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { onChange((hour + 23) % 24) }) { Text("−") }
        Text("%02d:00".format(hour), fontWeight = FontWeight.Medium)
        TextButton(onClick = { onChange((hour + 1) % 24) }) { Text("+") }
    }
}

@Composable
private fun SettingsPage(title: String, vm: MainViewModel, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title, onBack = { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            content()
            Spacer(Modifier.height(24.dp).navigationBarsPadding())
        }
    }
}

@Composable
fun AppearanceScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    SettingsPage("Appearance", vm) {
            Text("Theme", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            ChipRow(
                listOf(ThemeMode.System to "System", ThemeMode.Light to "Light", ThemeMode.Dark to "Dark", ThemeMode.Black to "Black"),
                s.theme,
            ) { v -> vm.updateSettings { it.copy(theme = v) } }

            Spacer(Modifier.height(16.dp))
            Text("Accent colour", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Accents.forEachIndexed { i, a ->
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(a.color)
                            .then(if (i == s.accent) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { vm.updateSettings { it.copy(accent = i) } },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Chat list layout", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            ChipRow(listOf(HomeLayout.Grid to "Cards (staggered)", HomeLayout.List to "List"), s.layout) { v ->
                vm.updateSettings { it.copy(layout = v) }
            }

            Spacer(Modifier.height(16.dp))
            Text("Text size", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            ChipRow(listOf(0 to "Small", 1 to "Normal", 2 to "Large"), s.textSize) { v ->
                vm.updateSettings { it.copy(textSize = v) }
            }

    }
}

@Composable
fun NotificationsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    SettingsPage("Notifications", vm) {
            SwitchRow("New messages", null, s.notifyMessages) { v -> vm.updateSettings { it.copy(notifyMessages = v) } }
            SwitchRow("Chat requests", null, s.notifyRequests) { v -> vm.updateSettings { it.copy(notifyRequests = v) } }
            Spacer(Modifier.height(8.dp))
            Text("What a notification shows", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            ChipRow(
                listOf(PreviewLevel.Hidden to "Nothing", PreviewLevel.Sender to "Sender", PreviewLevel.Full to "Sender + message"),
                s.preview,
            ) { v -> vm.updateSettings { it.copy(preview = v) } }
            Text(
                "Pushes never carry message text. Your phone downloads the message itself, then builds the notification locally.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(8.dp))
            SwitchRow("Quiet hours", "No notifications during this window", s.quietEnabled) { v ->
                vm.updateSettings { it.copy(quietEnabled = v) }
            }
            if (s.quietEnabled) {
                HourStepper("From", s.quietStart) { h -> vm.updateSettings { it.copy(quietStart = h) } }
                HourStepper("Until", s.quietEnd) { h -> vm.updateSettings { it.copy(quietEnd = h) } }
            }
            Spacer(Modifier.height(8.dp))
            Text("Mute a single chat from the ⋮ menu inside it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { runCatching { ctx.startActivity(Notifier.channelSettingsIntent(ctx, requests = false)) } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Sound & vibration (system settings)") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        ctx.startActivity(
                            Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, ctx.packageName)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Allow or block notifications") }

    }
}

@Composable
fun PrivacyScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    SettingsPage("Privacy & security", vm) {
        SectionLabel("Who can find you")
        SwitchRow(
            "Findable by username",
            "Off = nobody can find you in search. People can still reach you with an invite code or by adding you to a group if you're already their contact.",
            ui.me?.discoverable ?: true,
        ) { v -> vm.setDiscoverable(v) }
        SectionLabel("Blocked")
        OutlinedButton(onClick = { vm.openPage(Page.Blocked) }, modifier = Modifier.fillMaxWidth()) { Text("Blocked people") }
        SectionLabel("Coming later")
        Text(
            "App lock, screenshot privacy, end-to-end encryption, device management and backups are not built yet. " +
                "Until end-to-end encryption exists, messages are protected in transit and by access rules, " +
                "but the server operator could read them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AboutScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    SettingsPage("About", vm) {
        SectionLabel("Your data")
            Text(
                "On the server: your username, display name, avatar, bio, and chat messages (deleted for both of " +
                    "you when a chat ends). On this phone only: theme, accent, layout, text size, notification " +
                    "settings, muted chats, read state, and the login for your anonymous account.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Signed in as @${ui.me?.username ?: ""}. The account is anonymous: if you clear app data or uninstall, it can't be recovered.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}
