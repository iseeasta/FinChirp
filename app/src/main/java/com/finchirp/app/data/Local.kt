package com.finchirp.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object Status {
    const val PENDING = 0 // saved locally, not yet acknowledged by the server (this IS the outbox)
    const val SENT = 1    // server stored it
    const val FAILED = 2  // server rejected it permanently; user can tap to retry
}

@Entity(tableName = "messages", indices = [Index(value = ["roomId", "createdAt"])])
data class MessageEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val senderId: String,
    val body: String,
    /** epoch millis: local clock while pending, replaced by server time once pulled */
    val createdAt: Long,
    val status: Int,
    /** text | announcement | poll */
    @ColumnInfo(defaultValue = "'text'") val kind: String = "text",
)

/**
 * One row per chat. The partner fields are a cache of their public profile so the UI works offline.
 * lastReadAt and muted exist ONLY on this phone: the server never learns them.
 */
@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val roomId: String,
    val partnerUsername: String?,
    val partnerName: String?,
    val partnerEmoji: String?,
    val partnerColor: Int,
    val partnerBio: String?,
    val code: String?,
    val codeExpiresAt: Long?,
    val joinedAt: Long,
    val lastReadAt: Long,
    val muted: Boolean,
    /** direct | group */
    @ColumnInfo(defaultValue = "'direct'") val kind: String = "direct",
    val groupName: String? = null,
    val groupEmoji: String? = null,
    @ColumnInfo(defaultValue = "0") val groupColor: Int = 0,
    @ColumnInfo(defaultValue = "'member'") val myRole: String = "member",
    @ColumnInfo(defaultValue = "2") val memberCount: Int = 2,
) {
    val isGroup: Boolean get() = kind == "group"
    val waitingForPartner: Boolean get() = !isGroup && partnerUsername == null
    val title: String get() = if (isGroup) (groupName ?: "Group") else if (waitingForPartner) "Waiting for someone" else (partnerName ?: "Chat")
    val emoji: String? get() = if (isGroup) groupEmoji ?: "👥" else if (waitingForPartner) "⏳" else partnerEmoji
    val color: Int get() = if (isGroup) groupColor else partnerColor
    val isAdmin: Boolean get() = myRole == "admin"
}

data class LastMessage(
    val roomId: String,
    val body: String,
    val createdAt: Long,
    val senderId: String,
    val status: Int,
)

data class UnreadCount(val roomId: String, val n: Int)

