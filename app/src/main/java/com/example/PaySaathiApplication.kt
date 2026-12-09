package com.example

import android.app.Application
import com.example.core.security.configureAppCheck

class PaySaathiApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        configureAppCheck(this, null)
    }
}
