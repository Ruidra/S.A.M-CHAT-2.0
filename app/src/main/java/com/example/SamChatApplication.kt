package com.example

import android.app.Application
import android.util.Log
import com.example.data.local.AppDatabase
import com.google.firebase.FirebaseApp

private const val TAG = "SamChatApp"

class SamChatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "==> Application process started (Android API ${android.os.Build.VERSION.SDK_INT}, Device: ${android.os.Build.MODEL})")

        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            Log.i(TAG, "==> Firebase initialized successfully.")
        } catch (e: Exception) {
            Log.e(TAG, "==> CRITICAL: Firebase initialization failed", e)
        }

        try {
            // Warm up Room Database safely
            AppDatabase.getInstance(this)
            Log.i(TAG, "==> Room database initialized successfully.")
        } catch (e: Exception) {
            Log.e(TAG, "==> CRITICAL: Room database initialization failed", e)
        }

        Log.i(TAG, "==> SamChatApplication startup sequence completed.")
    }
}
