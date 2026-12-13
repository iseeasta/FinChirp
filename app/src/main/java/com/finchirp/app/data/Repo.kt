package com.finchirp.app.data

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.finchirp.app.BuildConfig
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.Realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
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

@Serializable
data class JoinResp(
    val ok: Boolean,
    @SerialName("room_id") val roomId: String? = null,
    val error: String? = null,
)

@Serializable
data class RemoteMessage(
    val id: String,
    @SerialName("room_id") val roomId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
)

/** sender_id is omitted on purpose: the database fills it from the JWT, so it can't be spoofed. */
@Serializable
data class InsertMessage(
    val id: String,
    @SerialName("room_id") val roomId: String,
    val body: String,
)

@Serializable
data class MemberRow(
    @SerialName("room_id") val roomId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
)

@Serializable
data class RoomRow(val id: String, val code: String? = null)

data class RoomSnapshot(val roomId: String?, val partnerName: String?, val code: String?)

/** 4xx means the server understood and refused; retrying won't help. 401/408/429 are transient. */
fun isPermanentFailure(status: Int): Boolean = status in 400..499 && status != 401 && status != 408 && status != 429

class Repo(ctx: Context) {
    init {
        require(BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            "Set supabase.url and supabase.anonKey in local.properties, then rebuild."
        }
    }

    val supabase = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
        install(Auth)
        install(Postgrest)
        install(Realtime)
    }
    val prefs = Prefs(ctx)
    private val db = Room.databaseBuilder(ctx, AppDb::class.java, "finchirp.db").build()
    private val dao = db.messages()
    private val syncMutex = Mutex()

    // ───── auth ─────

    suspend fun awaitAuth() = supabase.auth.awaitInitialization()

    fun hasSession(): Boolean = supabase.auth.currentSessionOrNull() != null

    suspend fun ensureSignedIn() {
        if (!hasSession()) supabase.auth.signInAnonymously()
        prefs.myId = supabase.auth.currentUserOrNull()?.id ?: prefs.myId
    }

    private fun myId(): String? = supabase.auth.currentUserOrNull()?.id ?: prefs.myId

    // ───── rooms ─────

    suspend fun createRoom(name: String): CreateRoomResp =
        supabase.postgrest.rpc("create_room", buildJsonObject { put("p_display_name", name) })
            .decodeAs<CreateRoomResp>()

    suspend fun joinRoom(code: String, name: String): JoinResp =
        supabase.postgrest.rpc("join_room", buildJsonObject {
            put("p_code", code)
            put("p_display_name", name)
        }).decodeAs<JoinResp>()

    /** Ends the chat for both people. Local data is only wiped after the server confirms. */
    suspend fun leaveRoom() {
        supabase.postgrest.rpc("leave_room")
        wipeLocal()
    }

    /** RLS only shows me my own room, so every visible member row belongs to it. */
    suspend fun fetchRoom(): RoomSnapshot {
        val members = supabase.postgrest.from("room_members").select(Columns.list("room_id", "user_id", "display_name")).decodeList<MemberRow>()
        val me = myId()
        val mine = members.firstOrNull { it.userId == me }
        if (mine == null) return RoomSnapshot(null, null, null)
        val partner = members.firstOrNull { it.userId != me }
        val code = supabase.postgrest.from("rooms").select(Columns.list("id", "code")).decodeList<RoomRow>()
            .firstOrNull { it.id == mine.roomId }?.code
        return RoomSnapshot(mine.roomId, partner?.displayName, code)
    }

    /** Tells the server which phone to notify. Skips the call when this token is already registered. */
    suspend fun registerPushToken(token: String) {
        if (token == prefs.pushToken || !hasSession()) return
        supabase.postgrest.rpc("register_push_token", buildJsonObject { put("p_token", token) })
        prefs.pushToken = token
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
    suspend fun enqueue(roomId: String, text: String) {
        dao.insertLocal(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                roomId = roomId,
                senderId = myId().orEmpty(),
                body = text,
                createdAt = System.currentTimeMillis(),
                status = Status.PENDING,
            )
        )
    }

    suspend fun retry(id: String) = dao.requeue(id)
    suspend fun retryAllFailed(roomId: String) = dao.requeueAllFailed(roomId)

    /** Uploads pending messages oldest-first. @return true when nothing is left to send. */
    private suspend fun flush(roomId: String): Boolean {
        for (m in dao.pending(roomId)) {
            try {
                // Client-generated id + ignoreDuplicates => retrying is always safe.
                supabase.postgrest.from("messages").upsert(
                    InsertMessage(m.id, m.roomId, m.body),
                    onConflict = "id",
                    ignoreDuplicates = true,
                )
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
        return dao.pending(roomId).isEmpty()
    }

    /**
     * Downloads everything newer than the cursor. Starts OVERLAP_MS before it, because a row's
     * created_at is its transaction start time, so a slow transaction can commit "in the past".
     * Upserts by id make the overlap harmless.
     */
    private suspend fun pull(roomId: String) {
        var from = (prefs.cursor - OVERLAP_MS).coerceAtLeast(0L)
        while (true) {
            val batch = supabase.postgrest.from("messages").select {
                filter {
                    eq("room_id", roomId)
                    gte("created_at", Instant.ofEpochMilli(from).toString())
                }
                order("created_at", Order.ASCENDING)
                limit(PAGE.toLong())
            }.decodeList<RemoteMessage>()
            if (batch.isEmpty()) return

            dao.upsertRemote(batch.map {
                MessageEntity(
                    id = it.id,
                    roomId = it.roomId,
                    senderId = it.senderId,
                    body = it.body,
                    createdAt = millis(it.createdAt),
                    status = Status.SENT,
                )
            })
            val newest = millis(batch.last().createdAt)
            if (newest > prefs.cursor) prefs.cursor = newest
            if (batch.size < PAGE || newest <= from) return
            from = newest
        }
    }

    /** One full cycle: upload outbox, then download. @return true if both fully succeeded. */
    suspend fun syncNow(roomId: String): Boolean = syncMutex.withLock {
        val flushed = flush(roomId)
        val pulled = try {
            pull(roomId)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "pull failed (${e.javaClass.simpleName})")
            false
        }
        flushed && pulled
    }

    private fun millis(iso: String): Long = OffsetDateTime.parse(iso).toInstant().toEpochMilli()

    companion object {
        private const val TAG = "FinChirp"
        private const val PAGE = 500
        private const val OVERLAP_MS = 120_000L
    }
}
