package com.finchirp.app.data

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.finchirp.app.BuildConfig
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID

@Serializable
data class CreateRoomResp(@SerialName("room_id") val roomId: String, val code: String)

/** Shared shape of the jsonb results returned by the request / join / profile RPCs. */
@Serializable
data class OpResult(
    val ok: Boolean = false,
    val error: String? = null,
    val status: String? = null,
    @SerialName("room_id") val roomId: String? = null,
)

@Serializable
data class RemoteMessage(
    val id: String,
    @SerialName("room_id") val roomId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    val kind: String = "text",
)

/** sender_id is omitted on purpose: the database fills it from the JWT, so it can't be spoofed. */
@Serializable
data class InsertMessage(
    val id: String,
    @SerialName("room_id") val roomId: String,
    val body: String,
    val kind: String = "text",
)

@Serializable
data class ProfileRow(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
    val bio: String = "",
    val discoverable: Boolean = true,
    val role: String = "user",
    val banner: String = "p:night",
    @SerialName("avatar_border") val border: String = "glow",
    val location: String = "",
    @SerialName("birth_date") val birth: String? = null,
    val interests: String = "",
    @SerialName("show_online") val showOnline: Boolean = true,
    @SerialName("show_last_seen") val showLastSeen: Boolean = true,
    @SerialName("show_story_views") val showStoryViews: Boolean = true,
)

@Serializable
data class PublicProfile(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
    val bio: String = "",
    val banner: String = "p:night",
    @SerialName("avatar_border") val border: String = "glow",
)

@Serializable
data class StaffRow(val username: String, @SerialName("display_name") val displayName: String, val role: String)

@Serializable
data class SearchHit(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
    val bio: String = "",
    /** none | chatting | requested | incoming */
    val relation: String = "none",
)

