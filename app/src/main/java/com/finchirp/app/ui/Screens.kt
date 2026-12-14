@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel
import com.finchirp.app.Page
import com.finchirp.app.Stage
import com.finchirp.app.data.MyProfile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
private val dateTimeFmt = DateTimeFormatter.ofPattern("d MMM HH:mm")

fun formatTime(millis: Long): String {
    val t = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return if (t.toLocalDate() == LocalDate.now()) timeFmt.format(t) else dateTimeFmt.format(t)
}

@Composable
fun FinChirpApp(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(ui.error) {
        ui.error?.let { snack.showSnackbar(it); vm.clearError() }
    }
    LaunchedEffect(ui.info) {
        ui.info?.let { snack.showSnackbar(it); vm.clearInfo() }
    }
    BackHandler(enabled = ui.stage == Stage.Main && ui.page != Page.None) { vm.back() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            when (ui.stage) {
                Stage.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                Stage.SessionLost -> SessionLostScreen(vm)
                Stage.NeedProfile -> ProfileForm(
                    initial = null, busy = ui.busy, title = "Create your profile",
                    submitLabel = "Continue", onBack = null,
                ) { vm.createProfile(it) }
                Stage.Main -> when (ui.page) {
                    Page.None -> HomeScreen(vm)
                    Page.Chat -> ChatScreen(vm)
                    Page.Settings, Page.Appearance -> AppearanceScreen(vm)
                    Page.Notifications -> NotificationsScreen(vm)
                    Page.Privacy -> PrivacyScreen(vm)
                    Page.About -> AboutScreen(vm)
                    Page.NewGroup -> GroupForm(vm, editing = false)
                    Page.EditGroup -> GroupForm(vm, editing = true)
                    Page.ChatInfo -> ChatInfoScreen(vm)
                    Page.NewPoll -> PollForm(vm)
                    Page.EditProfile -> ProfileForm(
                        initial = ui.me, busy = ui.busy, title = "Edit profile",
                        submitLabel = "Save", onBack = { vm.back() },
                    ) { vm.updateProfile(it) }
                    Page.Blocked -> BlockedScreen(vm)
                    Page.Invite -> InviteScreen(vm)
                }
            }
            SnackbarHost(
                snack,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(16.dp),
            ) { Snackbar(it) }
        }
    }
}

// ───────────────────────── shared pieces ─────────────────────────

@Composable
fun Avatar(emoji: String?, color: Int, size: Dp = 48.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(avatarColor(color)),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji ?: "?", fontSize = (size.value * 0.5f).sp)
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

// ───────────────────────── profile ─────────────────────────

@Composable
fun ProfileForm(
    initial: MyProfile?,
    busy: Boolean,
    title: String,
    submitLabel: String,
    onBack: (() -> Unit)?,
    onSubmit: (MyProfile) -> Unit,
) {
    val isNew = initial == null
    var username by rememberSaveable { mutableStateOf(initial?.username ?: "") }
    var name by rememberSaveable { mutableStateOf(initial?.displayName ?: "") }
    var emoji by rememberSaveable { mutableStateOf(initial?.emoji ?: Emojis.first()) }
    var color by rememberSaveable { mutableStateOf(initial?.color ?: 0) }
    var bio by rememberSaveable { mutableStateOf(initial?.bio ?: "") }
    var discoverable by rememberSaveable { mutableStateOf(initial?.discoverable ?: true) }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(title, onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Avatar(emoji, color, 96.dp)
            }
            if (isNew) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { v -> username = v.lowercase().filter { it.isLetterOrDigit() && it.code < 128 || it == '_' }.take(20) },
                    label = { Text("Username") },
                    prefix = { Text("@") },
                    supportingText = { Text("3–20 characters: a-z, 0-9, _. Permanent. This is how people find you.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text("@${initial?.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30) },
                label = { Text("Display name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SectionLabel("Avatar")
            Emojis.chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { e ->
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .then(if (e == emoji) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 26.sp) }
                    }
                }
            }
            SectionLabel("Colour")
            AvatarColors.indices.toList().chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { i ->
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(AvatarColors[i])
                                .then(if (i == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = i },
                        )
                    }
                }
            }
            SectionLabel("About you")
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(140) },
                label = { Text("Bio / status (optional)") },
                supportingText = { Text("${bio.length}/140") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Findable by username", fontWeight = FontWeight.Medium)
                    Text(
                        "Off = people can only reach you with an invite code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = discoverable, onCheckedChange = { discoverable = it })
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Stored on the server: username, display name, avatar, bio. Your theme, notification " +
                    "settings, mute choices and read state stay on this phone only.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
        }
        Button(
            onClick = { onSubmit(MyProfile(username, name.trim(), emoji, color, bio.trim(), discoverable)) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp),
        ) { Text(if (busy) "Please wait…" else submitLabel) }
    }
}

@Composable
private fun SessionLostScreen(vm: MainViewModel) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Session lost", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(
            "This device no longer has the login for your account (app data was cleared or the session " +
                "was revoked). Accounts here are anonymous, so it can't be recovered. " +
                "Your old chats stay on the server until the other person ends them.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { vm.startOver() }, modifier = Modifier.fillMaxWidth()) { Text("Start over") }
    }
}
