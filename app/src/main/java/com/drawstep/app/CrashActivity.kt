package com.drawstep.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Экран с причиной вылета. Работает в отдельном процессе (:crash)
 * и не использует Compose, чтобы сам не упасть от той же ошибки.
 */
class CrashActivity : Activity() {

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val report = CrashHandler.readCrash(this).ifBlank { "Отчёт об ошибке пуст." }
        val lines = report.lines()
        val cause = lines.lastOrNull { it.startsWith("Caused by:") }
            ?: lines.firstOrNull { it.contains("Exception") || it.contains("Error") }
            ?: "Неизвестная ошибка"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#171522"))
            setPadding(dp(16), dp(40), dp(16), dp(16))
        }

        val title = TextView(this).apply {
            text = "Приложение вылетело"
            setTextColor(Color.parseColor("#4CD6FF"))
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
        }

        val causeLabel = TextView(this).apply {
            text = "Причина:"
            setTextColor(Color.parseColor("#A7A2BE"))
            textSize = 13f
            setPadding(0, dp(12), 0, dp(2))
        }

        val causeText = TextView(this).apply {
            text = cause
            setTextColor(Color.parseColor("#FF8A80"))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextIsSelectable(true)
        }

        val copyBtn = Button(this).apply {
            text = "Копировать всё"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("crash", report))
                Toast.makeText(this@CrashActivity, "Скопировано", Toast.LENGTH_SHORT).show()
            }
        }

        val shareBtn = Button(this).apply {
            text = "Отправить"
            setOnClickListener {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report.take(100_000))
                }
                startActivity(Intent.createChooser(send, "Отправить отчёт"))
            }
        }

        val topButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(copyBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(shareBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }

        val body = TextView(this).apply {
            text = report
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(0, dp(8), 0, dp(8))
        }
        val scroll = ScrollView(this).apply { addView(body) }

        val restartBtn = Button(this).apply {
            text = "Очистить и запустить заново"
            setOnClickListener {
                CrashHandler.clear(this@CrashActivity)
                val launch = packageManager.getLaunchIntentForPackage(packageName)
                launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                if (launch != null) startActivity(launch)
                finish()
            }
        }

        root.addView(title)
        root.addView(causeLabel)
        root.addView(causeText)
        root.addView(topButtons)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(restartBtn)
        setContentView(root)
    }
}

