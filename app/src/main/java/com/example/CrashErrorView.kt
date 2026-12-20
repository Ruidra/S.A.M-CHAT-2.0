package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Pure Android View crash diagnostic screen (zero Compose/Material3 dependency).
 * Safely displays persisted startup errors even if Compose, Room, or Firebase fails.
 */
fun buildCrashDiagnosticView(
    context: Context,
    report: String,
    onRetryLaunch: () -> Unit,
): View {
    fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics,
    ).toInt()

    val scrollView = ScrollView(context).apply {
        fitsSystemWindows = true
        setBackgroundColor(Color.parseColor("#F5F7FA"))
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
    }

    val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(24), dp(20), dp(24))
    }

    val titleView = TextView(context).apply {
        text = "S.A.M-CHAT Startup Error Report"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.parseColor("#B3261E"))
        setPadding(0, 0, 0, dp(8))
    }

    val subtitleView = TextView(context).apply {
        text = "The app hit an unexpected error on the previous launch. " +
            "Copy this report to share the exact cause, or try opening the app again."
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTextColor(Color.parseColor("#374151"))
        setPadding(0, 0, 0, dp(16))
    }

    val buttonRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 0, 0, dp(16))
    }

    val copyButton = Button(context).apply {
        text = "Copy Error Report"
        isAllCaps = false
        setTextColor(Color.WHITE)
        minHeight = dp(48)
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#0B57D0"))
            cornerRadius = dp(8).toFloat()
        }
        setPadding(dp(16), dp(10), dp(16), dp(10))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(8)
        }
        setOnClickListener {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("S.A.M-CHAT Crash Report", report))
                Toast.makeText(context, "Error report copied", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Clipboard unavailable", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val retryButton = Button(context).apply {
        text = "Try Opening App"
        isAllCaps = false
        setTextColor(Color.parseColor("#111827"))
        minHeight = dp(48)
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#E5E7EB"))
            cornerRadius = dp(8).toFloat()
        }
        setPadding(dp(16), dp(10), dp(16), dp(10))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(8)
        }
        setOnClickListener { onRetryLaunch() }
    }

    val reportBox = TextView(context).apply {
        text = report
        typeface = Typeface.MONOSPACE
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(Color.parseColor("#111827"))
        setTextIsSelectable(true)
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            setStroke(dp(1), Color.parseColor("#D1D5DB"))
            cornerRadius = dp(8).toFloat()
        }
        setPadding(dp(12), dp(12), dp(12), dp(12))
    }

    buttonRow.addView(copyButton)
    buttonRow.addView(retryButton)
    container.addView(titleView)
    container.addView(subtitleView)
    container.addView(buttonRow)
    container.addView(reportBox)
    scrollView.addView(container)

    return scrollView
}
