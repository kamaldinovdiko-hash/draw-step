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
import com.drawstep.app.ui.DrawStepApp
import com.drawstep.app.ui.theme.DrawStepTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val crashFile = File(filesDir, "last_crash.txt")
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                crashFile.writeText(Log.getStackTraceString(e))
            } catch (_: Throwable) {
            }
            prev?.uncaughtException(t, e)
        }

        super.onCreate(savedInstanceState)

        if (crashFile.exists()) {
            showCrash(crashFile.readText(), crashFile)
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#171522"))
            setPadding(48, 120, 48, 48)
        }
        val info = TextView(this).apply {
            text = "ComponentActivity работает! Нажми кнопку, чтобы запустить интерфейс DrawStep:"
            setTextColor(Color.WHITE)
            textSize = 18f
            setPadding(0, 0, 0, 32)
        }
        val btn = Button(this).apply {
            text = "Запустить DrawStep"
            setOnClickListener {
                try {
                    setContent {
                        DrawStepTheme {
                            DrawStepApp()
                        }
                    }
                } catch (e: Throwable) {
                    val trace = Log.getStackTraceString(e)
                    crashFile.writeText(trace)
                    showCrash(trace, crashFile)
                }
            }
        }
        root.addView(info)
        root.addView(btn)
        setContentView(root)
    }

    private fun showCrash(trace: String, crashFile: File) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#171522"))
            setPadding(36, 72, 36, 36)
        }
        val title = TextView(this).apply {
            text = "Поймали ошибку! Пришли скриншот:"
            setTextColor(Color.parseColor("#4CD6FF"))
            textSize = 18f
            setPadding(0, 0, 0, 20)
        }
        val clearBtn = Button(this).apply {
            text = "Очистить и назад"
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
            setPadding(0, 20, 0, 20)
        }
        scroll.addView(body)
        root.addView(title)
        root.addView(clearBtn)
        root.addView(scroll)
        setContentView(root)
    }
}
