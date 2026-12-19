package com.finchirp.app.data

import com.finchirp.app.BuildConfig
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID

@Serializable
data class ProfileCard(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int = 0,
    val bio: String = "",
    val banner: String = "p:night",
    @SerialName("avatar_border") val border: String = "glow",
    val location: String = "",
    val age: Int? = null,
    val interests: String = "",
    val joined: String = "",
    val posts: Long = 0,
    val followers: Long = 0,
    val following: Long = 0,
    @SerialName("i_follow") val iFollow: Boolean = false,
    @SerialName("is_me") val isMe: Boolean = false,
    val verified: Boolean = false,
    @SerialName("is_bot") val isBot: Boolean = false,
    @SerialName("bot_category") val botCategory: String? = null,
    val owner: Boolean = false,
)

@Serializable
data class MiniPerson(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int = 0,
    @SerialName("i_follow") val iFollow: Boolean = false,
)

@Serializable
data class PostRow(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int = 0,
    @SerialName("avatar_border") val border: String = "none",
    val body: String = "",
    val image: String? = null,
    @SerialName("created_at") val createdAt: String,
    val mine: Boolean = false,
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("liked_by_me") val likedByMe: Boolean = false,
    val verified: Boolean = false,
    @SerialName("is_bot") val isBot: Boolean = false,
    @SerialName("comments_off") val commentsOff: Boolean = false,
)

@Serializable
data class CommentRow(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int = 0,
    @SerialName("avatar_border") val border: String = "none",
    val body: String,
    @SerialName("created_at") val createdAt: String,
    val mine: Boolean = false,
    val verified: Boolean = false,
    @SerialName("is_bot") val isBot: Boolean = false,
)

@Serializable
data class BadgeInfo(
    @SerialName("is_bot") val isBot: Boolean = false,
    @SerialName("bot_category") val botCategory: String? = null,
    @SerialName("bot_description") val botDescription: String? = null,
    val verified: Boolean = false,
    @SerialName("verified_category") val verifiedCategory: String? = null,
    val owner: Boolean = false,
)

@Serializable
data class AdminUser(
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    val role: String,
    @SerialName("created_at") val createdAt: String = "",
    val verified: Boolean = false,
    @SerialName("verified_category") val verifiedCategory: String? = null,
    @SerialName("verified_until") val verifiedUntil: String? = null,
    @SerialName("is_bot") val isBot: Boolean = false,
    @SerialName("bot_category") val botCategory: String? = null,
    @SerialName("bot_description") val botDescription: String? = null,
)

