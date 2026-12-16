package com.drawstep.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.drawstep.app.ui.DrawStepApp
import com.drawstep.app.ui.theme.DrawStepTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DrawStepTheme {
                DrawStepApp()
            }
        }
    }
}
