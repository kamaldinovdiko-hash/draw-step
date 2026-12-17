package com.drawstep.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

object CrashHandler {
    private const val CRASH_FILE = "last_crash.txt"

    fun crashFile(context: Context): File = File(context.filesDir, CRASH_FILE)

    fun hasCrash(context: Context): Boolean = crashFile(context).exists()

    fun readCrash(context: Context): String =
        try {
            crashFile(context).readText()
        } catch (_: Throwable) {
            ""
        }

    fun clear(context: Context) {
        try {
            crashFile(context).delete()
        } catch (_: Throwable) {
        }
    }

    fun showCrashScreen(context: Context) {
        val intent = Intent(context, CrashActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(app: Application) {
        // В отдельном процессе экрана ошибки обработчик не нужен
        if (isCrashProcess()) return

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            var shown = false
            try {
                crashFile(app).writeText(buildReport(app, thread, error))
                showCrashScreen(app)
                shown = true
            } catch (_: Throwable) {
            }

            if (shown) {
                try {
                    Thread.sleep(400)
                } catch (_: Throwable) {
                }
                Process.killProcess(Process.myPid())
                exitProcess(10)
            } else {
                previous?.uncaughtException(thread, error)
            }
        }
    }

    private fun isCrashProcess(): Boolean =
        try {
            val name = if (Build.VERSION.SDK_INT >= 28) {
                Application.getProcessName()
            } else {
                File("/proc/self/cmdline").readText().trim { it <= ' ' }
            }
            name.endsWith(":crash")
        } catch (_: Throwable) {
            false
        }

    private fun buildReport(context: Context, thread: Thread, error: Throwable): String {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val version = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (_: Throwable) {
            "?"
        }
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return buildString {
            appendLine("Время: $time")
            appendLine("Версия приложения: $version")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Поток: ${thread.name}")
            appendLine()
            append(sw.toString())
        }
    }
}
