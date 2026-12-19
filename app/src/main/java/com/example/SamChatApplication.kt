package com.example

import android.app.Application
import android.os.Build
import com.example.data.local.AppDatabase
import com.example.data.remote.SupabaseDiscoveryClient
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SamChatApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        StartupDiagnostics.installUncaughtExceptionHandler(this)

        val abis = Build.SUPPORTED_ABIS?.joinToString(",").orEmpty().ifBlank { "unknown" }
        StartupDiagnostics.recordOk(
            StartupStage.APP_PROCESS,
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), Device: ${Build.MODEL}, ABIs: $abis",
        )

        // Safe optional Firebase initialization (catch Throwable for LinkageError/NoClassDefFoundError on older APIs)
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val app = FirebaseApp.initializeApp(this)
                if (app != null) {
                    StartupDiagnostics.recordOk(StartupStage.FIREBASE, "Initialized default FirebaseApp")
                } else {
                    StartupDiagnostics.recordWarn(
                        StartupStage.FIREBASE,
                        "FirebaseApp.initializeApp returned null (check google-services.json)",
                    )
                }
            } else {
                StartupDiagnostics.recordOk(StartupStage.FIREBASE, "Already initialized by FirebaseInitProvider")
            }
        } catch (t: Throwable) {
            StartupDiagnostics.recordFailure(
                StartupStage.FIREBASE,
                "Firebase initialization failed; continuing in degraded mode",
                t,
            )
        }

        // Safe Supabase configuration check (no network call on main thread; no secrets logged)
        try {
            val supabaseClient = SupabaseDiscoveryClient()
            if (supabaseClient.isConfigured()) {
                StartupDiagnostics.recordOk(StartupStage.SUPABASE, "Supabase URL & anon key configured")
            } else {
                StartupDiagnostics.recordWarn(
                    StartupStage.SUPABASE,
                    "Supabase credentials missing or placeholder; local messaging remains active",
                )
            }
        } catch (t: Throwable) {
            StartupDiagnostics.recordFailure(
                StartupStage.SUPABASE,
                "Supabase client configuration check failed",
                t,
            )
        }

        // Warm up and verify Room SQLite database on a background IO thread
        appScope.launch {
            try {
                val db = AppDatabase.getInstance(this@SamChatApplication)
                db.openHelper.readableDatabase
                StartupDiagnostics.recordOk(StartupStage.DATABASE, "Room SQLite database opened (schema v5)")
            } catch (t: Throwable) {
                StartupDiagnostics.recordFailure(
                    StartupStage.DATABASE,
                    "Room database open failed on background thread",
                    t,
                )
            }
        }
    }
}
