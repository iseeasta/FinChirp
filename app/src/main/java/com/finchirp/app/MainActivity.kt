package com.finchirp.app

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import io.github.jan.supabase.auth.handleDeeplinks
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.finchirp.app.data.ThemeMode
import com.finchirp.app.push.Notifier
import com.finchirp.app.push.Push
import com.finchirp.app.ui.FinChirpApp
import com.finchirp.app.ui.FinChirpTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    /** True while the app lock is covering the UI. Starts locked; re-locks whenever the app leaves the screen. */
    private val locked = mutableStateOf(true)
    private var prompting = false
    private val lockMessage = mutableStateOf<String?>(null)

    private val vm: MainViewModel by viewModels()

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* granted or not, the app works either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { (application as App).repo.supabase.handleDeeplinks(intent) }
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = vm.onStart()
            override fun onResume(owner: LifecycleOwner) {
                // The prompt can only be shown while the app is in front, so ask every time we come back.
                if ((application as App).repo.settings.state.value.appLock && locked.value) authenticate()
            }
            override fun onStop(owner: LifecycleOwner) { vm.onStop(); locked.value = true; prompting = false }
        })

        // Ask for notification permission once, when the user first reaches the main screen.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.ui.map { it.stage }.distinctUntilChanged().collect { stage ->
                    val prefs = (application as App).repo.prefs
                    if (stage == Stage.Main &&
                        Push.available(this@MainActivity) &&
                        Push.needsPermissionPrompt(this@MainActivity) &&
                        !prefs.askedNotifPermission
                    ) {
                        prefs.askedNotifPermission = true
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }

        handleIntent(intent)

        val settings = (application as App).repo.settings
        setContent {
            val s by settings.state.collectAsStateWithLifecycle()
            val dark = when (s.theme) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                else -> true
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
                onDispose { }
            }
            // Screenshot / recents protection follows the setting live.
            LaunchedEffect(s.secureScreen) {
                if (s.secureScreen) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            val isLocked = s.appLock && locked.value
            LaunchedEffect(isLocked) {
                if (!s.appLock) locked.value = false
                else if (isLocked && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) authenticate()
            }
            FinChirpTheme(s) {
                if (isLocked) com.finchirp.app.ui.LockScreen(message = lockMessage.value, onUnlock = { authenticate() })
                else FinChirpApp(vm)
            }
        }
    }

    private fun authenticate() {
        if (prompting) return
        prompting = true
        val prompt = BiometricPrompt(
            this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { prompting = false; lockMessage.value = null; locked.value = false }
                override fun onAuthenticationFailed() { lockMessage.value = "Not recognised, try again" }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompting = false
                    lockMessage.value = if (errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_CANCELED) null else errString.toString()
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock FinChirp")
            .setSubtitle("Use your fingerprint, face or screen lock")
            .setAllowedAuthenticators(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { (application as App).repo.supabase.handleDeeplinks(intent) }
        handleIntent(intent)
    }

    /** A tapped notification carries the chat's room id (or none for a chat request). */
    private fun handleIntent(i: Intent?) {
        if (i == null || !i.hasExtra(Notifier.EXTRA_ROOM)) return
        val room = i.getStringExtra(Notifier.EXTRA_ROOM)
        i.removeExtra(Notifier.EXTRA_ROOM)
        lifecycleScope.launch {
            vm.ui.first { it.stage == Stage.Main }
            vm.openFromNotification(room)
        }
    }
}