@Dao
interface MessageDao {
    @Query(
        "SELECT * FROM (SELECT * FROM messages WHERE roomId = :roomId " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit) ORDER BY createdAt ASC, id ASC"
    )
    fun observe(roomId: String, limit: Int): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages WHERE roomId = :roomId AND status != 1")
    fun observeUnsent(roomId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE status != 1")
    fun observeUnsentTotal(): Flow<Int>

    @Query("UPDATE messages SET status = 0 WHERE roomId = :roomId AND status = 2")
    suspend fun requeueAllFailed(roomId: String)

    @Query(
        "SELECT roomId, body, createdAt, senderId, status FROM messages WHERE id IN (" +
            "SELECT m2.id FROM messages m2 WHERE m2.roomId = messages.roomId " +
            "ORDER BY m2.createdAt DESC, m2.id DESC LIMIT 1)"
    )
    fun observeLast(): Flow<List<LastMessage>>

    @Query(
        "SELECT m.roomId AS roomId, COUNT(*) AS n FROM messages m JOIN chats c ON c.roomId = m.roomId " +
            "WHERE m.senderId != :myId AND m.createdAt > c.lastReadAt GROUP BY m.roomId"
    )
    fun observeUnread(myId: String): Flow<List<UnreadCount>>

    @Query("SELECT * FROM messages WHERE status = 0 ORDER BY createdAt ASC, id ASC")
    suspend fun pendingAll(): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages WHERE status = 0")
    suspend fun pendingCount(): Int

    @Query("SELECT MAX(createdAt) FROM messages WHERE roomId = :roomId")
    suspend fun latestAt(roomId: String): Long?

    @Query(
        "SELECT * FROM messages WHERE roomId = :roomId AND senderId != :myId " +
            "ORDER BY createdAt DESC, id DESC LIMIT :n"
    )
    suspend fun latestIncoming(roomId: String, myId: String, n: Int): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLocal(m: MessageEntity)

    /** Server rows win: they carry the authoritative timestamp and SENT status. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRemote(m: List<MessageEntity>)

    @Query("UPDATE messages SET status = :status WHERE id = :id")
    suspend fun setStatus(id: String, status: Int)

    @Query("UPDATE messages SET status = 0 WHERE id = :id AND status = 2")
    suspend fun requeue(id: String)

    @Query("DELETE FROM messages WHERE roomId = :roomId")
    suspend fun deleteRoom(roomId: String)

    @Query("DELETE FROM messages WHERE status = 1")
    suspend fun deleteAllSent()

    @Query("SELECT COUNT(*) FROM messages")
    fun observeCount(): Flow<Int>
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY joinedAt DESC")
    fun observeAll(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats")
    suspend fun all(): List<ChatEntity>

    @Query("SELECT * FROM chats WHERE roomId = :id")
    suspend fun get(id: String): ChatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(c: ChatEntity)

    @Query("DELETE FROM chats WHERE roomId = :id")
    suspend fun delete(id: String)

    @Query("UPDATE chats SET lastReadAt = :ts WHERE roomId = :id AND lastReadAt < :ts")
    suspend fun markRead(id: String, ts: Long)

    @Query("UPDATE chats SET muted = :muted WHERE roomId = :id")
    suspend fun setMuted(id: String, muted: Boolean)
}

@Database(entities = [MessageEntity::class, ChatEntity::class], version = 3, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun messages(): MessageDao
    abstract fun chats(): ChatDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `chats` (`roomId` TEXT NOT NULL, `partnerUsername` TEXT, " +
                "`partnerName` TEXT, `partnerEmoji` TEXT, `partnerColor` INTEGER NOT NULL, `partnerBio` TEXT, " +
                "`code` TEXT, `codeExpiresAt` INTEGER, `joinedAt` INTEGER NOT NULL, `lastReadAt` INTEGER NOT NULL, " +
                "`muted` INTEGER NOT NULL, PRIMARY KEY(`roomId`))"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN kind TEXT NOT NULL DEFAULT 'text'")
        db.execSQL("ALTER TABLE chats ADD COLUMN kind TEXT NOT NULL DEFAULT 'direct'")
        db.execSQL("ALTER TABLE chats ADD COLUMN groupName TEXT")
        db.execSQL("ALTER TABLE chats ADD COLUMN groupEmoji TEXT")
        db.execSQL("ALTER TABLE chats ADD COLUMN groupColor INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE chats ADD COLUMN myRole TEXT NOT NULL DEFAULT 'member'")
        db.execSQL("ALTER TABLE chats ADD COLUMN memberCount INTEGER NOT NULL DEFAULT 2")
    }
}

/** My own profile as stored on the server and cached on this phone. */
@Serializable
data class MyProfile(
    val username: String,
    val displayName: String,
    val emoji: String,
    val color: Int,
    val bio: String,
    val discoverable: Boolean,
    /** user | moderator | admin. Set by the server only; shown here so the app can reveal staff screens. */
    val role: String = "user",
    /** "p:<preset>" or "c:<user id>:<version>" (custom photo in storage). */
    val banner: String = "p:night",
    /** none | glow | spin | pulse | sakura | neon | rainbow */
    val border: String = "glow",
    val location: String = "",
    /** ISO date (yyyy-MM-dd) or null. Only the age is ever shown to others. */
    val birth: String? = null,
    val interests: String = "",
    val showOnline: Boolean = true,
    val showLastSeen: Boolean = true,
    val showStoryViews: Boolean = true,
)

/** Identity-level state. Wiped when you start over. Contains no secrets (the login session is kept by supabase-kt). */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("finchirp", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private fun str(key: String) = sp.getString(key, null)
    private fun put(key: String, v: String?) = sp.edit().putString(key, v).apply()

    var myId: String? get() = str("myId"); set(v) = put("myId", v)

    /** last FCM token successfully registered on the server */
    var pushToken: String? get() = str("pushToken"); set(v) = put("pushToken", v)

    var askedNotifPermission: Boolean
        get() = sp.getBoolean("askedNotif", false)
        set(v) = sp.edit().putBoolean("askedNotif", v).apply()

    var profile: MyProfile?
        get() = str("profile")?.let { runCatching { json.decodeFromString<MyProfile>(it) }.getOrNull() }
        set(v) = put("profile", v?.let { json.encodeToString(it) })

    /** The avatar picked for me at sign-up (phone-only), so "use my assigned avatar" can switch back after a custom photo. */
    var assignedAvatar: String?
        get() = str("assignedAvatar")
        set(v) = put("assignedAvatar", v)

    /** epoch millis of the newest server message stored (one cursor covers every chat) */
    var cursor: Long
        get() = sp.getLong("cursor", 0L)
        set(v) = sp.edit().putLong("cursor", v).apply()

    /** newest first, phone-only */
    var recentSearches: List<String>
        get() = str("recent")?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
        set(v) = put("recent", v.joinToString("\n"))

    fun clear() = sp.edit().clear().apply()
}
