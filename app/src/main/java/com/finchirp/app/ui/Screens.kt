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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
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
                Stage.OtherDevice -> OtherDeviceScreen(vm)
                Stage.NeedProfile -> CreateProfileScreen(busy = ui.busy, onRestore = { vm.startGoogleRestore() }) { vm.createProfile(it) }
                Stage.Main -> when (ui.page) {
                    Page.None -> HomeScreen(vm)
                    Page.Chat -> ChatScreen(vm)
                    Page.Appearance -> AppearanceScreen(vm)
                    Page.ChatSettings -> ChatSettingsScreen(vm)
                    Page.Storage -> StorageScreen(vm)
                    Page.Staff -> StaffScreen(vm)
                    Page.SettingsHub -> SettingsHubScreen(vm)
                    Page.BadgeAdmin -> BadgeAdminScreen(vm)
                    Page.ChatWallpaper -> ChatWallpaperScreen(vm)
                    Page.Notifications -> NotificationsScreen(vm)
                    Page.Privacy -> PrivacyScreen(vm)
                    Page.About -> AboutScreen(vm)
                    Page.NewGroup -> GroupForm(vm, editing = false)
                    Page.EditGroup -> GroupForm(vm, editing = true)
                    Page.ChatInfo -> ChatInfoScreen(vm)
                    Page.NewPoll -> PollForm(vm)
                    Page.EditProfile -> EditProfileScreen(vm)
                    Page.Blocked -> BlockedScreen(vm)
                    Page.Invite -> InviteScreen(vm)
                    Page.Groups -> GroupsScreen(vm)
                    Page.Profile -> ProfileScreen(vm)
                    Page.FollowList -> FollowListScreen(vm)
                    Page.Create -> CreateScreen(vm)
                    Page.Post -> PostScreen(vm)
                    Page.Project -> ProjectScreen(vm)
                    Page.NewProject -> NewProjectScreen(vm)
                    Page.Stories -> StoryViewerScreen(vm)
                    Page.Viewers -> ViewersScreen(vm)
                    Page.StoryCompose -> StoryComposeScreen(vm)
                    Page.StorySettings -> StorySettingsScreen(vm)
                    Page.Contacts -> ContactsScreen(vm)
                }
            }
            BadgeSheetHost(vm)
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
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 0.dp),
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

