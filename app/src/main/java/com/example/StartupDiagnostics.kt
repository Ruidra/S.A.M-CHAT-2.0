package com.example

import android.content.Context
import android.os.Build
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
 * Centralized, secret-safe startup diagnostics logger and crash report store.
 * Never logs API keys, passwords, tokens, or private user content.
 */
object StartupDiagnostics {
    const val TAG = "SamChatStartup"
    private const val PREFS_NAME = "sam_chat_crash_diag"
    private const val KEY_PENDING_REPORT = "pending_crash_report"
    private const val MAX_STACK_LINES = 25

    private val secretPatterns = listOf(
        Regex("AIza[0-9A-Za-z_\\-]{20,}"),
        Regex("Bearer\\s+[0-9A-Za-z._\\-]{16,}", RegexOption.IGNORE_CASE),
        Regex("eyJ[0-9A-Za-z_\\-]+\\.[0-9A-Za-z_\\-]+\\.[0-9A-Za-z_\\-]+"),
        Regex("(key|token|password|secret|apikey|api_key)=[^&\\s]+", RegexOption.IGNORE_CASE),
    )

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
                saveCrashReport(
                    context = appContext,
                    throwable = throwable,
                    threadName = thread.name,
                )
            } catch (_: Throwable) {
                // Avoid throwing inside crash handler
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun saveCrashReport(
        context: Context,
        throwable: Throwable,
        stageOverride: String? = null,
        threadName: String = Thread.currentThread().name,
    ): String {
        val report = formatCrashReport(
            throwable = throwable,
            stage = stageOverride ?: lastStageLabel,
            threadName = threadName,
        )
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            // Synchronous commit() is required so the report survives immediate process death.
            prefs.edit().putString(KEY_PENDING_REPORT, report).commit()
        } catch (_: Throwable) {
            // Never crash while trying to record a crash
        }
        return report
    }

    fun getPendingCrashReport(context: Context): String? {
        return try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString(KEY_PENDING_REPORT, null)?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    fun clearPendingCrashReport(context: Context) {
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove(KEY_PENDING_REPORT).commit()
        } catch (_: Throwable) {
            // Ignore cleanup failure
        }
    }

    fun formatCrashReport(
        throwable: Throwable,
        stage: String = lastStageLabel,
        threadName: String = Thread.currentThread().name,
    ): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        val abis = Build.SUPPORTED_ABIS?.joinToString(",").orEmpty().ifBlank { "unknown" }
        val message = sanitize(throwable.message ?: "(no message)")
        val stackLines = buildList {
            var current: Throwable? = throwable
            var depth = 0
            while (current != null && depth < 3 && size < MAX_STACK_LINES) {
                if (depth > 0) {
                    add("Caused by: ${current.javaClass.name}: ${sanitize(current.message ?: "(no message)")}")
                }
                val remaining = MAX_STACK_LINES - size
                current.stackTrace.take(remaining).forEach { frame ->
                    add("  at $frame")
                }
                current = current.cause
                depth++
            }
        }
        return buildString {
            appendLine("Time: $timestamp")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("ABIs: $abis")
            appendLine("Last stage: $stage")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable.javaClass.name}")
            appendLine("Message: $message")
            appendLine()
            appendLine("Stack trace:")
            stackLines.forEach { appendLine(it) }
            val stageLog = summaryForErrorScreen()
            if (stageLog.isNotBlank()) {
                appendLine()
                appendLine("Startup stages:")
                appendLine(stageLog)
            }
        }.trimEnd()
    }

    private fun sanitize(raw: String): String {
        var result = raw
        for (pattern in secretPatterns) {
            result = if (pattern.pattern.contains("=")) {
                pattern.replace(result) { match -> "${match.groupValues[1]}=[REDACTED]" }
            } else {
                pattern.replace(result, "[REDACTED]")
            }
        }
        return result.take(500)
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
