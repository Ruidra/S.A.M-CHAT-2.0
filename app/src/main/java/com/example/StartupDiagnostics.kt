package com.example

import android.content.Context
import android.os.Build
import android.util.Log
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

enum class StartupStage(val label: String) {
    APP_PROCESS("Application process started"),
    FIREBASE("Firebase initialized"),
    SUPABASE("Supabase initialized"),
    DATABASE("Database initialized"),
    MAIN_ACTIVITY("MainActivity created"),
    COMPOSE_UI("Compose UI loaded"),
    NAVIGATION("Navigation initialized"),
}

enum class StartupStatus {
    OK,
    WARN,
    FAILED,
}

data class StartupLogEntry(
    val stage: StartupStage,
    val status: StartupStatus,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Centralized, secret-safe startup diagnostics logger.
 * Never logs API keys, passwords, tokens, or private user content.
 */
object StartupDiagnostics {
    const val TAG = "SamChatStartup"

    private val entries = CopyOnWriteArrayList<StartupLogEntry>()
    private val crashHandlerInstalled = AtomicBoolean(false)

    @Volatile
    var lastStageLabel: String = "none"
        private set

    fun installUncaughtExceptionHandler(context: Context) {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                Log.e(
                    TAG,
                    "UNCAUGHT EXCEPTION on thread=${thread.name} " +
                        "api=${Build.VERSION.SDK_INT} model=${Build.MODEL} " +
                        "lastStage='$lastStageLabel' pkg=${appContext.packageName}",
                    throwable,
                )
            } catch (_: Throwable) {
                // Avoid throwing inside crash handler
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun recordOk(stage: StartupStage, detail: String = "") {
        lastStageLabel = stage.label
        val entry = StartupLogEntry(stage = stage, status = StartupStatus.OK, detail = detail)
        entries.add(entry)
        val suffix = if (detail.isBlank()) "" else " — $detail"
        Log.i(TAG, "[OK] ${stage.label}$suffix")
    }

    fun recordWarn(stage: StartupStage, detail: String, error: Throwable? = null) {
        lastStageLabel = "${stage.label} (warn)"
        val entry = StartupLogEntry(stage = stage, status = StartupStatus.WARN, detail = detail)
        entries.add(entry)
        if (error != null) {
            Log.w(TAG, "[WARN] ${stage.label} — $detail", error)
        } else {
            Log.w(TAG, "[WARN] ${stage.label} — $detail")
        }
    }

    fun recordFailure(stage: StartupStage, detail: String, error: Throwable) {
        lastStageLabel = "${stage.label} (failed)"
        val entry = StartupLogEntry(stage = stage, status = StartupStatus.FAILED, detail = detail)
        entries.add(entry)
        Log.e(TAG, "[FAIL] ${stage.label} — $detail", error)
    }

    fun snapshot(): List<StartupLogEntry> = entries.toList()

    fun summaryForErrorScreen(): String {
        return entries.takeLast(10).joinToString("\n") { e ->
            val badge = when (e.status) {
                StartupStatus.OK -> "OK"
                StartupStatus.WARN -> "WARN"
                StartupStatus.FAILED -> "FAIL"
            }
            "[$badge] ${e.stage.label}" + if (e.detail.isNotBlank()) ": ${e.detail}" else ""
        }
    }
}
