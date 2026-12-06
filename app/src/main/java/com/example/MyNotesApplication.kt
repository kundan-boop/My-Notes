package com.example

import android.app.Application
import com.example.data.cache.PreloadedNotesCache

class MyNotesApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PreloadedNotesCache.preloadAsync(this)
    }
}
