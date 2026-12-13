package com.finchirp.app

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.finchirp.app.data.MessageEntity
import com.finchirp.app.push.Notifier
import com.finchirp.app.push.Push
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { Loading, Onboarding, Waiting, Chat, Settings, SessionLost }

data class UiState(
    val screen: Screen = Screen.Loading,
    val roomId: String? = null,
    val myId: String? = null,
    val myName: String = "",
    val partnerName: String? = null,
    val code: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val theApp = app as App
    private val repo = theApp.repo
    private val prefs = repo.prefs

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<MessageEntity>> = _ui.map { it.roomId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.observe(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val unsent: StateFlow<Int> = _ui.map { it.roomId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(0) else repo.observeUnsent(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private var foreground = false
    private var realtimeJob: Job? = null
    private var waitingJob: Job? = null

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
        Notifier.clear(theApp)
        if (_ui.value.roomId != null) Push.registerCurrentToken(theApp)
        ensureRealtime()
        viewModelScope.launch {
            if (_ui.value.roomId != null) {
                refreshRoom()
                syncIfPossible()
            }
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
        val savedRoom = prefs.roomId
        val authChecked = try { repo.awaitAuth(); true } catch (e: Exception) { false }

        // Never silently mint a new identity when we have a chat tied to the old one.
        if (authChecked && !repo.hasSession() && savedRoom != null) {
            _ui.update { it.copy(screen = Screen.SessionLost) }
            return
        }
        if (savedRoom == null) {
            _ui.update { it.copy(screen = Screen.Onboarding) }
            return
        }
        _ui.update {
            it.copy(
                roomId = savedRoom,
                myId = prefs.myId,
                myName = prefs.myName.orEmpty(),
                partnerName = prefs.partnerName,
                code = prefs.code,
            )
        }
        enterRoomScreen()
        if (repo.pendingCount() > 0) SyncWorker.schedule(getApplication())
        Push.registerCurrentToken(theApp)
        refreshRoom()
        syncIfPossible()
    }

    private fun enterRoomScreen() {
        val partner = _ui.value.partnerName
        if (partner != null) {
            waitingJob?.cancel()
            _ui.update { it.copy(screen = Screen.Chat) }
            ensureRealtime()
        } else {
            _ui.update { it.copy(screen = Screen.Waiting) }
            startWaitingPoll()
        }
    }

    // ───── onboarding actions ─────

    fun createRoom(name: String) = launchBusy {
        val clean = name.trim()
        if (clean.isEmpty()) return@launchBusy fail("Enter a name first.")
        repo.ensureSignedIn()
        val res = repo.createRoom(clean)
        prefs.roomId = res.roomId
        prefs.code = res.code
        prefs.myName = clean
        prefs.partnerName = null
        _ui.update {
            it.copy(roomId = res.roomId, code = res.code, myName = clean, myId = prefs.myId, partnerName = null, error = null)
        }
        enterRoomScreen()
        Push.registerCurrentToken(theApp)
    }

    fun joinRoom(code: String, name: String) = launchBusy {
        val clean = name.trim()
        if (clean.isEmpty()) return@launchBusy fail("Enter a name first.")
        if (code.trim().length < 8) return@launchBusy fail("The code is 8 characters.")
        repo.ensureSignedIn()
        val res = repo.joinRoom(code, clean)
        if (!res.ok) {
            return@launchBusy when (res.error) {
                "invalid_code" -> fail("That code is invalid, expired or already used.")
                "rate_limited" -> fail("Too many wrong attempts. Try again in 10 minutes.")
                "room_full" -> fail("That room already has two people.")
                "already_in_room" -> recoverExisting()
                else -> fail("Couldn't join (${res.error}).")
            }
        }
        prefs.roomId = res.roomId
        prefs.myName = clean
        _ui.update { it.copy(roomId = res.roomId, myName = clean, myId = prefs.myId, error = null) }
        refreshRoom()
        enterRoomScreen()
        Push.registerCurrentToken(theApp)
    }

    /** Account is already in a room on the server but this install doesn't know it. */
    private suspend fun recoverExisting() {
        val snap = repo.fetchRoom()
        if (snap.roomId == null) return fail("Couldn't restore your chat.")
        prefs.roomId = snap.roomId
        prefs.partnerName = snap.partnerName
        prefs.code = snap.code
        _ui.update { it.copy(roomId = snap.roomId, partnerName = snap.partnerName, code = snap.code, myId = prefs.myId, error = null) }
        enterRoomScreen()
    }

    fun cancelWaiting() = endChat()

    fun endChat() = launchBusy {
        repo.leaveRoom()
        waitingJob?.cancel()
        realtimeJob?.cancel(); realtimeJob = null
        _ui.value = UiState(screen = Screen.Onboarding)
    }

    fun startOver() {
        viewModelScope.launch {
            repo.wipeLocal()
            _ui.value = UiState(screen = Screen.Onboarding)
        }
    }

    // ───── chat actions ─────

    fun send(text: String) {
        val clean = text.trim()
        val roomId = _ui.value.roomId ?: return
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repo.enqueue(roomId, clean)                  // durable first
            SyncWorker.schedule(getApplication())        // survives process death
            syncIfPossible()                             // fast path while the app is open
        }
    }

    fun retry(id: String) {
        viewModelScope.launch {
            repo.retry(id)
            SyncWorker.schedule(getApplication())
            syncIfPossible()
        }
    }

    fun openSettings() = _ui.update { it.copy(screen = Screen.Settings, error = null) }
    fun closeSettings() = _ui.update { it.copy(screen = Screen.Chat, error = null) }
    fun dismissError() = _ui.update { it.copy(error = null) }

    // ───── sync ─────

    private suspend fun syncIfPossible() {
        val roomId = _ui.value.roomId ?: return
        if (_ui.value.screen != Screen.Chat && _ui.value.screen != Screen.Settings) return
        val ok = try {
            repo.syncNow(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        if (!ok) SyncWorker.schedule(getApplication())
    }

    /** Detects the partner joining, or the room having been ended by the other side. */
    private suspend fun refreshRoom() {
        val snap = try { repo.fetchRoom() } catch (e: CancellationException) { throw e } catch (e: Exception) { return }

        if (snap.roomId == null) {
            if (prefs.roomId != null) {
                repo.wipeLocal()
                _ui.value = UiState(screen = Screen.Onboarding, error = "This chat was ended.")
            }
            return
        }
        prefs.partnerName = snap.partnerName
        prefs.code = snap.code
        _ui.update { it.copy(partnerName = snap.partnerName, code = snap.code) }
        if (snap.partnerName != null && _ui.value.screen == Screen.Waiting) {
            enterRoomScreen()
            syncIfPossible()
        }
    }

    private fun startWaitingPoll() {
        waitingJob?.cancel()
        waitingJob = viewModelScope.launch {
            while (_ui.value.screen == Screen.Waiting) {
                delay(4_000)
                if (foreground) refreshRoom()
            }
        }
    }

    private fun ensureRealtime() {
        val roomId = _ui.value.roomId ?: return
        val inChat = _ui.value.screen == Screen.Chat || _ui.value.screen == Screen.Settings
        if (!foreground || !inChat || realtimeJob?.isActive == true) return
        realtimeJob = viewModelScope.launch {
            val channel = repo.supabase.channel("room-$roomId")
            try {
                val changes = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
                    table = "messages"
                    filter("room_id", FilterOperator.EQ, roomId)
                }
                channel.subscribe()
                syncIfPossible() // close the gap between the last pull and the subscription going live
                // The payload is ignored on purpose: any event just triggers a cursor sync,
                // so a dropped event can never cause a missed message.
                changes.collect { syncIfPossible() }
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
                    if (e.statusCode == 401 || e.statusCode == 403) "Not authorised. Your session may have expired."
                    else "The server refused that (HTTP ${e.statusCode})."
                )
            } catch (e: Exception) {
                fail("Couldn't reach the server (${e.javaClass.simpleName}). Check your connection.")
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    private fun fail(msg: String) = _ui.update { it.copy(error = msg) }
}