@Serializable
data class AuditRow(
    val id: Long,
    @SerialName("actor_name") val actor: String? = null,
    @SerialName("target_name") val target: String? = null,
    val action: String,
    val reason: String? = null,
    val result: String = "ok",
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class ProjectRow(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int = 0,
    @SerialName("avatar_border") val border: String = "none",
    val verified: Boolean = false,
    @SerialName("is_bot") val isBot: Boolean = false,
    val title: String,
    val summary: String = "",
    val description: String = "",
    val stack: List<String> = emptyList(),
    @SerialName("repo_url") val repoUrl: String? = null,
    @SerialName("demo_url") val demoUrl: String? = null,
    val status: String = "in_progress",
    val version: String? = null,
    val changelog: String = "",
    val cover: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    val mine: Boolean = false,
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("save_count") val saveCount: Int = 0,
    @SerialName("liked_by_me") val likedByMe: Boolean = false,
    @SerialName("saved_by_me") val savedByMe: Boolean = false,
)

@Serializable
data class SaveResult(val saved: Boolean, @SerialName("save_count") val saveCount: Int)

@Serializable
data class LikeResult(val liked: Boolean, @SerialName("like_count") val likeCount: Int)

@Serializable
data class StoryRow(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int = 0,
    @SerialName("avatar_border") val border: String = "none",
    val body: String = "",
    val image: String? = null,
    val bg: Int = 0,
    @SerialName("created_at") val createdAt: String,
    val seen: Boolean = false,
    val mine: Boolean = false,
)

@Serializable
data class ViewerRow(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_emoji") val emoji: String,
    @SerialName("avatar_color") val color: Int = 0,
    @SerialName("viewed_at") val viewedAt: String = "",
)

@Serializable
data class PresenceRow(
    val username: String,
    val online: Boolean? = null,
    @SerialName("last_seen") val lastSeen: String? = null,
)

fun postImageUrl(path: String): String =
    "${BuildConfig.SUPABASE_URL.trimEnd('/')}/storage/v1/object/public/posts/$path"

fun isoMillis(iso: String): Long = runCatching { Instant.parse(iso).toEpochMilli() }
    .getOrElse { runCatching { java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrDefault(0L) }

/** Server calls for follows, posts, stories and presence. */
class SocialApi(private val repo: Repo) {
    private val pg get() = repo.supabase.postgrest

    suspend fun card(username: String): ProfileCard? =
        pg.rpc("get_profile_card", buildJsonObject { put("p_username", username) }).decodeList<ProfileCard>().firstOrNull()

    suspend fun mutuals(username: String): List<MiniPerson> =
        pg.rpc("get_mutuals", buildJsonObject { put("p_username", username) }).decodeList()

    suspend fun follow(username: String) { pg.rpc("follow_user", buildJsonObject { put("p_username", username) }) }
    suspend fun unfollow(username: String) { pg.rpc("unfollow_user", buildJsonObject { put("p_username", username) }) }

    suspend fun follows(username: String, kind: String): List<MiniPerson> =
        pg.rpc("list_follows", buildJsonObject { put("p_username", username); put("p_kind", kind) }).decodeList()

    suspend fun posts(author: String?, beforeIso: String? = null, limit: Int = 20, mode: String = "foryou", query: String? = null): List<PostRow> =
        pg.rpc("feed_posts", buildJsonObject {
            if (author == null) put("p_author", JsonNull) else put("p_author", author)
            put("p_mode", mode)
            if (query.isNullOrBlank()) put("p_query", JsonNull) else put("p_query", query)
            if (beforeIso == null) put("p_before", JsonNull) else put("p_before", beforeIso)
            put("p_limit", limit)
        }).decodeList()

    suspend fun badgeInfo(username: String): BadgeInfo? =
        pg.rpc("badge_info", buildJsonObject { put("p_username", username) }).decodeList<BadgeInfo>().firstOrNull()

    suspend fun adminFind(q: String): AdminUser? =
        pg.rpc("admin_find_user", buildJsonObject { put("p_query", q) }).decodeList<AdminUser>().firstOrNull()

    suspend fun adminSetVerified(user: String, on: Boolean, category: String, reason: String): String? {
        val r = pg.rpc("admin_set_verified", buildJsonObject {
            put("p_user", user); put("p_verified", on); put("p_category", category); put("p_reason", reason); put("p_until", JsonNull)
        }).decodeAs<OpResult>()
        return if (r.ok) null else (r.error ?: "failed")
    }

    suspend fun adminSetBot(user: String, on: Boolean, category: String, description: String, reason: String): String? {
        val r = pg.rpc("admin_set_bot", buildJsonObject {
            put("p_user", user); put("p_bot", on); put("p_category", category); put("p_description", description); put("p_reason", reason)
        }).decodeAs<OpResult>()
        return if (r.ok) null else (r.error ?: "failed")
    }

    suspend fun adminAudit(target: String): List<AuditRow> =
        pg.rpc("admin_list_audit", buildJsonObject { put("p_target", target); put("p_limit", 60) }).decodeList()

    suspend fun post(id: String): PostRow? =
        pg.rpc("get_post", buildJsonObject { put("p_id", id) }).decodeList<PostRow>().firstOrNull()

    suspend fun toggleLike(id: String): LikeResult =
        pg.rpc("toggle_like", buildJsonObject { put("p_post", id) }).decodeList<LikeResult>().first()

    suspend fun comments(id: String, sort: String): List<CommentRow> =
        pg.rpc("list_comments", buildJsonObject { put("p_post", id); put("p_sort", sort) }).decodeList()

    suspend fun addComment(id: String, body: String) {
        pg.rpc("add_comment", buildJsonObject { put("p_post", id); put("p_body", body) })
    }

    suspend fun deleteComment(id: String) {
        pg.rpc("delete_comment", buildJsonObject { put("p_id", id) })
    }

    /** Uploads a prepared JPEG to my own folder in the posts bucket and returns its path. */
    suspend fun uploadImage(jpeg: ByteArray): String {
        val uid = repo.myId() ?: error("not signed in")
        val path = "$uid/${UUID.randomUUID()}.jpg"
        repo.supabase.storage.from("posts").upload(path, jpeg) { contentType = io.ktor.http.ContentType.Image.JPEG }
        return path
    }

    suspend fun projects(id: String? = null, author: String? = null, mode: String = "recent", query: String? = null): List<ProjectRow> =
        pg.rpc("list_projects", buildJsonObject {
            if (id == null) put("p_id", JsonNull) else put("p_id", id)
            if (author == null) put("p_author", JsonNull) else put("p_author", author)
            put("p_mode", mode)
            if (query.isNullOrBlank()) put("p_query", JsonNull) else put("p_query", query)
            put("p_limit", 30)
        }).decodeList()

    suspend fun createProject(
        title: String, summary: String, description: String, stack: List<String>, repo: String, demo: String,
        status: String, version: String, changelog: String, cover: Int,
    ) {
        pg.rpc("create_project", buildJsonObject {
            put("p_title", title); put("p_summary", summary); put("p_description", description)
            put("p_stack", kotlinx.serialization.json.JsonArray(stack.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("p_repo", repo); put("p_demo", demo); put("p_status", status); put("p_version", version)
            put("p_changelog", changelog); put("p_cover", cover)
        })
    }

    suspend fun deleteProject(id: String) { pg.rpc("delete_project", buildJsonObject { put("p_id", id) }) }

    suspend fun toggleProjectLike(id: String): LikeResult =
        pg.rpc("toggle_project_like", buildJsonObject { put("p_id", id) }).decodeList<LikeResult>().first()

    suspend fun toggleProjectSave(id: String): SaveResult =
        pg.rpc("toggle_project_save", buildJsonObject { put("p_id", id) }).decodeList<SaveResult>().first()

    suspend fun projectComments(id: String, sort: String): List<CommentRow> =
        pg.rpc("list_project_comments", buildJsonObject { put("p_id", id); put("p_sort", sort) }).decodeList()

    suspend fun addProjectComment(id: String, body: String) {
        pg.rpc("add_project_comment", buildJsonObject { put("p_id", id); put("p_body", body) })
    }

    suspend fun deleteProjectComment(id: String) { pg.rpc("delete_project_comment", buildJsonObject { put("p_id", id) }) }

    suspend fun createPost(body: String, image: String?, commentsOff: Boolean = false) {
        pg.rpc("create_post", buildJsonObject {
            put("p_body", body)
            put("p_comments_off", commentsOff)
            if (image == null) put("p_image", JsonNull) else put("p_image", image)
        })
    }

    suspend fun deletePost(id: String) {
        val img = runCatching { pg.rpc("delete_post", buildJsonObject { put("p_id", id) }).decodeAsOrNull<String>() }.getOrNull()
        if (img != null) runCatching { repo.supabase.storage.from("posts").delete(img) }
    }

    suspend fun createStory(body: String, image: String?, bg: Int) {
        pg.rpc("create_story", buildJsonObject {
            put("p_body", body)
            if (image == null) put("p_image", JsonNull) else put("p_image", image)
            put("p_bg", bg)
        })
    }

    suspend fun deleteStory(id: String) {
        val img = runCatching { pg.rpc("delete_story", buildJsonObject { put("p_id", id) }).decodeAsOrNull<String>() }.getOrNull()
        if (img != null) runCatching { repo.supabase.storage.from("posts").delete(img) }
    }

    suspend fun stories(): List<StoryRow> = pg.rpc("list_stories").decodeList()
    suspend fun viewStory(id: String) { pg.rpc("view_story", buildJsonObject { put("p_id", id) }) }
    suspend fun viewers(id: String): List<ViewerRow> = pg.rpc("list_story_viewers", buildJsonObject { put("p_id", id) }).decodeList()

    suspend fun touch() { pg.rpc("touch_presence") }
    suspend fun presence(usernames: List<String>): List<PresenceRow> =
        if (usernames.isEmpty()) emptyList()
        else pg.rpc("get_presence", buildJsonObject {
            put("p_usernames", kotlinx.serialization.json.JsonArray(usernames.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }).decodeList()

    suspend fun setDetails(location: String, birthIso: String?, interests: String) {
        pg.rpc("set_profile_details", buildJsonObject {
            put("p_location", location)
            if (birthIso == null) put("p_birth", JsonNull) else put("p_birth", birthIso)
            put("p_interests", interests)
        })
    }

    suspend fun setPresenceSettings(online: Boolean, lastSeen: Boolean, storyViews: Boolean) {
        pg.rpc("set_presence_settings", buildJsonObject {
            put("p_online", online); put("p_last_seen", lastSeen); put("p_story_views", storyViews)
        })
    }

    /** Removes every file I've put in the posts bucket (called before account deletion). */
    suspend fun deleteAllMyFiles() {
        val uid = repo.myId() ?: return
        runCatching {
            val bucket = repo.supabase.storage.from("posts")
            val files = bucket.list(uid).map { "$uid/${it.name}" }
            if (files.isNotEmpty()) bucket.delete(files)
        }
    }
}
