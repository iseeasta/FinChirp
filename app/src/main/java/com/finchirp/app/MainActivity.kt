package com.finchirp.app

import android.Manifest
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.finchirp.app.push.Push
import com.finchirp.app.ui.FinChirpApp
import com.finchirp.app.ui.FinChirpTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* granted or not, the app works either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = vm.onStart()
            override fun onStop(owner: LifecycleOwner) = vm.onStop()
        })

        // Ask for notification permission once, at the moment a room exists (not on first launch).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.ui.map { it.screen }.distinctUntilChanged().collect { screen ->
                    val prefs = (application as App).repo.prefs
                    if ((screen == Screen.Waiting || screen == Screen.Chat) &&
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

        setContent { FinChirpTheme { FinChirpApp(vm) } }
    }
}
