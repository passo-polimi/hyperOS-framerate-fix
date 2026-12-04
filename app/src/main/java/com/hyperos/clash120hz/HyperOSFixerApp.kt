package com.hyperos.clash120hz

import android.app.Application
import com.hyperos.clash120hz.core.FixManager
import com.hyperos.clash120hz.shizuku.ShizukuHelper

class HyperOSFixerApp : Application() {

    override fun onCreate() {
        super.onCreate()
        FixManager.init(this)
        ShizukuHelper.init()
    }

    override fun onTerminate() {
        super.onTerminate()
        ShizukuHelper.cleanup()
    }
}
