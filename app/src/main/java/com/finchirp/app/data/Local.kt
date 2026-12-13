package com.finchirp.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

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
)

@Dao
interface MessageDao {
    @Query(
        "SELECT * FROM (SELECT * FROM messages WHERE roomId = :roomId " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit) ORDER BY createdAt ASC, id ASC"
    )
    fun observe(roomId: String, limit: Int): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages WHERE roomId = :roomId AND status != 1")
    fun observeUnsent(roomId: String): Flow<Int>

    @Query("SELECT * FROM messages WHERE roomId = :roomId AND status = 0 ORDER BY createdAt ASC, id ASC")
    suspend fun pending(roomId: String): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages WHERE status = 0")
    suspend fun pendingCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLocal(m: MessageEntity)

    /** Server rows win: they carry the authoritative timestamp and SENT status. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRemote(m: List<MessageEntity>)

    @Query("UPDATE messages SET status = :status WHERE id = :id")
    suspend fun setStatus(id: String, status: Int)

    @Query("UPDATE messages SET status = 0 WHERE id = :id AND status = 2")
    suspend fun requeue(id: String)

    @Query("UPDATE messages SET status = 0 WHERE roomId = :roomId AND status = 2")
    suspend fun requeueAllFailed(roomId: String)
}

@Database(entities = [MessageEntity::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun messages(): MessageDao
}

/** Small key-value state. Not secret: no tokens here (the Supabase session is stored by supabase-kt). */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("finchirp", Context.MODE_PRIVATE)

    private fun str(key: String) = sp.getString(key, null)
    private fun put(key: String, v: String?) = sp.edit().putString(key, v).apply()

    var roomId: String? get() = str("roomId"); set(v) = put("roomId", v)
    var myId: String? get() = str("myId"); set(v) = put("myId", v)
    var myName: String? get() = str("myName"); set(v) = put("myName", v)
    var partnerName: String? get() = str("partnerName"); set(v) = put("partnerName", v)
    var code: String? get() = str("code"); set(v) = put("code", v)
    /** last FCM token successfully registered on the server */
    var pushToken: String? get() = str("pushToken"); set(v) = put("pushToken", v)
    var askedNotifPermission: Boolean
        get() = sp.getBoolean("askedNotif", false)
        set(v) = sp.edit().putBoolean("askedNotif", v).apply()

    /** epoch millis of the newest server message we have stored */
    var cursor: Long
        get() = sp.getLong("cursor", 0L)
        set(v) = sp.edit().putLong("cursor", v).apply()

    fun clear() = sp.edit().clear().apply()
}
