package com.finchirp.app

import android.app.Application
import com.finchirp.app.data.Repo
import com.finchirp.app.push.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class App : Application() {
    val repo: Repo by lazy { Repo(this) }

    /** For fire-and-forget work that must outlive any screen (e.g. token registration). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** True while the activity is started. Used to avoid notifying about messages you're looking at. */
    @Volatile var foreground = false

    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannel(this)
    }
}
