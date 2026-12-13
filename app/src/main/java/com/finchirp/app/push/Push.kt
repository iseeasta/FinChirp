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
    private const val CHANNEL = "messages"
    private const val ID = 1

    fun ensureChannel(ctx: Context) {
        val mgr = ctx.getSystemService(NotificationManager::class.java)
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL, "Messages", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /** Deliberately generic: no sender, no text. Nothing sensitive reaches the lock screen. */
    fun showNewMessage(ctx: Context) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_chirp)
            .setContentTitle("FinChirp")
            .setContentText("You have a new message")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(ID, n) // fixed id: several messages collapse into one notification
    }

    fun clear(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID)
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
        if (app.repo.prefs.roomId == null) return
        SyncWorker.schedule(app) // download it; WorkManager retries if the network is bad
        if (!app.foreground) Notifier.showNewMessage(app)
    }
}