@Serializable
data class RequestRow(
    val id: String,
    /** incoming | outgoing */
    val direction: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
    val bio: String = "",
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class GroupExtras(
    val description: String? = null,
    @SerialName("pinned_id") val pinnedId: String? = null,
    @SerialName("pinned_body") val pinnedBody: String? = null,
    @SerialName("pinned_by") val pinnedBy: String? = null,
)

@Serializable
data class BlockRow(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
)

@Serializable
data class ChatRow(
    @SerialName("room_id") val roomId: String,
    val kind: String = "direct",
    val name: String? = null,
    @SerialName("avatar_emoji") val avatarEmoji: String? = null,
    @SerialName("avatar_color") val avatarColor: Int? = null,
    @SerialName("my_role") val myRole: String = "member",
    @SerialName("member_count") val memberCount: Int = 2,
    val code: String? = null,
    @SerialName("code_expires_at") val codeExpiresAt: String? = null,
    @SerialName("partner_username") val partnerUsername: String? = null,
    @SerialName("partner_display_name") val partnerName: String? = null,
    @SerialName("partner_avatar_emoji") val partnerEmoji: String? = null,
    @SerialName("partner_avatar_color") val partnerColor: Int? = null,
    @SerialName("partner_bio") val partnerBio: String? = null,
    @SerialName("joined_at") val joinedAt: String,
)

@Serializable
data class PersonRow(
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
    @SerialName("is_bot") val isBot: Boolean = false,
    val verified: Boolean = false,
)

@Serializable
data class MemberInfo(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
    val role: String,
    @SerialName("is_me") val isMe: Boolean,
)

@Serializable
data class ContactRow(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int,
)

@Serializable
data class PollRow(
    @SerialName("poll_id") val pollId: String,
    @SerialName("message_id") val messageId: String,
    val question: String,
    val options: List<String>,
    val multi: Boolean,
    val closed: Boolean,
    val counts: List<Int>,
    val mine: List<Int>,
)

/** 4xx means the server understood and refused; retrying won't help. 401/408/429 are transient. */
fun isPermanentFailure(status: Int): Boolean = status in 400..499 && status != 401 && status != 408 && status != 429

class Repo(ctx: Context) {
    init {
        require(BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            "Set supabase.url and supabase.anonKey in local.properties, then rebuild."
        }
    }

    val supabase = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
        install(Auth) {
            scheme = "com.finchirp.app"
            host = "login-callback"
        }
        install(Postgrest)
        install(Realtime)
        install(Storage)
    }
    val prefs = Prefs(ctx)
    val social: SocialApi by lazy { SocialApi(this) }
    val settings = SettingsStore(ctx)
    private val db = Room.databaseBuilder(ctx, AppDb::class.java, "finchirp.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .fallbackToDestructiveMigration() // v1 was the single-room prototype; it holds nothing worth keeping
        .build()
    private val dao = db.messages()
    private val chatDao = db.chats()
    private val syncMutex = Mutex()

    // ───── auth ─────

    suspend fun awaitAuth() = supabase.auth.awaitInitialization()

    fun hasSession(): Boolean = supabase.auth.currentSessionOrNull() != null

    suspend fun ensureSignedIn() {
        if (!hasSession()) supabase.auth.signInAnonymously()
        prefs.myId = supabase.auth.currentUserOrNull()?.id ?: prefs.myId
    }

    private val appCtx = ctx.applicationContext

    @android.annotation.SuppressLint("HardwareIds")
    fun deviceId(): String =
        android.provider.Settings.Secure.getString(appCtx.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "unknown-device"

    /** "ok" | "taken" | "other_device" | "error" */
    suspend fun bindDevice(move: Boolean): String = try {
        supabase.postgrest.rpc("bind_device", buildJsonObject { put("p_device", deviceId()); put("p_move", move) }).decodeAsOrNull<String>() ?: "error"
    } catch (e: Exception) { "error" }

    fun googleLinked(): Boolean = supabase.auth.currentUserOrNull()?.identities?.any { it.provider == "google" } == true
    fun googleEmail(): String? = supabase.auth.currentUserOrNull()?.email

    suspend fun linkGoogle() { supabase.auth.linkIdentity(Google) }
    suspend fun signInGoogle() { supabase.auth.signInWith(Google) }

    fun myId(): String? = supabase.auth.currentUserOrNull()?.id ?: prefs.myId

    // ───── my profile ─────

    /** Reads my own row from the server (RLS lets me see it). Null = no profile yet. */
    suspend fun fetchMyProfile(): MyProfile? {
        val me = myId() ?: return null
        val row = supabase.postgrest.from("profiles")
            .select(Columns.list("username", "display_name", "avatar_emoji", "avatar_color", "bio", "discoverable", "role", "banner", "avatar_border", "location", "birth_date", "interests", "show_online", "show_last_seen", "show_story_views")) {
                filter { eq("user_id", me) }
            }.decodeList<ProfileRow>().firstOrNull() ?: return null
        return MyProfile(row.username, row.displayName, row.emoji, row.color, row.bio, row.discoverable, row.role, row.banner, row.border,
            row.location, row.birth, row.interests, row.showOnline, row.showLastSeen, row.showStoryViews)
    }

    suspend fun saveProfile(p: MyProfile): OpResult {
        val res = supabase.postgrest.rpc("upsert_profile", buildJsonObject {
            put("p_username", p.username)
            put("p_display_name", p.displayName)
            put("p_emoji", p.emoji)
            put("p_color", p.color)
            put("p_bio", p.bio)
            put("p_discoverable", p.discoverable)
        }).decodeAs<OpResult>()
        if (!res.ok) return res
        // Banner and border go through their own function so the server can check them (presets, or my own photo only).
        val style = supabase.postgrest.rpc("set_profile_style", buildJsonObject {
            put("p_banner", p.banner)
            put("p_border", p.border)
        }).decodeAs<OpResult>()
        if (style.ok) runCatching { social.setDetails(p.location, p.birth, p.interests) }
        if (style.ok) prefs.profile = p.copy(role = prefs.profile?.role ?: p.role)
        return style
    }

    /** Uploads a prepared JPEG (avatar.jpg or banner.jpg) into my own folder. Returns the version used to bust caches. */
    suspend fun uploadProfilePhoto(kind: String, jpeg: ByteArray): Long {
        val uid = myId() ?: error("not signed in")
        supabase.storage.from("profile").upload("$uid/$kind.jpg", jpeg) {
            upsert = true
            contentType = io.ktor.http.ContentType.Image.JPEG
        }
        return System.currentTimeMillis()
    }

    /** Another person's look (banner, border), as the server allows me to see it. */
    suspend fun fetchPublicProfile(username: String): PublicProfile? =
        supabase.postgrest.rpc("get_public_profile", buildJsonObject { put("p_username", username) })
            .decodeList<PublicProfile>().firstOrNull()

    // ───── staff (server checks the caller's role on every call) ─────

    suspend fun listStaff(): List<StaffRow> = supabase.postgrest.rpc("list_staff").decodeList<StaffRow>()

    suspend fun setUserRole(username: String, role: String): OpResult =
        supabase.postgrest.rpc("admin_set_role", buildJsonObject { put("p_username", username); put("p_role", role) })
            .decodeAs<OpResult>()

    // ───── people ─────

    suspend fun search(q: String): List<SearchHit> =
        supabase.postgrest.rpc("search_profiles", buildJsonObject { put("p_query", q) }).decodeList<SearchHit>()

    suspend fun sendRequest(username: String): OpResult =
        supabase.postgrest.rpc("send_chat_request", buildJsonObject { put("p_username", username) }).decodeAs<OpResult>()

    /** action: accept | decline | block */
    suspend fun respondRequest(id: String, action: String): OpResult =
        supabase.postgrest.rpc("respond_chat_request", buildJsonObject {
            put("p_id", id)
            put("p_action", action)
        }).decodeAs<OpResult>()

    suspend fun cancelRequest(id: String) {
        supabase.postgrest.rpc("cancel_chat_request", buildJsonObject { put("p_id", id) })
    }

    suspend fun listRequests(): List<RequestRow> = supabase.postgrest.rpc("list_chat_requests").decodeList<RequestRow>()
    suspend fun listBlocks(): List<BlockRow> = supabase.postgrest.rpc("list_blocks").decodeList<BlockRow>()

    /** Blocks, declines any pending request and ends direct chats with that person (all server-side). */
    suspend fun blockUser(username: String) {
        supabase.postgrest.rpc("block_user", buildJsonObject { put("p_username", username) })
    }

    /** Local only: removes this chat's messages from this phone. The server copy is untouched. */
    suspend fun clearLocalChat(roomId: String) {
        dao.deleteRoom(roomId)
    }

    /** Local only: drops the message cache and downloads it again. Unsent messages are kept. */
    suspend fun rebuildCache() {
        dao.deleteAllSent()
        prefs.cursor = 0L
        syncNow()
    }

    fun observeMessageCount(): Flow<Int> = dao.observeCount()

    suspend fun unblock(username: String) {
        supabase.postgrest.rpc("unblock_user", buildJsonObject { put("p_username", username) })
    }

    // ───── chats ─────

    fun observeChats(): Flow<List<ChatEntity>> = chatDao.observeAll()
    fun observeLast(): Flow<List<LastMessage>> = dao.observeLast()
    fun observeUnread(): Flow<List<UnreadCount>> = dao.observeUnread(myId().orEmpty())
    suspend fun chat(id: String): ChatEntity? = chatDao.get(id)

    suspend fun createRoom(): CreateRoomResp =
        supabase.postgrest.rpc("create_room").decodeAs<CreateRoomResp>()

    suspend fun joinRoom(code: String): OpResult =
        supabase.postgrest.rpc("join_room", buildJsonObject { put("p_code", code.trim().uppercase()) }).decodeAs<OpResult>()

    /** Ends the chat for both people. Local copy is only dropped after the server confirms. */
    suspend fun leaveRoom(roomId: String) {
        supabase.postgrest.rpc("leave_room", buildJsonObject { put("p_room", roomId) })
        dao.deleteRoom(roomId)
        chatDao.delete(roomId)
    }

    // ───── groups ─────

    suspend fun createGroup(name: String, emoji: String, color: Int): OpResult =
        supabase.postgrest.rpc("create_group", buildJsonObject {
            put("p_name", name); put("p_emoji", emoji); put("p_color", color)
        }).decodeAs<OpResult>()

    suspend fun updateGroup(room: String, name: String, emoji: String, color: Int): OpResult =
        supabase.postgrest.rpc("update_group", buildJsonObject {
            put("p_room", room); put("p_name", name); put("p_emoji", emoji); put("p_color", color)
        }).decodeAs<OpResult>()

    suspend fun groupExtras(room: String): GroupExtras? =
        supabase.postgrest.rpc("group_extras", buildJsonObject { put("p_room", room) }).decodeList<GroupExtras>().firstOrNull()

    suspend fun setGroupDescription(room: String, text: String): OpResult =
        supabase.postgrest.rpc("set_group_description", buildJsonObject { put("p_room", room); put("p_description", text) }).decodeAs<OpResult>()

    /** messageId null = unpin */
    suspend fun pinMessage(room: String, messageId: String?): OpResult =
        supabase.postgrest.rpc("pin_message", buildJsonObject {
            put("p_room", room); put("p_message", messageId?.let { kotlinx.serialization.json.JsonPrimitive(it) } ?: kotlinx.serialization.json.JsonNull)
        }).decodeAs<OpResult>()

    suspend fun listContacts(): List<ContactRow> = supabase.postgrest.rpc("list_contacts").decodeList<ContactRow>()

    suspend fun listMembers(room: String): List<MemberInfo> =
        supabase.postgrest.rpc("list_group_members", buildJsonObject { put("p_room", room) }).decodeList<MemberInfo>()

    suspend fun addMember(room: String, username: String): OpResult =
        supabase.postgrest.rpc("add_group_member", buildJsonObject { put("p_room", room); put("p_username", username) }).decodeAs<OpResult>()

    suspend fun removeMember(room: String, username: String): OpResult =
        supabase.postgrest.rpc("remove_group_member", buildJsonObject { put("p_room", room); put("p_username", username) }).decodeAs<OpResult>()

    suspend fun setRole(room: String, username: String, role: String): OpResult =
        supabase.postgrest.rpc("set_member_role", buildJsonObject {
            put("p_room", room); put("p_username", username); put("p_role", role)
        }).decodeAs<OpResult>()

    /** Admin only: deletes the group for everyone. */
    suspend fun endGroup(room: String) {
        supabase.postgrest.rpc("end_group", buildJsonObject { put("p_room", room) })
        dao.deleteRoom(room)
        chatDao.delete(room)
    }

    /** Profiles of everyone I share a chat with (RLS), keyed by user id, so group bubbles can show names. */
    suspend fun fetchPeople(): Map<String, PersonRow> =
        supabase.postgrest.from("profiles")
            .select(Columns.list("user_id", "username", "display_name", "avatar_emoji", "avatar_color", "is_bot", "verified"))
            .decodeList<PersonRow>().associateBy { it.userId }

    // ───── polls ─────

    suspend fun createPoll(room: String, question: String, options: List<String>, multi: Boolean): OpResult =
        supabase.postgrest.rpc("create_poll", buildJsonObject {
            put("p_id", UUID.randomUUID().toString())
            put("p_room", room)
            put("p_question", question)
            put("p_options", kotlinx.serialization.json.JsonArray(options.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("p_multi", multi)
        }).decodeAs<OpResult>()

    suspend fun votePoll(poll: String, choices: List<Int>): OpResult =
        supabase.postgrest.rpc("vote_poll", buildJsonObject {
            put("p_poll", poll)
            put("p_options", kotlinx.serialization.json.JsonArray(choices.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }).decodeAs<OpResult>()

    suspend fun closePoll(poll: String): OpResult =
        supabase.postgrest.rpc("close_poll", buildJsonObject { put("p_poll", poll) }).decodeAs<OpResult>()

    suspend fun getPolls(room: String): List<PollRow> =
        supabase.postgrest.rpc("get_polls", buildJsonObject { put("p_room", room) }).decodeList<PollRow>()

    // ───── recent searches (phone only) ─────

    fun rememberSearch(q: String) {
        prefs.recentSearches = (listOf(q) + prefs.recentSearches.filter { it != q }).take(8)
    }

    fun clearSearches() { prefs.recentSearches = emptyList() }

    /** Merges the server's chat list into the local table, keeping the phone-only fields (lastReadAt, muted). */
    suspend fun refreshChats() {
        val remote = supabase.postgrest.rpc("list_chats").decodeList<ChatRow>()
        val local = chatDao.all().associateBy { it.roomId }
        val now = System.currentTimeMillis()
        for (r in remote) {
            val old = local[r.roomId]
            chatDao.put(
                ChatEntity(
                    roomId = r.roomId,
                    partnerUsername = r.partnerUsername,
                    partnerName = r.partnerName,
                    partnerEmoji = r.partnerEmoji,
                    partnerColor = r.partnerColor ?: 0,
                    partnerBio = r.partnerBio,
                    code = r.code,
                    codeExpiresAt = r.codeExpiresAt?.let { millis(it) },
                    joinedAt = millis(r.joinedAt),
                    // a chat we have never seen starts "read up to now" so history from before doesn't spam badges
                    lastReadAt = old?.lastReadAt ?: if (prefs.cursor == 0L) now else 0L,
                    muted = old?.muted ?: false,
                    kind = r.kind,
                    groupName = r.name,
                    groupEmoji = r.avatarEmoji,
                    groupColor = r.avatarColor ?: 0,
                    myRole = r.myRole,
                    memberCount = r.memberCount,
                )
            )
        }
        val keep = remote.map { it.roomId }.toSet()
        for (gone in local.keys - keep) { // the other person ended the chat
            dao.deleteRoom(gone)
            chatDao.delete(gone)
        }
    }

    suspend fun markRead(roomId: String) {
        val newest = dao.latestAt(roomId) ?: return
        chatDao.markRead(roomId, newest)
    }

    suspend fun setMuted(roomId: String, muted: Boolean) = chatDao.setMuted(roomId, muted)

    /** Tells the server which phone to notify. Skips the call when this token is already registered. */
    suspend fun registerPushToken(token: String) {
        if (token == prefs.pushToken || !hasSession()) return
        supabase.postgrest.rpc("register_push_token", buildJsonObject { put("p_token", token) })
        prefs.pushToken = token
    }

    /** Deletes only my own messages on the server, then re-syncs the local cache. Returns how many were removed. */
    suspend fun deleteMyMessages(): Int {
        val n = supabase.postgrest.rpc("delete_my_messages").decodeAs<Int>()
        rebuildCache()
        return n
    }

    /** Erases my account on the server (profile, chats I'm in, messages, photos), then signs out and wipes this phone. */
    suspend fun deleteAccount() {
        val uid = myId() ?: error("not signed in")
        // Photos live in Storage; SQL deletes don't remove backend files, so remove them first.
        runCatching { supabase.storage.from("profile").delete("$uid/avatar.jpg", "$uid/banner.jpg") }
        social.deleteAllMyFiles()
        supabase.postgrest.rpc("delete_my_account")
        runCatching { supabase.auth.signOut() }
        wipeLocal()
    }

    suspend fun wipeLocal() {
        db.clearAllTables()
        prefs.clear()
    }

    // ───── messages ─────

    fun observe(roomId: String, limit: Int = 500): Flow<List<MessageEntity>> = dao.observe(roomId, limit)
    fun observeUnsent(roomId: String): Flow<Int> = dao.observeUnsent(roomId)
    suspend fun pendingCount(): Int = dao.pendingCount()

    /** Step 1 of sending: durable local write. After this returns the message cannot be lost. */
    suspend fun enqueue(roomId: String, text: String, kind: String = "text") {
        dao.insertLocal(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                roomId = roomId,
                senderId = myId().orEmpty(),
                body = text,
                createdAt = System.currentTimeMillis(),
                status = Status.PENDING,
                kind = kind,
            )
        )
    }

    suspend fun retry(id: String) = dao.requeue(id)
    suspend fun retryAllFailed(roomId: String) = dao.requeueAllFailed(roomId)

    /** Unread incoming messages per un-muted chat, for building notifications after a push-triggered sync. */
    data class Unread(val chat: ChatEntity, val count: Int, val lastBody: String?)

    suspend fun unreadForNotification(): List<Unread> {
        val me = myId() ?: return emptyList()
        val counts = dao.observeUnread(me).first().associate { it.roomId to it.n }
        return chatDao.all().filter { !it.muted && (counts[it.roomId] ?: 0) > 0 }.map {
            Unread(it, counts.getValue(it.roomId), dao.latestIncoming(it.roomId, me, 1).firstOrNull()?.body)
        }
    }

    /** Uploads pending messages oldest-first. @return true when nothing is left to send. */
    private suspend fun flush(): Boolean {
        for (m in dao.pendingAll()) {
            try {
                // Client-generated id + ignoreDuplicates => retrying is always safe.
                supabase.postgrest.from("messages").upsert(InsertMessage(m.id, m.roomId, m.body, m.kind)) {
                    onConflict = "id"
                    ignoreDuplicates = true
                }
                dao.setStatus(m.id, Status.SENT)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RestException) {
                if (isPermanentFailure(e.statusCode)) {
                    Log.w(TAG, "message rejected: HTTP ${e.statusCode}")
                    dao.setStatus(m.id, Status.FAILED)
                } else {
                    return false
                }
            } catch (e: Exception) {
                Log.w(TAG, "upload failed (${e.javaClass.simpleName}), will retry")
                return false // keep order: don't skip ahead of a message that failed transiently
            }
        }
        return dao.pendingCount() == 0
    }

    /**
     * Downloads everything newer than the cursor, across all my chats (RLS scopes the rows).
     * Starts OVERLAP_MS before the cursor, because created_at is a transaction start time and a
     * slow transaction can commit "in the past". Upserts by id make the overlap harmless.
     */
    private suspend fun pull() {
        var from = (prefs.cursor - OVERLAP_MS).coerceAtLeast(0L)
        while (true) {
            val batch = supabase.postgrest.from("messages").select {
                filter { gte("created_at", Instant.ofEpochMilli(from).toString()) }
                order("created_at", Order.ASCENDING)
                limit(PAGE.toLong())
            }.decodeList<RemoteMessage>()
            if (batch.isEmpty()) return

            dao.upsertRemote(batch.map {
                MessageEntity(it.id, it.roomId, it.senderId, it.body, millis(it.createdAt), Status.SENT, it.kind)
            })
            val newest = millis(batch.last().createdAt)
            if (newest > prefs.cursor) prefs.cursor = newest
            if (batch.size < PAGE || newest <= from) return
            from = newest
        }
    }

    /** One full cycle: chat list, upload outbox, download. @return true if everything succeeded. */
    suspend fun syncNow(): Boolean = syncMutex.withLock {
        if (!hasSession()) return@withLock true
        val chatsOk = attempt { refreshChats() }
        val flushed = flush()
        val pulled = attempt { pull() }
        chatsOk && flushed && pulled
    }

    private suspend fun attempt(block: suspend () -> Unit): Boolean = try {
        block(); true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "sync step failed (${e.javaClass.simpleName})")
        false
    }

    private fun millis(iso: String): Long = OffsetDateTime.parse(iso).toInstant().toEpochMilli()

    companion object {
        private const val TAG = "FinChirp"
        private const val PAGE = 500
        private const val OVERLAP_MS = 120_000L
    }
}
