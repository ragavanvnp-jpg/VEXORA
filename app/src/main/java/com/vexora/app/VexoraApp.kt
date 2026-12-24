package com.vexora.app

import android.app.Application
import com.google.firebase.FirebaseApp

class VexoraApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Firebase auto-initialises from google-services.json when present.
        // Without it the app still runs in local preview mode - never crash.
        try { FirebaseApp.initializeApp(this) } catch (e: Exception) { /* preview mode */ }
    }
}
