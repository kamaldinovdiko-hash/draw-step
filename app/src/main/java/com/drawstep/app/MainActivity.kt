package com.drawstep.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this).apply {
            text = "DrawStep запустился!"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#171522"))
            textSize = 22f
            setPadding(48, 120, 48, 48)
        }
        setContentView(tv)
    }
}
