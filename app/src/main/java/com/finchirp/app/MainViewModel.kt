package com.finchirp.app

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.finchirp.app.data.BlockRow
import com.finchirp.app.data.ContactRow
import com.finchirp.app.data.MemberInfo
import com.finchirp.app.data.PersonRow
import com.finchirp.app.data.PollRow
import com.finchirp.app.data.ChatEntity
import com.finchirp.app.data.MessageEntity
import com.finchirp.app.data.MyProfile
import com.finchirp.app.data.OpResult
import com.finchirp.app.data.RequestRow
import com.finchirp.app.data.SearchHit
import com.finchirp.app.push.Notifier
import com.finchirp.app.push.Push
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Stage { Loading, SessionLost, NeedProfile, OtherDevice, Main }
enum class Tab { Chats, Search, Requests, Me }
enum class Page {
    None, Chat, EditProfile, Blocked, Invite,
    Appearance, Notifications, Privacy, About, NewGroup, EditGroup, ChatInfo, NewPoll,
    ChatSettings, Storage, Staff, ChatWallpaper, Groups, Contacts,
    Profile, FollowList, Create, Stories, Viewers, StoryCompose, StorySettings, Post, BadgeAdmin, Project, NewProject, SettingsHub,
}
enum class ChatFilter { All, Unread, Groups, Direct }

data class ChatItem(val chat: ChatEntity, val lastBody: String?, val lastAt: Long, val unread: Int)

data class UiState(
    val stage: Stage = Stage.Loading,
    val tab: Tab = Tab.Chats,
    val page: Page = Page.None,
    val roomId: String? = null,
    val myId: String? = null,
    val me: MyProfile? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val requests: List<RequestRow> = emptyList(),
    val blocks: List<BlockRow> = emptyList(),
    val query: String = "",
    val results: List<SearchHit>? = null, // null = nothing searched yet
    val inviteCode: String? = null,
    val filter: ChatFilter = ChatFilter.All,
    val people: Map<String, PersonRow> = emptyMap(),
    val members: List<MemberInfo> = emptyList(),
    val contacts: List<ContactRow> = emptyList(),
    val polls: Map<String, PollRow> = emptyMap(), // keyed by the poll's message id
    val recent: List<String> = emptyList(),
    val announce: Boolean = false,
    val staff: List<com.finchirp.app.data.StaffRow> = emptyList(),
    val quote: String? = null,
    val partner: com.finchirp.app.data.PublicProfile? = null,
    val extras: com.finchirp.app.data.GroupExtras? = null,
    val chatSearch: String? = null, // non-null while the in-chat search bar is open
    val hub: Boolean = false, // true while browsing sub-pages opened from the Settings hub
    // social
    val prevPage: Page = Page.None,
    val card: com.finchirp.app.data.ProfileCard? = null,
    val cardPosts: List<com.finchirp.app.data.PostRow> = emptyList(),
    val cardMutuals: List<com.finchirp.app.data.MiniPerson> = emptyList(),
    val followList: List<com.finchirp.app.data.MiniPerson> = emptyList(),
    val followKind: String = "followers",
    val feed: List<com.finchirp.app.data.PostRow> = emptyList(),
    val feedMode: Int = 0,
    val googleLinked: Boolean = false,
    val googleEmail: String? = null,
    val googleBusy: Boolean = false,
    val projects: List<com.finchirp.app.data.ProjectRow> = emptyList(),
    val cardProjects: List<com.finchirp.app.data.ProjectRow> = emptyList(),
    val openProject: com.finchirp.app.data.ProjectRow? = null,
    val projectComments: List<com.finchirp.app.data.CommentRow> = emptyList(),
    val projectFrom: Page = Page.None,
    val badgeSheet: com.finchirp.app.data.BadgeInfo? = null,
    val adminUser: com.finchirp.app.data.AdminUser? = null,
    val audit: List<com.finchirp.app.data.AuditRow> = emptyList(),
    val postFrom: Page = Page.None,
    val openPost: com.finchirp.app.data.PostRow? = null,
    val comments: List<com.finchirp.app.data.CommentRow> = emptyList(),
    val commentSort: String = "new",
    val postHits: List<com.finchirp.app.data.PostRow>? = null,
    val stories: List<com.finchirp.app.data.StoryRow> = emptyList(),
    val storyOf: String? = null, // username whose stories are being watched
    val viewers: List<com.finchirp.app.data.ViewerRow> = emptyList(),
    val presence: Map<String, com.finchirp.app.data.PresenceRow> = emptyMap(),
    val createStory: Boolean = false,
    val storyDraft: ByteArray? = null,
)

