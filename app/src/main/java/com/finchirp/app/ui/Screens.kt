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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import kotlinx.coroutines.delay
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

    // Splash shows for ~1.7 s (at least until the first screen is known), then cross-fades into the app.
    var splash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(1700); splash = false }
    val showSplash = splash || ui.stage == Stage.Loading

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        androidx.compose.animation.Crossfade(targetState = showSplash, animationSpec = androidx.compose.animation.core.tween(450), label = "splash") { onSplash ->
        if (onSplash) { SplashScreen() } else
        Box(Modifier.fillMaxSize()) {
            when (ui.stage) {
                Stage.Loading -> {}
                Stage.SessionLost -> SessionLostScreen(vm)
                Stage.NeedProfile -> ProfileForm(
                    initial = null, busy = ui.busy, title = "Create your profile",
                    submitLabel = "Continue", onBack = null,
                ) { vm.createProfile(it) }
                Stage.Main -> when (ui.page) {
                    Page.None -> HomeScreen(vm)
                    Page.Chat -> ChatScreen(vm)
                    Page.Settings -> SettingsHub(vm)
                    Page.Appearance -> AppearanceScreen(vm)
                    Page.ChatSettings -> ChatSettingsScreen(vm)
                    Page.Storage -> StorageScreen(vm)
                    Page.Staff -> StaffScreen(vm)
                    Page.Account -> AccountScreen(vm)
                    Page.ChatWallpaper -> ChatWallpaperScreen(vm)
                    Page.AvatarColour -> HomeScreen(vm)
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
}

// ───────────────────────── shared pieces ─────────────────────────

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

private enum class AvatarSet { Girls, Boys, Emoji }

@Composable
private fun UsernameStatus(u: String) {
    val ok = Regex("^[a-z0-9_]{3,20}$").matches(u)
    val text = when {
        u.isEmpty() -> "3–20 characters: a-z, 0-9 and _. You can't change it later."
        u.length < 3 -> "Too short. At least 3 characters."
        ok -> "Looks good. We check it's free when you finish."
        else -> "Only a-z, 0-9 and _ are allowed."
    }
    Text(
        text, style = MaterialTheme.typography.bodySmall,
        color = if (u.isNotEmpty() && !ok) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
private fun AvatarPicker(emoji: String, color: Int, onEmoji: (String) -> Unit, onColor: (Int) -> Unit) {
    var set by rememberSaveable { mutableStateOf(if (presetFor(emoji)?.female == false) AvatarSet.Boys else if (presetFor(emoji) != null) AvatarSet.Girls else AvatarSet.Emoji) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(AvatarSet.Girls to "Girls", AvatarSet.Boys to "Boys", AvatarSet.Emoji to "Emoji").forEach { (v, label) ->
            androidx.compose.material3.FilterChip(selected = set == v, onClick = { set = v }, label = { Text(label) }, shape = RoundedCornerShape(20.dp))
        }
    }
    Spacer(Modifier.height(12.dp))
    if (set == AvatarSet.Emoji) {
        Emojis.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { e ->
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .then(if (e == emoji) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                            .clickable { onEmoji(e) },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 26.sp) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Background colour", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        AvatarColors.indices.toList().chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { i ->
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(AvatarColors[i])
                            .then(if (i == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { onColor(i) },
                    )
                }
            }
        }
    } else {
        val list = Presets.filter { it.female == (set == AvatarSet.Girls) }
        list.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { p ->
                    val selected = emoji == "@" + p.key
                    Box(
                        Modifier.size(58.dp).clip(CircleShape)
                            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                            .clickable { onEmoji("@" + p.key) },
                        contentAlignment = Alignment.Center,
                    ) { AvatarArt(p, 52.dp) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Which set you browse is only used on this phone. It is not stored anywhere.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Gallery upload arrives with the media update.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * New profile: three short steps (handle, look, about). Editing an existing profile shows the same
 * sections on one scrolling page; the username is read-only there.
 */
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
    var step by rememberSaveable { mutableStateOf(0) }
    var username by rememberSaveable { mutableStateOf(initial?.username ?: "") }
    var name by rememberSaveable { mutableStateOf(initial?.displayName ?: "") }
    var emoji by rememberSaveable { mutableStateOf(initial?.emoji ?: "@g01") }
    var color by rememberSaveable { mutableStateOf(initial?.color ?: 0) }
    var bio by rememberSaveable { mutableStateOf(initial?.bio ?: "") }
    var discoverable by rememberSaveable { mutableStateOf(initial?.discoverable ?: true) }

    val usernameOk = Regex("^[a-z0-9_]{3,20}$").matches(username)
    val nameOk = name.trim().isNotEmpty()
    val build = { MyProfile(username, name.trim(), emoji, color, bio.trim(), discoverable, initial?.role ?: "user") }

    @Composable
    fun handleSection() {
        OutlinedTextField(
            value = username,
            onValueChange = { v -> username = v.lowercase().filter { (it in 'a'..'z') || (it in '0'..'9') || it == '_' }.take(20) },
            label = { Text("Username") }, prefix = { Text("@") }, singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
            modifier = Modifier.fillMaxWidth(),
        )
        UsernameStatus(username)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(30) },
            label = { Text("Display name") }, singleLine = true, shape = RoundedCornerShape(16.dp),
            supportingText = { Text("This is what people see in chats. ${name.length}/30") },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    @Composable
    fun aboutSection() {
        OutlinedTextField(
            value = bio, onValueChange = { bio = it.take(140) },
            label = { Text("Bio (optional)") }, supportingText = { Text("${bio.length}/140") },
            minLines = 3, maxLines = 5, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Findable by username", fontWeight = FontWeight.Medium)
                    Text(
                        "Off = nobody can find you in search. You can still use invite codes.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = discoverable, onCheckedChange = { discoverable = it })
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Stored on the server: username, display name, avatar and bio. Theme, notification settings, " +
                "mute choices and read state stay on this phone.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (isNew) "Create your profile" else title, onBack = if (isNew) (if (step > 0) ({ step -= 1 }) else null) else onBack)
        if (isNew) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { i ->
                    Box(
                        Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    )
                }
            }
            Text(
                when (step) { 0 -> "Step 1 of 3 · Your handle"; 1 -> "Step 2 of 3 · Your look"; else -> "Step 3 of 3 · About you" },
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (isNew) {
                androidx.compose.animation.AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (androidx.compose.animation.slideInHorizontally { it / 4 * dir } + androidx.compose.animation.fadeIn()) togetherWith
                            (androidx.compose.animation.slideOutHorizontally { -it / 4 * dir } + androidx.compose.animation.fadeOut())
                    },
                    label = "profileStep",
                ) { st ->
                    Column {
                        when (st) {
                            0 -> {
                                Spacer(Modifier.height(8.dp))
                                Text("Welcome to FinChirp", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Choose how people will find and see you.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(20.dp))
                                handleSection()
                            }
                            1 -> {
                                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Avatar(emoji, color, 104.dp) }
                                AvatarPicker(emoji, color, { emoji = it }, { color = it })
                            }
                            else -> {
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(emoji, color, 64.dp)
                                    Spacer(Modifier.width(14.dp))
                                    Column {
                                        Text(name.trim(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("@$username", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(20.dp))
                                aboutSection()
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Avatar(emoji, color, 104.dp) }
                Text("@${initial?.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(30) },
                    label = { Text("Display name") }, singleLine = true, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionLabel("Avatar")
                AvatarPicker(emoji, color, { emoji = it }, { color = it })
                SectionLabel("About you")
                aboutSection()
            }
            Spacer(Modifier.height(16.dp))
        }
        val last = !isNew || step == 2
        val canNext = when {
            !isNew -> nameOk
            step == 0 -> usernameOk && nameOk
            else -> true
        }
        Button(
            onClick = { if (last) onSubmit(build()) else step += 1 },
            enabled = canNext && !busy,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) { Text(if (busy) "Please wait…" else if (last) (if (isNew) "Create profile" else submitLabel) else "Continue") }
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
