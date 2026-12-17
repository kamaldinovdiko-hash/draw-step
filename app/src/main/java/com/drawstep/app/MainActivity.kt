package com.drawstep.app

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import com.drawstep.app.ui.DrawStepApp
import com.drawstep.app.ui.theme.DrawStepTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(23, 21, 34)
        window.navigationBarColor = Color.rgb(23, 21, 34)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val crashFile = File(filesDir, "last_crash.txt")
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                crashFile.writeText(Log.getStackTraceString(throwable))
            } catch (_: Exception) {
            }
            previousHandler?.uncaughtException(thread, throwable)
        }

        if (crashFile.exists()) {
            showCrashScreen(crashFile.readText(), crashFile)
            return
        }

        try {
            setContent {
                DrawStepTheme {
                    DrawStepApp()
                }
            }
        } catch (t: Throwable) {
            val trace = Log.getStackTraceString(t)
            try {
                crashFile.writeText(trace)
            } catch (_: Exception) {
            }
            showCrashScreen(trace, crashFile)
        }
    }

    private fun showCrashScreen(trace: String, crashFile: File) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#171522"))
            setPadding(36, 72, 36, 36)
        }
        val title = TextView(this).apply {
            text = "DrawStep поймал ошибку (пришли скриншот):"
            setTextColor(Color.parseColor("#4CD6FF"))
            textSize = 18f
            setPadding(0, 0, 0, 24)
        }
        val retryBtn = Button(this).apply {
            text = "Сбросить и попробовать снова"
            setOnClickListener {
                crashFile.delete()
                recreate()
            }
        }
        val scroll = ScrollView(this)
        val body = TextView(this).apply {
            text = trace
            setTextColor(Color.WHITE)
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(0, 24, 0, 24)
        }
        scroll.addView(body)
        root.addView(title)
        root.addView(retryBtn)
        root.addView(scroll)
        setContentView(root)
    }
}
