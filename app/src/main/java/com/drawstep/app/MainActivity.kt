package com.drawstep.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.drawstep.app.ui.DrawStepApp
import com.drawstep.app.ui.theme.DrawStepTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Если прошлый запуск закончился вылетом — сначала показываем причину
        if (CrashHandler.hasCrash(this)) {
            CrashHandler.showCrashScreen(this)
            finish()
            return
        }

        setContent {
            DrawStepTheme {
                DrawStepApp()
            }
        }
    }
}
