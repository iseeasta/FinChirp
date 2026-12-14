package com.finchirp.app

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.finchirp.app.data.BlockRow
import com.finchirp.app.data.ChatEntity
import com.finchirp.app.data.MessageEntity
import com.finchirp.app.data.MyProfile
import com.finchirp.app.data.OpResult
import com.finchirp.app.data.RequestRow
import com.finchirp.app.data.SearchHit
import com.finchirp.app.push.Notifier
import com.finchirp.app.push.Push
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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

enum class Stage { Loading, SessionLost, NeedProfile, Main }
enum class Tab { Chats, Search, Requests, Me }
enum class Page { None, Chat, Settings, EditProfile, Blocked, Invite }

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
)

private val USERNAME = Regex("^[a-z0-9_]{3,20}$")

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val theApp = app as App
    private val repo = theApp.repo
    private val prefs = repo.prefs
    val settings = repo.settings.state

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

    init {
        runCatching { connectivity.registerDefaultNetworkCallback(networkCallback) }
        viewModelScope.launch { boot() }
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
            viewModelScope.launch { syncIfPossible(); refreshRequests() }
        }
    }

    fun onStop() {
        foreground = false
        theApp.foreground = false
        realtimeJob?.cancel()
        realtimeJob = null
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
        enterMain()
    }

    private suspend fun enterMain() {
        _ui.update { it.copy(stage = Stage.Main, me = prefs.profile, myId = repo.myId()) }
        if (repo.pendingCount() > 0) SyncWorker.schedule(getApplication())
        Push.registerCurrentToken(theApp)
        ensureRealtime()
        syncIfPossible()
        refreshRequests()
    }

    // ───── profile ─────

    fun createProfile(p: MyProfile) = launchBusy {
        val err = validate(p, checkUsername = true)
        if (err != null) return@launchBusy fail(err)
        repo.ensureSignedIn()
        val res = repo.saveProfile(p)
        if (!res.ok) return@launchBusy fail(profileError(res))
        enterMain()
    }

    /** Username can't change after creation (the server ignores it), so edits only touch the rest. */
    fun updateProfile(p: MyProfile) = launchBusy {
        val old = _ui.value.me ?: return@launchBusy
        val fixed = p.copy(username = old.username)
        val err = validate(fixed, checkUsername = false)
        if (err != null) return@launchBusy fail(err)
        val res = repo.saveProfile(fixed)
        if (!res.ok) return@launchBusy fail(profileError(res))
        _ui.update { it.copy(me = fixed, page = Page.None, info = "Profile saved") }
        refreshChatsQuiet()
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
    }

    fun openChat(roomId: String) {
        _ui.update { it.copy(page = Page.Chat, roomId = roomId, error = null) }
        Notifier.clearRoom(theApp, roomId)
    }

    fun openFromNotification(roomId: String?) {
        if (_ui.value.stage != Stage.Main) return
        if (roomId != null) openChat(roomId) else selectTab(Tab.Requests)
    }

    fun openPage(p: Page) {
        _ui.update { it.copy(page = p, error = null) }
        if (p == Page.Blocked) viewModelScope.launch { runCatching { refreshBlocks() } }
    }

    fun back() {
        _ui.update {
            when (it.page) {
                Page.Chat -> it.copy(page = Page.None, roomId = null)
                Page.Blocked -> it.copy(page = Page.Settings)
                Page.None -> it
                else -> it.copy(page = Page.None, inviteCode = null)
            }.copy(error = null)
        }
    }

    fun clearInfo() = _ui.update { it.copy(info = null) }
    fun clearError() = _ui.update { it.copy(error = null) }

    // ───── search + requests ─────

    fun setQuery(q: String) = _ui.update { it.copy(query = q.lowercase().filter { c -> c != '@' && c != ' ' }.take(20)) }

    fun search() = launchBusy {
        val q = _ui.value.query
        if (q.length < 3) return@launchBusy fail("Type at least 3 characters of a username.")
        val hits = repo.search(q)
        _ui.update { it.copy(results = hits) }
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
        viewModelScope.launch {
            repo.enqueue(room, clean.take(4000))
            syncIfPossible()
        }
    }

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

    fun leaveChat(roomId: String) = launchBusy {
        repo.leaveRoom(roomId)
        _ui.update { it.copy(page = Page.None, roomId = null, info = "Chat ended") }
    }

    // ───── settings (phone only) ─────

    fun updateSettings(change: (com.finchirp.app.data.AppSettings) -> com.finchirp.app.data.AppSettings) =
        repo.settings.update(change)

    // ───── session lost ─────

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
                channel.subscribe()
                syncIfPossible() // close the gap between the last pull and the subscription going live
                merge(msgs, reqs, members).collect {
                    syncIfPossible()
                    refreshRequests()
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