/** First-run profile: handle, then "I am a…" (an avatar is assigned, not picked), then about. */
@Composable
fun CreateProfileScreen(busy: Boolean, onRestore: () -> Unit = {}, onSubmit: (MyProfile) -> Unit) {
    val steps = listOf("Account", "You", "Details", "Privacy")
    var step by rememberSaveable { mutableStateOf(0) }
    var username by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var girl by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var avatarKey by rememberSaveable { mutableStateOf("") }
    var birth by rememberSaveable { mutableStateOf<String?>(null) }
    var location by rememberSaveable { mutableStateOf("") }
    var interests by rememberSaveable { mutableStateOf(listOf<String>()) }
    var bio by rememberSaveable { mutableStateOf("") }
    var discoverable by rememberSaveable { mutableStateOf(true) }
    var showOnline by rememberSaveable { mutableStateOf(true) }
    var showSeen by rememberSaveable { mutableStateOf(true) }

    val usernameOk = Regex("^[a-z0-9_]{3,20}$").matches(username)
    val nameOk = name.trim().isNotEmpty()
    val last = step == steps.lastIndex

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Create your profile", onBack = if (step > 0) ({ step -= 1 }) else null)
        if (step == 0) androidx.compose.material3.TextButton(onClick = onRestore, modifier = Modifier.padding(horizontal = 12.dp)) {
            Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text("Already have an account? Restore with Google")
        }
        // step indicator: numbered dots with labels
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            steps.forEachIndexed { i, label ->
                val done = i < step
                val on = i <= step
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                        else Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (i < steps.lastIndex) Box(
                    Modifier.weight(1f).padding(horizontal = 6.dp).padding(bottom = 14.dp).height(2.dp).clip(RoundedCornerShape(1.dp))
                        .background(if (i < step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                )
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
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
                    Spacer(Modifier.height(12.dp))
                    when (st) {
                        0 -> {
                            Text("Create your account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Pick a unique username. People use it to find you.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(20.dp))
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
                                supportingText = { Text("Shown in chats and on your profile. ${name.length}/30") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        1 -> {
                            Text("Tell us who you are", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("This picks your starting avatar. You can switch to your own photo any time.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                listOf(true to "Girl", false to "Boy").forEach { (isGirl, label) ->
                                    val sel = girl == isGirl
                                    Box(
                                        Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(20.dp))
                                            .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                                            .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                                            .clickable {
                                                girl = isGirl
                                                avatarKey = Presets.filter { it.female == isGirl }.random().key
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) { Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                            if (girl != null && avatarKey.isNotEmpty()) {
                                Spacer(Modifier.height(24.dp))
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    BorderedAvatar("glow", 120.dp) { Avatar("@$avatarKey", 0, 120.dp, circle = true) }
                                    Spacer(Modifier.height(10.dp))
                                    Text("Meet your avatar", fontWeight = FontWeight.SemiBold)
                                    Text("Assigned at random. It isn't stored as a gender on your profile.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                        }
                        2 -> {
                            Text("Add some details", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("All optional. They appear on your profile, and you can edit them later.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(20.dp))
                            BirthdayField(birth) { birth = it }
                            Text("Only your age is shown, never your birthday. You must be 13 or older.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                            Spacer(Modifier.height(14.dp))
                            LocationField(location) { location = it }
                            Spacer(Modifier.height(18.dp))
                            InterestPicker(interests) { interests = it }
                            Spacer(Modifier.height(18.dp))
                            OutlinedTextField(
                                value = bio, onValueChange = { bio = it.take(140) },
                                label = { Text("Bio (optional)") }, supportingText = { Text("${bio.length}/140") },
                                minLines = 3, maxLines = 5, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        else -> {
                            Text("Review and privacy", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("This is how your profile starts out.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(16.dp))
                            GroupCard {
                                Box {
                                    ProfileBanner("p:night", Modifier.fillMaxWidth().height(96.dp), fade = false)
                                    Row(Modifier.padding(top = 56.dp, start = 16.dp, end = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.Bottom) {
                                        BorderedAvatar("glow", 72.dp) { Avatar("@$avatarKey", 0, 72.dp, circle = true) }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.padding(bottom = 4.dp)) {
                                            Text(name.trim(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                            Text("@$username", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (bio.isNotBlank() || interests.isNotEmpty() || location.isNotBlank()) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                                    if (bio.isNotBlank()) Text(bio.trim(), style = MaterialTheme.typography.bodyMedium)
                                    if (location.isNotBlank()) Text(location.trim(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (interests.isNotEmpty()) Text(interests.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            GroupCard {
                                SwitchRow("Show me in search", if (discoverable) "Others can find you by @$username" else "Hidden. Invite codes still work.", discoverable) { discoverable = it }
                                RowDivider()
                                SwitchRow("Show when I'm online", "Green dot next to your name", showOnline) { showOnline = it }
                                RowDivider()
                                SwitchRow("Show last seen", "When you were last active", showSeen) { showSeen = it }
                            }
                            Footnote("You can change all of this later in Privacy & Security.")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        val canNext = when (step) { 0 -> usernameOk && nameOk; 1 -> girl != null && avatarKey.isNotEmpty(); else -> true }
        Button(
            onClick = {
                if (!last) step += 1
                else onSubmit(
                    MyProfile(
                        username, name.trim(), "@$avatarKey", 0, bio.trim(), discoverable,
                        location = location.trim(), birth = birth, interests = interests.joinToString(", "),
                        showOnline = showOnline, showLastSeen = showSeen,
                    )
                )
            },
            enabled = canNext && !busy,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) { Text(if (busy) "Please wait…" else if (last) "Create profile" else "Continue") }
    }
}

/** Edit profile: banner + bordered avatar on top, then name, photo, banner, border and bio. Username is fixed. */
@Composable
fun EditProfileScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val me = ui.me ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var name by rememberSaveable { mutableStateOf(me.displayName) }
    var bio by rememberSaveable { mutableStateOf(me.bio) }
    var emoji by rememberSaveable { mutableStateOf(me.emoji) }
    var banner by rememberSaveable { mutableStateOf(me.banner) }
    var border by rememberSaveable { mutableStateOf(me.border) }
    var birth by rememberSaveable { mutableStateOf(me.birth) }
    var location by rememberSaveable { mutableStateOf(me.location) }
    var interests by rememberSaveable { mutableStateOf(parseInterests(me.interests)) }
    var newAvatar by remember { mutableStateOf<Pair<ByteArray, android.graphics.Bitmap>?>(null) }
    var newBanner by remember { mutableStateOf<Pair<ByteArray, android.graphics.Bitmap>?>(null) }

    val pickAvatar = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) prepareJpeg(ctx, uri, 512, 1f)?.let { newAvatar = it } ?: vm.say("Couldn't read that image.")
    }
    val pickBanner = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) prepareJpeg(ctx, uri, 1080, 2f)?.let { newBanner = it } ?: vm.say("Couldn't read that image.")
    }
    val imageOnly = androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth()) {
                ProfileBanner(banner, Modifier.matchParentSize(), localBytes = newBanner?.second)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    ScreenHeader("Edit profile", onBack = { vm.back() })
                    Spacer(Modifier.height(16.dp))
                    Box {
                        BorderedAvatar(border, 104.dp) {
                            val bmp = newAvatar?.second
                            if (bmp != null) androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(), contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(104.dp),
                            ) else Avatar(emoji, me.color, 104.dp, circle = true)
                        }
                        Box(
                            Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                                .clickable { pickAvatar.launch(imageOnly) }.padding(8.dp),
                        ) { Icon(Icons.Default.CameraAlt, "Upload photo", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp)) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("@${me.username}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(28.dp))
                }
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(30) },
                    label = { Text("Display name") }, singleLine = true, shape = RoundedCornerShape(16.dp),
                    supportingText = { Text("${name.length}/30") },
                    modifier = Modifier.fillMaxWidth(),
                )

                SubHeading("Photo")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedButton(onClick = { pickAvatar.launch(imageOnly) }, shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text("Upload photo")
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = { newAvatar = null; emoji = vm.assignedAvatar() },
                        enabled = newAvatar != null || parseCustomPhoto(emoji) != null,
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("Use assigned avatar") }
                }
                Footnote("Your anime avatar was assigned when you joined. Photos are cropped square and shrunk on your phone before upload.")

                SubHeading("Banner")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(width = 96.dp, height = 60.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable { pickBanner.launch(imageOnly) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.AddPhotoAlternate, null, tint = MaterialTheme.colorScheme.primary)
                            Text("Upload", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    BannerPresets.forEach { (key, label) ->
                        val sel = newBanner == null && banner == "p:$key"
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(width = 96.dp, height = 60.dp).clip(RoundedCornerShape(14.dp))
                                    .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                    .clickable { newBanner = null; banner = "p:$key" },
                            ) { ProfileBanner("p:$key", Modifier.fillMaxSize(), fade = false) }
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Footnote("The bottom of the banner fades into the page, so don't put anything important there.")

                SubHeading("Avatar border")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BorderStyles.forEach { (key, label) ->
                        val sel = border == key
                        Column(
                            Modifier.clip(RoundedCornerShape(16.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { border = key }.padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BorderedAvatar(key, 48.dp) { Avatar(emoji, me.color, 48.dp, circle = true) }
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                SubHeading("About you")
                OutlinedTextField(
                    value = bio, onValueChange = { bio = it.take(140) },
                    placeholder = { Text("Bio (optional)") }, supportingText = { Text("${bio.length}/140") },
                    minLines = 3, maxLines = 5, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(20.dp))
                SubHeading("Details")
                BirthdayField(birth) { birth = it }
                Spacer(Modifier.height(12.dp))
                LocationField(location) { location = it }
                Spacer(Modifier.height(16.dp))
                InterestPicker(interests) { interests = it }
                Footnote("Photos and banners are public to anyone who can see your profile. Don't upload anything you wouldn't post openly.")
                Spacer(Modifier.height(16.dp))
            }
        }
        Button(
            onClick = { vm.updateProfile(me.copy(displayName = name.trim(), bio = bio.trim(), emoji = emoji, banner = banner, border = border, birth = birth, location = location.trim(), interests = interests.joinToString(", ")), newAvatar?.first, newBanner?.first) },
            enabled = name.trim().isNotEmpty() && !ui.busy,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) { Icon(Icons.Default.Check, null); Spacer(Modifier.width(8.dp)); Text(if (ui.busy) "Saving…" else "Save") }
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
        Button(onClick = { vm.startGoogleRestore() }, modifier = Modifier.fillMaxWidth()) { Text("Restore with Google") }
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.OutlinedButton(onClick = { vm.startOver() }, modifier = Modifier.fillMaxWidth()) { Text("Start over") }
    }
}

@Composable
private fun OtherDeviceScreen(vm: MainViewModel) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Account active on another phone", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(
            "This account is tied to a different phone, and one account can only be used on one phone. " +
                "If you moved to this phone, restore it with the Google account you connected as backup.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { vm.startGoogleRestore() }, modifier = Modifier.fillMaxWidth()) { Text("Restore with Google") }
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.OutlinedButton(onClick = { vm.startOver() }, modifier = Modifier.fillMaxWidth()) { Text("Remove this copy") }
    }
}
