package com.example

import android.app.Application
import com.example.core.configureAppCheck
import com.example.core.ensureFirebaseInitialized

class BlowUpApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureFirebaseInitialized(this)
        configureAppCheck(this, null)
    }
}
