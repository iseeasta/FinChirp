package com.finchirp.app.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.finchirp.app.App
import com.finchirp.app.MainActivity
import com.finchirp.app.R
import com.finchirp.app.SyncWorker
import com.finchirp.app.data.PreviewLevel
import java.util.Calendar
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch

object Push {
    /** False when app/google-services.json was not added: the app then simply runs without push. */
    fun available(ctx: Context): Boolean = FirebaseApp.getApps(ctx).isNotEmpty()

    /** Fetches the current FCM token and registers it server-side (no-op if unchanged or offline). */
    fun registerCurrentToken(app: App) {
        if (!available(app)) return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            app.appScope.launch {
                try {
                    app.repo.awaitAuth()
                    app.repo.registerPushToken(token)
                } catch (e: Exception) {
                    // offline or not signed in yet: retried on next launch / network return
                }
            }
        }
    }

    fun needsPermissionPrompt(ctx: Context): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
}

object Notifier {
    private const val CH_MESSAGES = "messages"
    private const val CH_REQUESTS = "requests"
    private const val REQUEST_ID = 2

    fun ensureChannel(ctx: Context) {
        val mgr = ctx.getSystemService(NotificationManager::class.java)
        mgr.createNotificationChannel(NotificationChannel(CH_MESSAGES, "Messages", NotificationManager.IMPORTANCE_DEFAULT))
        mgr.createNotificationChannel(NotificationChannel(CH_REQUESTS, "Chat requests", NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** Opens the system settings page for one of our channels (sound, vibration, importance live there). */
    fun channelSettingsIntent(ctx: Context, requests: Boolean): Intent =
        Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, if (requests) CH_REQUESTS else CH_MESSAGES)

    private fun open(ctx: Context, code: Int, roomId: String?): PendingIntent =
        PendingIntent.getActivity(
            ctx, code,
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_ROOM, roomId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun quiet(app: App): Boolean =
        app.repo.settings.state.value.isQuietAt(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))

    /** One notification per chat. What it reveals is the user's choice (default: nothing). */
    suspend fun showMessages(app: App) {
        val st = app.repo.settings.state.value
        if (!st.notifyMessages || quiet(app)) return
        val nm = NotificationManagerCompat.from(app)
        if (!nm.areNotificationsEnabled()) return
        for (u in app.repo.unreadForNotification()) {
            if (u.chat.isGroup && !st.notifyGroups) continue
            val (title, text) = when (st.preview) {
                PreviewLevel.Hidden -> "FinChirp" to "You have a new message"
                PreviewLevel.Sender -> (u.chat.partnerName ?: "FinChirp") to "New message"
                PreviewLevel.Full -> (u.chat.partnerName ?: "FinChirp") to (u.lastBody ?: "New message")
            }
            val n = NotificationCompat.Builder(app, CH_MESSAGES)
                .setSmallIcon(R.drawable.ic_stat_chirp)
                .setContentTitle(title)
                .setContentText(text)
                .setNumber(u.count)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setOnlyAlertOnce(true)
                .setContentIntent(open(app, u.chat.roomId.hashCode(), u.chat.roomId))
                .setAutoCancel(true)
                .build()
            nm.notify(u.chat.roomId.hashCode(), n)
        }
    }

    fun showRequest(app: App, who: String?) {
        val st = app.repo.settings.state.value
        if (!st.notifyRequests || quiet(app)) return
        val nm = NotificationManagerCompat.from(app)
        if (!nm.areNotificationsEnabled()) return
        val text = if (st.preview == PreviewLevel.Hidden || who == null) "Someone wants to chat" else "@$who wants to chat"
        val n = NotificationCompat.Builder(app, CH_REQUESTS)
            .setSmallIcon(R.drawable.ic_stat_chirp)
            .setContentTitle("FinChirp")
            .setContentText(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setContentIntent(open(app, REQUEST_ID, null))
            .setAutoCancel(true)
            .build()
        nm.notify(REQUEST_ID, n)
    }

    fun clearRoom(ctx: Context, roomId: String) = NotificationManagerCompat.from(ctx).cancel(roomId.hashCode())
    fun clearRequests(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(REQUEST_ID)

    const val EXTRA_ROOM = "room_id"
}

class FcmService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val app = application as App
        app.appScope.launch {
            try {
                app.repo.awaitAuth()
                app.repo.registerPushToken(token)
            } catch (e: Exception) {
                // registered on next launch instead
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val app = application as App
        // The push carries no content. It only means "something is waiting on the server".
        val type = message.data["type"]
        app.appScope.launch {
            try {
                app.repo.awaitAuth()
                if (!app.repo.hasSession()) return@launch
                if (type == "chat_request") {
                    val who = app.repo.listRequests().firstOrNull { it.direction == "incoming" }?.username
                    if (!app.foreground) Notifier.showRequest(app, who)
                } else {
                    val ok = app.repo.syncNow()
                    if (!ok) SyncWorker.schedule(app)
                    if (!app.foreground) Notifier.showMessages(app)
                }
            } catch (e: Exception) {
                SyncWorker.schedule(app)
            }
        }
    }
}