private val USERNAME = Regex("^[a-z0-9_]{3,20}$")

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val theApp = app as App
    private val repo = theApp.repo
    private val prefs = repo.prefs
    val settings = repo.settings.state
    val wallpapers = repo.settings.wallpapers
    fun setWallpaper(roomId: String, index: Int) = repo.settings.setWallpaper(roomId, index)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    val chats: StateFlow<List<ChatItem>> = combine(repo.observeChats(), repo.observeLast(), repo.observeUnread()) { cs, last, unread ->
        val lastBy = last.associateBy { it.roomId }
        val unreadBy = unread.associate { it.roomId to it.n }
        cs.map { c ->
            val l = lastBy[c.roomId]
            ChatItem(c, l?.body, l?.createdAt ?: c.joinedAt, unreadBy[c.roomId] ?: 0)
        }.sortedByDescending { it.lastAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<MessageEntity>> = _ui.map { it.roomId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.observe(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val unsent: StateFlow<Int> = _ui.map { it.roomId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(0) else repo.observeUnsent(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val requestBadge: StateFlow<Int> = _ui.map { s -> s.requests.count { it.direction == "incoming" } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private var foreground = false
    private var realtimeJob: Job? = null

    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            viewModelScope.launch { syncIfPossible() }
        }
    }

    private var pendingGoogle: String? = null

    init {
        runCatching { connectivity.registerDefaultNetworkCallback(networkCallback) }
        viewModelScope.launch { boot() }
        viewModelScope.launch {
            runCatching { repo.awaitAuth() }
            repo.supabase.auth.sessionStatus.collect { st ->
                if (st !is io.github.jan.supabase.auth.status.SessionStatus.Authenticated) return@collect
                val restore = pendingGoogle == "restore" ||
                    (pendingGoogle == null && _ui.value.stage in listOf(Stage.NeedProfile, Stage.SessionLost) && repo.googleLinked())
                val link = pendingGoogle == "link"
                if (!restore && !link) { refreshGoogle(); return@collect }
                pendingGoogle = null
                if (link) { refreshGoogle(); _ui.update { it.copy(googleBusy = false, info = "Google account connected") }; return@collect }
                finishRestore()
            }
        }
    }

    fun refreshGoogle() = _ui.update { it.copy(googleLinked = repo.googleLinked(), googleEmail = repo.googleEmail()) }

    fun startGoogleLink() = viewModelScope.launch {
        pendingGoogle = "link"
        _ui.update { it.copy(googleBusy = true, error = null) }
        runCatching { repo.linkGoogle() }.onFailure {
            pendingGoogle = null
            _ui.update { s -> s.copy(googleBusy = false, error = "Couldn't start Google sign-in. Google sign-in may not be enabled on the server yet.") }
        }
    }

    fun startGoogleRestore() = viewModelScope.launch {
        pendingGoogle = "restore"
        _ui.update { it.copy(googleBusy = true, error = null) }
        runCatching { repo.signInGoogle() }.onFailure {
            pendingGoogle = null
            _ui.update { s -> s.copy(googleBusy = false, error = "Couldn't start Google sign-in. Google sign-in may not be enabled on the server yet.") }
        }
    }

    private suspend fun finishRestore() {
        val bound = repo.bindDevice(move = true)
        if (bound != "ok") { _ui.update { it.copy(googleBusy = false, error = "This phone is tied to a different account.") }; return }
        refreshGoogle()
        val remote = runCatching { repo.fetchMyProfile() }.getOrNull()
        _ui.update { it.copy(googleBusy = false, myId = repo.myId()) }
        if (remote != null) {
            prefs.profile = remote
            _ui.update { it.copy(me = remote, info = "Welcome back, ${remote.displayName}") }
            enterMain()
        } else {
            _ui.update { it.copy(stage = Stage.NeedProfile, info = "No FinChirp account is linked to this Google account yet. Create your profile; Google backup is already connected.") }
        }
    }

    override fun onCleared() {
        runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
    }

    // ───── lifecycle ─────

    fun onStart() {
        foreground = true
        theApp.foreground = true
        Notifier.clearRequests(theApp)
        if (_ui.value.stage == Stage.Main) {
            Push.registerCurrentToken(theApp)
            ensureRealtime()
            viewModelScope.launch { syncIfPossible(); refreshRequests(); refreshPeople(); refreshPolls() }
            startPresence()
        }
    }

    private var presenceJob: kotlinx.coroutines.Job? = null
    private fun startPresence() {
        presenceJob?.cancel()
        presenceJob = viewModelScope.launch {
            while (true) {
                runCatching { repo.social.touch() }
                refreshPresence()
                refreshStories()
                delay(60_000)
            }
        }
    }

    suspend fun refreshPresence() {
        val names = chats.value.filter { !it.chat.isGroup }.mapNotNull { it.chat.partnerUsername }
        runCatching { repo.social.presence(names) }.onSuccess { l -> _ui.update { it.copy(presence = l.associateBy { r -> r.username }) } }
    }

    suspend fun refreshStories() {
        runCatching { repo.social.stories() }.onSuccess { l -> _ui.update { it.copy(stories = l) } }
    }

    fun onStop() {
        foreground = false
        theApp.foreground = false
        realtimeJob?.cancel()
        realtimeJob = null
        presenceJob?.cancel()
    }

    // ───── boot ─────

    private suspend fun boot() {
        val hadIdentity = prefs.myId != null
        val authChecked = try { repo.awaitAuth(); true } catch (e: Exception) { false }

        // Never silently mint a new identity when this phone has data tied to the old one.
        if (authChecked && !repo.hasSession() && hadIdentity) {
            _ui.update { it.copy(stage = Stage.SessionLost) }
            return
        }
        _ui.update { it.copy(myId = prefs.myId, me = prefs.profile) }
        if (prefs.profile == null) {
            // Either a brand-new install, or a returning one whose profile only exists on the server.
            if (repo.hasSession()) {
                val remote = runCatching { repo.fetchMyProfile() }.getOrNull()
                if (remote != null) prefs.profile = remote
            }
        }
        if (prefs.profile == null) {
            _ui.update { it.copy(stage = Stage.NeedProfile) }
            return
        }
        if (repo.hasSession() && repo.bindDevice(move = false) == "other_device") {
            _ui.update { it.copy(stage = Stage.OtherDevice) }
            return
        }
        refreshGoogle()
        enterMain()
    }

    private suspend fun enterMain() {
        // Pick up role changes made on the server since the last launch.
        runCatching { repo.fetchMyProfile() }.getOrNull()?.let { prefs.profile = it }
        _ui.update { it.copy(stage = Stage.Main, me = prefs.profile, myId = repo.myId()) }
        if (repo.pendingCount() > 0) SyncWorker.schedule(getApplication())
        Push.registerCurrentToken(theApp)
        ensureRealtime()
        syncIfPossible()
        refreshRequests()
        _ui.update { it.copy(recent = prefs.recentSearches) }
    }

    // ───── profile ─────

    fun createProfile(p: MyProfile) = launchBusy {
        val err = validate(p, checkUsername = true)
        if (err != null) return@launchBusy fail(err)
        repo.ensureSignedIn()
        when (repo.bindDevice(move = false)) {
            "taken" -> return@launchBusy fail("This phone already has a FinChirp account that is backed up with Google. Tap \"Restore with Google\" to get it back.")
            "other_device" -> return@launchBusy fail("This account is tied to another phone.")
            "ip_limited" -> return@launchBusy fail("Too many new accounts were created from this network today. Try again tomorrow or switch networks.")
        }
        val res = repo.saveProfile(p)
        if (res.ok && p.emoji.startsWith("@")) prefs.assignedAvatar = p.emoji
        if (!res.ok) return@launchBusy fail(profileError(res))
        runCatching { repo.social.setPresenceSettings(p.showOnline, p.showLastSeen, p.showStoryViews) }
        enterMain()
    }

    /** Username can't change after creation (the server ignores it), so edits only touch the rest. */
    fun updateProfile(p: MyProfile, avatarJpeg: ByteArray? = null, bannerJpeg: ByteArray? = null) = launchBusy {
        val old = _ui.value.me ?: return@launchBusy
        var fixed = p.copy(username = old.username, role = old.role)
        val err = validate(fixed, checkUsername = false)
        if (err != null) return@launchBusy fail(err)
        val uid = repo.myId() ?: return@launchBusy fail("Not signed in.")
        try {
            if (avatarJpeg != null) fixed = fixed.copy(emoji = "@c:$uid:${repo.uploadProfilePhoto("avatar", avatarJpeg)}")
            if (bannerJpeg != null) fixed = fixed.copy(banner = "c:$uid:${repo.uploadProfilePhoto("banner", bannerJpeg)}")
        } catch (e: Exception) {
            val detail = (e.message ?: "").lineSequence().firstOrNull()?.take(120).orEmpty()
            return@launchBusy fail(
                if (e is java.io.IOException && e !is io.ktor.client.plugins.ResponseException) "Couldn't upload the photo. Check your connection and try again."
                else "The server rejected the photo. $detail"
            )
        }
        val res = repo.saveProfile(fixed)
        if (!res.ok) return@launchBusy fail(profileError(res))
        _ui.update { it.copy(me = fixed, page = Page.None, info = "Profile saved") }
        refreshChatsQuiet()
    }

    /** The avatar given at sign-up, so "use assigned avatar" can undo a custom photo. */
    fun assignedAvatar(): String = prefs.assignedAvatar
        ?: com.finchirp.app.ui.Presets.let { it[(me()?.username ?: "x").hashCode().and(0x7fffffff) % it.size] }.let { "@" + it.key }

    private fun me() = _ui.value.me

    fun setDiscoverable(v: Boolean) = launchBusy {
        val me = _ui.value.me ?: return@launchBusy
        val next = me.copy(discoverable = v)
        val res = repo.saveProfile(next)
        if (!res.ok) return@launchBusy fail(profileError(res))
        _ui.update { it.copy(me = next) }
    }

    private fun validate(p: MyProfile, checkUsername: Boolean): String? = when {
        checkUsername && !USERNAME.matches(p.username) -> "Username: 3–20 characters, a-z, 0-9 and _ only."
        p.displayName.trim().isEmpty() -> "Enter a display name."
        p.displayName.length > 30 -> "Display name is limited to 30 characters."
        p.bio.length > 140 -> "Bio is limited to 140 characters."
        else -> null
    }

    private fun profileError(r: OpResult) = when (r.error) {
        "bad_username" -> "That username isn't allowed."
        "username_taken" -> "That username is taken."
        else -> "Couldn't save your profile (${r.error})."
    }

    // ───── navigation ─────

    fun selectTab(t: Tab) {
        _ui.update { it.copy(tab = t, error = null) }
        if (t == Tab.Requests) viewModelScope.launch { refreshRequests() }
        if (t == Tab.Search) refreshFeed()
        if (t == Tab.Chats) viewModelScope.launch { refreshStories(); refreshPresence() }
    }

    fun openChat(roomId: String) {
        _ui.update { it.copy(page = Page.Chat, roomId = roomId, error = null, polls = emptyMap(), announce = false, members = emptyList(), chatSearch = null, extras = null) }
        Notifier.clearRoom(theApp, roomId)
        viewModelScope.launch { refreshPeople(); refreshPolls(); loadExtras() }
    }

    fun setFilter(f: ChatFilter) = _ui.update { it.copy(filter = f, tab = Tab.Chats) }

    fun openFromNotification(roomId: String?) {
        if (_ui.value.stage != Stage.Main) return
        if (roomId != null) openChat(roomId) else selectTab(Tab.Requests)
    }

    fun openPage(p: Page) {
        _ui.update { it.copy(page = p, error = null) }
        when (p) {
            Page.Blocked -> viewModelScope.launch { runCatching { refreshBlocks() } }
            Page.ChatInfo -> {
                viewModelScope.launch { runCatching { loadMembers() } }
                loadPartnerStyle()
            }
            Page.Contacts -> loadContacts()
            Page.Staff -> viewModelScope.launch { runCatching { repo.listStaff() }.onSuccess { l -> _ui.update { it.copy(staff = l) } } }
            else -> {}
        }
    }

    fun back() {
        _ui.update {
            when (it.page) {
                Page.Chat -> if (it.chatSearch != null) it.copy(chatSearch = null) else it.copy(page = Page.None, roomId = null)
                Page.Blocked -> it.copy(page = Page.Privacy)
                Page.FollowList -> it.copy(page = Page.Profile)
                Page.Viewers -> it.copy(page = Page.Stories)
                Page.StoryCompose -> it.copy(page = Page.None, storyDraft = null)
                Page.Stories -> it.copy(page = it.prevPage, storyOf = null)
                Page.Project -> it.copy(page = it.projectFrom, openProject = null, projectComments = emptyList())
                Page.NewProject -> it.copy(page = Page.None)
                Page.Post -> it.copy(page = it.postFrom, openPost = null, comments = emptyList())
                Page.Profile -> it.copy(page = it.prevPage, card = null)
                Page.ChatInfo, Page.NewPoll -> it.copy(page = Page.Chat)
                Page.ChatWallpaper -> it.copy(page = Page.ChatInfo)
                Page.EditGroup -> it.copy(page = Page.ChatInfo)
                Page.Appearance, Page.Notifications, Page.Privacy, Page.About, Page.ChatSettings, Page.Storage, Page.Staff, Page.BadgeAdmin, Page.Invite ->
                    it.copy(page = Page.SettingsHub)
                Page.EditProfile, Page.Groups, Page.Contacts, Page.SettingsHub -> it.copy(page = Page.None)
                Page.None -> it
                else -> it.copy(page = Page.None, inviteCode = null)
            }.copy(error = null)
        }
    }

    private fun loadPartnerStyle() {
        val room = _ui.value.roomId ?: return
        _ui.update { it.copy(partner = null) }
        viewModelScope.launch {
            val chat = chats.value.firstOrNull { it.chat.roomId == room }?.chat ?: return@launch
            val u = chat.partnerUsername
            if (chat.isGroup || u == null) return@launch
            val p = runCatching { repo.fetchPublicProfile(u) }.getOrNull()
            _ui.update { it.copy(partner = p) }
        }
    }

    fun startChatSearch() = _ui.update { it.copy(page = Page.Chat, chatSearch = "") }
    fun setChatSearch(q: String) = _ui.update { it.copy(chatSearch = q.take(40)) }
    fun say(msg: String) = _ui.update { it.copy(info = msg) }
    fun clearInfo() = _ui.update { it.copy(info = null) }
    fun clearError() = _ui.update { it.copy(error = null) }

    // ───── search + requests ─────

    fun searchFor(q: String) { setQuery(q); search() }
    fun clearRecent() { repo.clearSearches(); _ui.update { it.copy(recent = emptyList()) } }

    fun setQuery(q: String) = _ui.update { it.copy(query = q.lowercase().filter { c -> c != '@' && c != ' ' }.take(20)) }

    fun search() = launchBusy {
        val q = _ui.value.query
        if (q.length < 3) return@launchBusy fail("Type at least 3 characters of a username.")
        val hits = repo.search(q)
        repo.rememberSearch(q)
        _ui.update { it.copy(results = hits, recent = prefs.recentSearches) }
    }

    fun sendRequest(username: String) = launchBusy {
        val r = repo.sendRequest(username)
        if (!r.ok) {
            return@launchBusy fail(
                when (r.error) {
                    "not_found" -> "No one with that username."
                    "you_blocked_them" -> "You blocked this person. Unblock them in Settings first."
                    "already_chatting" -> "You're already chatting."
                    "already_requested" -> "A request is already pending."
                    "cooldown" -> "They declined recently. Try again in a week."
                    "rate_limited" -> "Too many requests. Try again later."
                    else -> "Couldn't send the request (${r.error})."
                }
            )
        }
        _ui.update { it.copy(info = if (r.status == "accepted") "You're connected" else "Request sent") }
        refreshRequests()
        refreshChatsQuiet()
        if (_ui.value.query.length >= 3) runCatching { _ui.update { s -> s.copy(results = repo.search(s.query)) } }
    }

    fun respond(id: String, action: String) = launchBusy {
        val r = repo.respondRequest(id, action)
        if (!r.ok) return@launchBusy fail("That request is no longer available.")
        refreshRequests()
        refreshChatsQuiet()
        if (action == "accept" && r.roomId != null) {
            _ui.update { it.copy(tab = Tab.Chats) }
            openChat(r.roomId)
        } else if (action == "block") {
            _ui.update { it.copy(info = "Blocked") }
        }
    }

    fun cancelRequest(id: String) = launchBusy {
        repo.cancelRequest(id)
        refreshRequests()
    }

    suspend fun refreshRequests() {
        try {
            val r = repo.listRequests()
            _ui.update { it.copy(requests = r) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // offline: keep what we have
        }
    }

    private suspend fun refreshBlocks() {
        val b = repo.listBlocks()
        _ui.update { it.copy(blocks = b) }
    }

    fun unblock(username: String) = launchBusy {
        repo.unblock(username)
        refreshBlocks()
    }

    // ───── invite codes ─────

    fun createInvite() = launchBusy {
        val res = repo.createRoom()
        refreshChatsQuiet()
        _ui.update { it.copy(inviteCode = res.code) }
    }

    fun joinWithCode(code: String) = launchBusy {
        val c = code.trim().uppercase()
        if (c.length < 8) return@launchBusy fail("The code is 8 characters.")
        val res = repo.joinRoom(c)
        if (!res.ok) {
            return@launchBusy fail(
                when (res.error) {
                    "invalid_code" -> "That code is invalid, expired or already used."
                    "rate_limited" -> "Too many wrong attempts. Try again in 10 minutes."
                    "room_full" -> "That room already has two people."
                    "own_code" -> "That's your own code. Share it with someone else."
                    "need_profile" -> "Create your profile first."
                    else -> "Couldn't join (${res.error})."
                }
            )
        }
        refreshChatsQuiet()
        _ui.update { it.copy(page = Page.None, inviteCode = null) }
        res.roomId?.let { openChat(it) }
    }

    // ───── chat ─────

    fun send(text: String) {
        val room = _ui.value.roomId ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val kind = if (_ui.value.announce) "announcement" else "text"
        _ui.update { it.copy(announce = false) }
        viewModelScope.launch {
            repo.enqueue(room, clean.take(2000), kind)
            syncIfPossible()
        }
    }

    fun setQuote(text: String?) = _ui.update { it.copy(quote = text) }

    fun setUserRole(username: String, role: String) = launchBusy {
        val r = repo.setUserRole(username.trim(), role)
        if (!r.ok) {
            return@launchBusy fail(
                when (r.error) {
                    "not_found" -> "No user with that username."
                    "cannot_change_self" -> "You can't change your own role."
                    "not_allowed" -> "Only admins can change roles."
                    else -> "Couldn't change the role (${r.error})."
                }
            )
        }
        repo.listStaff().let { l -> _ui.update { it.copy(staff = l, info = "Role updated") } }
    }

    fun toggleAnnounce() = _ui.update { it.copy(announce = !it.announce) }

    fun retry(id: String) = viewModelScope.launch { repo.retry(id); syncIfPossible() }
    fun retryAll() {
        val room = _ui.value.roomId ?: return
        viewModelScope.launch { repo.retryAllFailed(room); syncIfPossible() }
    }

    fun markRead() {
        val room = _ui.value.roomId ?: return
        viewModelScope.launch { repo.markRead(room); Notifier.clearRoom(theApp, room) }
    }

    fun setMuted(roomId: String, muted: Boolean) = viewModelScope.launch { repo.setMuted(roomId, muted) }

    fun blockPartner(username: String) = launchBusy {
        repo.blockUser(username)
        refreshChatsQuiet()
        _ui.update { it.copy(page = Page.None, roomId = null, info = "Blocked @$username") }
    }

    fun clearLocalChat(roomId: String) = viewModelScope.launch {
        repo.clearLocalChat(roomId)
        _ui.update { it.copy(info = "Cleared on this phone") }
    }

    fun rebuildCache() = launchBusy {
        repo.rebuildCache()
        _ui.update { it.copy(info = "Messages re-downloaded") }
    }

    val messageCount: StateFlow<Int> = repo.observeMessageCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun leaveChat(roomId: String) = launchBusy {
        repo.leaveRoom(roomId)
        _ui.update { it.copy(page = Page.None, roomId = null, info = "Left") }
    }

    // ───── groups ─────

    fun createGroup(name: String, emoji: String, color: Int, members: List<String> = emptyList()) = launchBusy {
        val n = name.trim()
        if (n.isEmpty()) return@launchBusy fail("Give the group a name.")
        val r = repo.createGroup(n, emoji, color)
        if (!r.ok) {
            return@launchBusy fail(
                when (r.error) {
                    "too_many_groups" -> "You've reached the limit of 20 groups."
                    "rate_limited" -> "Too many groups created. Try again later."
                    "bad_name" -> "Group names are 1–40 characters."
                    else -> "Couldn't create the group (${r.error})."
                }
            )
        }
        refreshChatsQuiet()
        val id = r.roomId ?: return@launchBusy
        var added = 0
        members.forEach { u -> if (runCatching { repo.addMember(id, u) }.getOrNull()?.ok == true) added++ }
        _ui.update {
            it.copy(
                page = Page.ChatInfo, roomId = id, polls = emptyMap(),
                info = if (added > 0) "Group created with $added ${if (added == 1) "person" else "people"}." else "Group created. Add members from your contacts.",
            )
        }
        loadMembers()
        refreshPeople()
    }

    fun loadExtras() {
        val room = _ui.value.roomId ?: return
        viewModelScope.launch {
            val e = runCatching { repo.groupExtras(room) }.getOrNull()
            _ui.update { if (it.roomId == room) it.copy(extras = e) else it }
        }
    }

    fun pinMessage(messageId: String?) = launchBusy {
        val room = _ui.value.roomId ?: return@launchBusy
        val r = repo.pinMessage(room, messageId)
        if (!r.ok) return@launchBusy fail("Only admins can pin messages.")
        loadExtras()
        _ui.update { it.copy(info = if (messageId == null) "Unpinned" else "Pinned") }
    }

    fun updateGroup(name: String, emoji: String, color: Int, description: String? = null) = launchBusy {
        val room = _ui.value.roomId ?: return@launchBusy
        val n = name.trim()
        if (n.isEmpty()) return@launchBusy fail("Give the group a name.")
        val r = repo.updateGroup(room, n, emoji, color)
        if (!r.ok) return@launchBusy fail("Only admins can edit the group.")
        if (description != null) repo.setGroupDescription(room, description.trim())
        loadExtras()
        refreshChatsQuiet()
        _ui.update { it.copy(page = Page.ChatInfo) }
    }

    private suspend fun loadMembers() {
        val room = _ui.value.roomId ?: return
        val m = repo.listMembers(room)
        _ui.update { it.copy(members = m) }
    }

    fun loadContacts() = viewModelScope.launch {
        runCatching { repo.listContacts() }.onSuccess { c -> _ui.update { it.copy(contacts = c) } }
    }

    fun addMember(username: String) = launchBusy {
        val room = _ui.value.roomId ?: return@launchBusy
        val r = repo.addMember(room, username)
        if (!r.ok) {
            return@launchBusy fail(
                when (r.error) {
                    "not_contact" -> "You can only add people you already chat with."
                    "already_member" -> "Already in the group."
                    "group_full" -> "Groups are limited to 30 people."
                    "not_admin" -> "Only admins can add people."
                    else -> "Couldn't add them (${r.error})."
                }
            )
        }
        loadMembers()
        refreshChatsQuiet()
        refreshPeople()
    }

    fun removeMember(username: String) = launchBusy {
        val room = _ui.value.roomId ?: return@launchBusy
        if (!repo.removeMember(room, username).ok) return@launchBusy fail("Couldn't remove them.")
        loadMembers()
        refreshChatsQuiet()
    }

    fun setRole(username: String, role: String) = launchBusy {
        val room = _ui.value.roomId ?: return@launchBusy
        if (!repo.setRole(room, username, role).ok) return@launchBusy fail("Couldn't change the role.")
        loadMembers()
    }

    fun endGroup(roomId: String) = launchBusy {
        repo.endGroup(roomId)
        _ui.update { it.copy(page = Page.None, roomId = null, info = "Group deleted") }
    }

    suspend fun refreshPeople() {
        runCatching { repo.fetchPeople() }.onSuccess { p -> _ui.update { it.copy(people = p) } }
    }

    // ───── polls ─────

    fun createPoll(question: String, options: List<String>, multi: Boolean) = launchBusy {
        val room = _ui.value.roomId ?: return@launchBusy
        val q = question.trim()
        val opts = options.map { it.trim() }.filter { it.isNotEmpty() }
        if (q.isEmpty()) return@launchBusy fail("Write a question.")
        if (opts.size < 2) return@launchBusy fail("Add at least two options.")
        val r = repo.createPoll(room, q, opts, multi)
        if (!r.ok) return@launchBusy fail("Couldn't create the poll (${r.error}).")
        _ui.update { it.copy(page = Page.Chat) }
        syncIfPossible()
        refreshPolls()
    }

    suspend fun refreshPolls() {
        val room = _ui.value.roomId ?: return
        runCatching { repo.getPolls(room) }.onSuccess { list ->
            if (_ui.value.roomId == room) _ui.update { it.copy(polls = list.associateBy { p -> p.messageId }) }
        }
    }

    /** Tap on an option: single-choice replaces/clears my vote, multi-choice toggles that option. */
    fun vote(poll: PollRow, index: Int) {
        val next = if (poll.multi) {
            if (index in poll.mine) poll.mine - index else poll.mine + index
        } else {
            if (poll.mine == listOf(index)) emptyList() else listOf(index)
        }
        viewModelScope.launch {
            val r = runCatching { repo.votePoll(poll.pollId, next) }.getOrNull()
            if (r == null) fail("Couldn't reach the server.") else if (!r.ok && r.error == "closed") fail("This poll is closed.")
            refreshPolls()
        }
    }

    fun closePoll(poll: PollRow) = viewModelScope.launch {
        runCatching { repo.closePoll(poll.pollId) }
        refreshPolls()
    }

    // ───── settings (phone only) ─────

    fun updateSettings(change: (com.finchirp.app.data.AppSettings) -> com.finchirp.app.data.AppSettings) =
        repo.settings.update(change)

    // ───── session lost ─────

    fun deleteMyMessages() = launchBusy {
        runCatching { repo.deleteMyMessages() }
            .onSuccess { n -> _ui.update { it.copy(info = if (n == 0) "You had no messages on the server." else "Deleted $n of your messages from the server.") } }
            .onFailure { fail("Couldn't delete your messages. Check your connection and try again.") }
    }

    fun deleteAccount() = launchBusy {
        runCatching { repo.deleteAccount() }
            .onSuccess { _ui.update { UiState(stage = Stage.NeedProfile) } }
            .onFailure { fail("Couldn't delete your account. Nothing was changed. Try again.") }
    }

    // ───── social ─────

    fun openProfile(username: String) {
        _ui.update { it.copy(prevPage = if (it.page == Page.Profile) it.prevPage else it.page, page = Page.Profile, card = null, cardPosts = emptyList(), cardProjects = emptyList(), cardMutuals = emptyList(), error = null) }
        viewModelScope.launch {
            val c = runCatching { repo.social.card(username) }.getOrNull()
            if (c == null) { _ui.update { it.copy(page = it.prevPage, info = "Profile not available.") }; return@launch }
            _ui.update { it.copy(card = c) }
            launch { runCatching { repo.social.posts(username) }.onSuccess { l -> _ui.update { it.copy(cardPosts = l) } } }
            launch { runCatching { repo.social.projects(author = username) }.onSuccess { l -> _ui.update { it.copy(cardProjects = l) } } }
            if (!c.isMe) launch { runCatching { repo.social.mutuals(username) }.onSuccess { l -> _ui.update { it.copy(cardMutuals = l) } } }
        }
    }

    /** Loads my own card for the Me tab without leaving it. */
    fun loadMyCard() {
        val u = _ui.value.me?.username ?: return
        viewModelScope.launch {
            val c = runCatching { repo.social.card(u) }.getOrNull() ?: return@launch
            _ui.update { it.copy(card = c) }
            launch { runCatching { repo.social.posts(u) }.onSuccess { l -> _ui.update { it.copy(cardPosts = l) } } }
            launch { runCatching { repo.social.projects(author = u) }.onSuccess { l -> _ui.update { it.copy(cardProjects = l) } } }
        }
    }

    fun openMyProfile() = _ui.value.me?.let { openProfile(it.username) }

    fun toggleFollow() = launchBusy {
        val c = _ui.value.card ?: return@launchBusy
        if (c.iFollow) repo.social.unfollow(c.username) else repo.social.follow(c.username)
        val n = repo.social.card(c.username) ?: c
        _ui.update { it.copy(card = n) }
        refreshStories()
    }

    fun openFollowList(kind: String) {
        val c = _ui.value.card ?: return
        _ui.update { it.copy(page = Page.FollowList, followKind = kind, followList = emptyList()) }
        viewModelScope.launch { runCatching { repo.social.follows(c.username, kind) }.onSuccess { l -> _ui.update { it.copy(followList = l) } } }
    }

    fun messageFromProfile(username: String) {
        val existing = chats.value.firstOrNull { !it.chat.isGroup && it.chat.partnerUsername == username }
        if (existing != null) { _ui.update { it.copy(tab = Tab.Chats) }; openChat(existing.chat.roomId) }
        else sendRequest(username)
    }

    fun blockFromProfile(username: String) = launchBusy {
        repo.blockUser(username)
        refreshChatsQuiet()
        _ui.update { it.copy(page = Page.None, card = null, info = "Blocked @$username") }
    }

    fun showBadge(username: String) = viewModelScope.launch {
        runCatching { repo.social.badgeInfo(username) }.getOrNull()?.let { b -> _ui.update { it.copy(badgeSheet = b) } }
    }
    fun hideBadge() = _ui.update { it.copy(badgeSheet = null) }

    fun adminLookup(q: String) = viewModelScope.launch {
        val u = runCatching { repo.social.adminFind(q.trim()) }.getOrNull()
        _ui.update { it.copy(adminUser = u, info = if (u == null) "No such user." else it.info) }
        if (u != null) refreshAudit(u.username)
    }
    fun refreshAudit(target: String) = viewModelScope.launch {
        runCatching { repo.social.adminAudit(target) }.onSuccess { l -> _ui.update { it.copy(audit = l) } }
    }
    private fun adminMsg(e: String?) = when (e) { null -> null; "reason_required" -> "Give a reason."; "not_allowed" -> "You are not an admin."; else -> "Failed ($e)." }
    fun adminVerify(user: String, on: Boolean, category: String, reason: String) = viewModelScope.launch {
        val e = runCatching { repo.social.adminSetVerified(user, on, category, reason) }.getOrElse { "network" }
        if (e != null) fail(adminMsg(e)!!) else { say(if (on) "Verified @$user" else "Verification removed"); adminLookup(user) }
    }
    fun adminBot(user: String, on: Boolean, category: String, description: String, reason: String) = viewModelScope.launch {
        val e = runCatching { repo.social.adminSetBot(user, on, category, description, reason) }.getOrElse { "network" }
        if (e != null) fail(adminMsg(e)!!) else { say(if (on) "@$user is now a BOT account" else "BOT status removed"); adminLookup(user) }
    }

    private val feedModes = listOf("foryou", "following", "popular")

    fun refreshFeed() = viewModelScope.launch {
        if (_ui.value.feedMode == 3) { refreshProjects(); return@launch }
        val m = feedModes[_ui.value.feedMode]
        runCatching { repo.social.posts(null, null, 30, m) }.onSuccess { l -> _ui.update { it.copy(feed = l) } }
    }

    fun refreshProjects() = viewModelScope.launch {
        runCatching { repo.social.projects() }.onSuccess { l -> _ui.update { it.copy(projects = l) } }
    }

    private fun patchProject(p: com.finchirp.app.data.ProjectRow) {
        fun List<com.finchirp.app.data.ProjectRow>.sw() = map { if (it.id == p.id) p else it }
        _ui.update { s -> s.copy(projects = s.projects.sw(), cardProjects = s.cardProjects.sw(), openProject = if (s.openProject?.id == p.id) p else s.openProject) }
    }

    fun openProject(p: com.finchirp.app.data.ProjectRow) {
        _ui.update { it.copy(projectFrom = if (it.page == Page.Project) it.projectFrom else it.page, page = Page.Project, openProject = p, projectComments = emptyList(), error = null) }
        loadProjectComments()
        viewModelScope.launch { runCatching { repo.social.projects(id = p.id) }.getOrNull()?.firstOrNull()?.let { patchProject(it) } }
    }

    fun loadProjectComments() = viewModelScope.launch {
        val p = _ui.value.openProject ?: return@launch
        runCatching { repo.social.projectComments(p.id, "new") }.onSuccess { l -> _ui.update { it.copy(projectComments = l) } }
    }

    fun toggleProjectLike(p: com.finchirp.app.data.ProjectRow) = viewModelScope.launch {
        patchProject(p.copy(likedByMe = !p.likedByMe, likeCount = (p.likeCount + if (p.likedByMe) -1 else 1).coerceAtLeast(0)))
        runCatching { repo.social.toggleProjectLike(p.id) }
            .onSuccess { r -> patchProject(p.copy(likedByMe = r.liked, likeCount = r.likeCount)) }
            .onFailure { patchProject(p); say("Couldn't update the like.") }
    }

    fun toggleProjectSave(p: com.finchirp.app.data.ProjectRow) = viewModelScope.launch {
        patchProject(p.copy(savedByMe = !p.savedByMe, saveCount = (p.saveCount + if (p.savedByMe) -1 else 1).coerceAtLeast(0)))
        runCatching { repo.social.toggleProjectSave(p.id) }
            .onSuccess { r -> patchProject(p.copy(savedByMe = r.saved, saveCount = r.saveCount)) }
            .onFailure { patchProject(p); say("Couldn't save the project.") }
    }

    fun addProjectComment(text: String) = viewModelScope.launch {
        val p = _ui.value.openProject ?: return@launch
        if (text.isBlank()) return@launch
        runCatching { repo.social.addProjectComment(p.id, text.trim()) }
            .onSuccess { loadProjectComments(); patchProject(p.copy(commentCount = p.commentCount + 1)) }
            .onFailure { say("Couldn't post the comment.") }
    }

    fun deleteProjectComment(id: String) = viewModelScope.launch {
        val p = _ui.value.openProject ?: return@launch
        runCatching { repo.social.deleteProjectComment(id) }.onSuccess { loadProjectComments(); patchProject(p.copy(commentCount = (p.commentCount - 1).coerceAtLeast(0))) }
    }

    fun deleteProject(id: String) = viewModelScope.launch {
        runCatching { repo.social.deleteProject(id) }.onSuccess {
            _ui.update { s -> s.copy(projects = s.projects.filter { it.id != id }, cardProjects = s.cardProjects.filter { it.id != id }, info = "Project deleted") }
        }.onFailure { say("Couldn't delete the project.") }
    }

    fun createProject(title: String, summary: String, description: String, stack: List<String>, repo: String, demo: String,
                      status: String, version: String, changelog: String, cover: Int) = launchBusy {
        if (title.isBlank()) return@launchBusy fail("Give the project a title.")
        for (u in listOf(repo, demo)) if (u.isNotBlank() && !u.trim().startsWith("https://")) return@launchBusy fail("Links must start with https://")
        try {
            this.repo.social.createProject(title.trim(), summary, description, stack, repo, demo, status, version, changelog, cover)
        } catch (e: RestException) {
            return@launchBusy fail(if ((e.message ?: "").contains("slow down")) "Too many projects today." else "The server refused that.")
        }
        _ui.update { it.copy(page = Page.None, info = "Project published", feedMode = 3) }
        refreshProjects()
    }

    fun openNewProject() = _ui.update { it.copy(page = Page.NewProject, error = null) }

    fun setFeedMode(i: Int) { _ui.update { it.copy(feedMode = i, feed = emptyList()) }; refreshFeed() }

    fun searchPosts(q: String) = viewModelScope.launch {
        if (q.isBlank()) { _ui.update { it.copy(postHits = null) }; return@launch }
        runCatching { repo.social.posts(null, null, 30, "foryou", q) }.onSuccess { l -> _ui.update { it.copy(postHits = l) } }
    }

    private fun patchPost(p: com.finchirp.app.data.PostRow) {
        fun List<com.finchirp.app.data.PostRow>.sw() = map { if (it.id == p.id) p else it }
        _ui.update { s -> s.copy(feed = s.feed.sw(), cardPosts = s.cardPosts.sw(), postHits = s.postHits?.sw(), openPost = if (s.openPost?.id == p.id) p else s.openPost) }
    }

    fun openPost(p: com.finchirp.app.data.PostRow) {
        _ui.update { it.copy(postFrom = if (it.page == Page.Post) it.postFrom else it.page, page = Page.Post, openPost = p, comments = emptyList(), commentSort = "new", error = null) }
        loadComments()
        viewModelScope.launch { runCatching { repo.social.post(p.id) }.getOrNull()?.let { patchPost(it) } }
    }

    fun loadComments() = viewModelScope.launch {
        val p = _ui.value.openPost ?: return@launch
        runCatching { repo.social.comments(p.id, _ui.value.commentSort) }.onSuccess { l -> _ui.update { it.copy(comments = l) } }
    }

    fun setCommentSort(sort: String) { _ui.update { it.copy(commentSort = sort) }; loadComments() }

    fun toggleLike(p: com.finchirp.app.data.PostRow) = viewModelScope.launch {
        patchPost(p.copy(likedByMe = !p.likedByMe, likeCount = (p.likeCount + if (p.likedByMe) -1 else 1).coerceAtLeast(0)))
        runCatching { repo.social.toggleLike(p.id) }
            .onSuccess { r -> patchPost(p.copy(likedByMe = r.liked, likeCount = r.likeCount)) }
            .onFailure { patchPost(p); say("Couldn't update the like. Check your connection.") }
    }

    fun addComment(text: String) = viewModelScope.launch {
        val p = _ui.value.openPost ?: return@launch
        if (text.isBlank()) return@launch
        runCatching { repo.social.addComment(p.id, text.trim()) }
            .onSuccess { loadComments(); patchPost(p.copy(commentCount = p.commentCount + 1)) }
            .onFailure { say("Couldn't post the comment.") }
    }

    fun deleteComment(id: String) = viewModelScope.launch {
        val p = _ui.value.openPost ?: return@launch
        runCatching { repo.social.deleteComment(id) }.onSuccess { loadComments(); patchPost(p.copy(commentCount = (p.commentCount - 1).coerceAtLeast(0))) }
    }

    fun openCreate(story: Boolean) = _ui.update { it.copy(page = Page.Create, createStory = story, error = null, prevPage = Page.None) }

    fun publish(story: Boolean, text: String, jpeg: ByteArray?, bg: Int, commentsOff: Boolean = false) = launchBusy {
        if (text.isBlank() && jpeg == null) return@launchBusy fail("Write something or add a photo.")
        val path = try { jpeg?.let { repo.social.uploadImage(it) } } catch (e: Exception) {
            return@launchBusy fail("Couldn't upload the photo (${e.javaClass.simpleName}: ${(e.message ?: "").lineSequence().firstOrNull()?.take(100)})")
        }
        try {
            if (story) repo.social.createStory(text.trim(), path, bg) else repo.social.createPost(text.trim(), path, commentsOff)
        } catch (e: RestException) {
            return@launchBusy fail(if ((e.message ?: "").contains("slow down")) "You're posting too fast. Try again in a bit." else "The server refused that.")
        }
        _ui.update { it.copy(page = Page.None, storyDraft = null, info = if (story) "Story added. It disappears in 24 hours." else "Posted") }
        if (story) refreshStories() else refreshFeed()
    }

    fun stageStory(jpeg: ByteArray) = _ui.update { it.copy(page = Page.StoryCompose, storyDraft = jpeg, error = null, prevPage = Page.None) }

    /** Reply or reaction to a story goes into the direct chat with its author. False if there is no such chat yet. */
    fun replyToStory(username: String, text: String): Boolean {
        val room = chats.value.firstOrNull { !it.chat.isGroup && it.chat.partnerUsername == username }?.chat?.roomId ?: return false
        viewModelScope.launch { repo.enqueue(room, text.trim().take(2000), "text"); syncIfPossible() }
        return true
    }

    fun hasChatWith(username: String) = chats.value.any { !it.chat.isGroup && it.chat.partnerUsername == username }

    suspend fun isFriend(username: String): Boolean =
        hasChatWith(username) || runCatching { repo.social.card(username)?.iFollow }.getOrNull() == true

    fun followFromStory(username: String) = viewModelScope.launch {
        runCatching { repo.social.follow(username) }
        refreshStories()
    }

    fun deleteMyStories() = launchBusy {
        val mine = _ui.value.stories.filter { it.mine }
        mine.forEach { runCatching { repo.social.deleteStory(it.id) } }
        refreshStories()
        _ui.update { it.copy(info = if (mine.isEmpty()) "You have no active stories." else "Deleted ${mine.size} ${if (mine.size == 1) "story" else "stories"}.") }
    }

    fun deletePost(id: String) = viewModelScope.launch {
        runCatching { repo.social.deletePost(id) }
        _ui.update { s -> s.copy(feed = s.feed.filter { it.id != id }, cardPosts = s.cardPosts.filter { it.id != id }, info = "Post deleted") }
    }

    fun openStories(username: String) {
        _ui.update { it.copy(prevPage = if (it.page == Page.Stories) it.prevPage else it.page, page = Page.Stories, storyOf = username) }
    }

    fun storySeen(id: String) = viewModelScope.launch {
        runCatching { repo.social.viewStory(id) }
        _ui.update { s -> s.copy(stories = s.stories.map { if (it.id == id) it.copy(seen = true) else it }) }
    }

    fun openViewers(id: String) {
        _ui.update { it.copy(page = Page.Viewers, viewers = emptyList()) }
        viewModelScope.launch { runCatching { repo.social.viewers(id) }.onSuccess { l -> _ui.update { it.copy(viewers = l) } } }
    }

    fun deleteStory(id: String) = viewModelScope.launch {
        runCatching { repo.social.deleteStory(id) }
        _ui.update { s -> s.copy(stories = s.stories.filter { it.id != id }) }
        refreshStories()
    }

    fun setPresenceSettings(online: Boolean? = null, lastSeen: Boolean? = null, storyViews: Boolean? = null) = launchBusy {
        val me = _ui.value.me ?: return@launchBusy
        val next = me.copy(
            showOnline = online ?: me.showOnline, showLastSeen = lastSeen ?: me.showLastSeen, showStoryViews = storyViews ?: me.showStoryViews,
        )
        repo.social.setPresenceSettings(next.showOnline, next.showLastSeen, next.showStoryViews)
        repo.prefs.profile = next
        _ui.update { it.copy(me = next) }
    }

    fun startOver() = launchBusy {
        repo.wipeLocal()
        _ui.update { UiState(stage = Stage.NeedProfile) }
    }

    // ───── sync ─────

    private suspend fun syncIfPossible() {
        try {
            if (!repo.syncNow()) SyncWorker.schedule(getApplication())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SyncWorker.schedule(getApplication())
        }
    }

    private suspend fun refreshChatsQuiet() {
        runCatching { repo.refreshChats() }
    }

    private fun ensureRealtime() {
        if (!foreground || _ui.value.stage != Stage.Main || realtimeJob?.isActive == true) return
        realtimeJob = viewModelScope.launch {
            val channel = repo.supabase.channel("inbox")
            try {
                // No filters: RLS only lets me see my own rows. Payloads are ignored on purpose;
                // any event triggers a cursor sync so a dropped event can never lose a message.
                val msgs = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "messages" }
                val reqs = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "chat_requests" }
                val members = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "room_members" }
                val polls = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "polls" }
                val votes = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "poll_votes" }
                channel.subscribe()
                syncIfPossible() // close the gap between the last pull and the subscription going live
                merge(msgs, reqs, members, polls, votes).collect {
                    syncIfPossible()
                    refreshRequests()
                    refreshPolls()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Realtime is an optimisation. Reconnect on next foreground / network return.
            } finally {
                withContext(NonCancellable) {
                    runCatching { channel.unsubscribe() }
                    runCatching { repo.supabase.realtime.removeChannel(channel) }
                }
            }
        }
    }

    // ───── helpers ─────

    private fun launchBusy(block: suspend () -> Unit) {
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: RestException) {
                fail(
                    when {
                        e.message?.contains("rate_limited") == true -> "Slow down a little and try again soon."
                        e.message?.contains("need_profile") == true -> "Create your profile first."
                        else -> "The server refused that (HTTP ${e.statusCode})."
                    }
                )
            } catch (e: Exception) {
                fail("Couldn't reach the server. Check your connection.")
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    private fun fail(msg: String) = _ui.update { it.copy(error = msg) }
}
