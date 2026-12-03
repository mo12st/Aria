package com.aria.player

import android.app.Application

class AriaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        History.init(this)
        Playlists.init(this)
        Library.init(this)
        Player.init(this)
        GeminiProvider.init(this)
    }
}
