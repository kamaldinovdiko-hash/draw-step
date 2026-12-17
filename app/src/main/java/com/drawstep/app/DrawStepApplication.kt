package com.drawstep.app

import android.app.Application

class DrawStepApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
    }
}
