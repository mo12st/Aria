package com.aria.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val loaded by Prefs.settings.collectAsState(initial = null)
            val s = loaded
            if (s != null) {
                LaunchedEffect(s.language) {
                    val cur = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                    if (cur != s.language) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(s.language))
                }
                AriaTheme(s) {
                    Surface(Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) { Root(s) }
                }
            }
        }
    }
}

private fun audioPerm() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun Root(s: Settings) {
    val ctx = LocalContext.current
    var perm by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, audioPerm()) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        perm = ContextCompat.checkSelfPermission(ctx, audioPerm()) == PackageManager.PERMISSION_GRANTED
    }
    LaunchedEffect(Unit) {
        if (!perm) {
            val list = if (Build.VERSION.SDK_INT >= 33) arrayOf(audioPerm(), Manifest.permission.POST_NOTIFICATIONS) else arrayOf(audioPerm())
            launcher.launch(list)
        }
        Player.connect()
    }
    LaunchedEffect(perm, s.minLenSec) { if (perm) Library.refresh(s.minLenSec) }

    var screen by remember { mutableStateOf("home") }
    var showNow by remember { mutableStateOf(false) }
    BackHandler(showNow || screen != "home") { if (showNow) showNow = false else screen = "home" }

    Box(Modifier.fillMaxSize()) {
        if (screen == "settings") SettingsScreen(s) { screen = "home" }
        else HomeScreen(s, perm, onSettings = { screen = "settings" }, onOpenNow = { showNow = true },
            onGrant = { launcher.launch(arrayOf(audioPerm())) })
        AnimatedVisibility(showNow, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            NowPlaying(s) { showNow = false }
        }
    }
}
