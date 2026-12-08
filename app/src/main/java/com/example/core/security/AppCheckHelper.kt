package com.example.core.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp

private const val TAG = "AppCheckInit"

fun configureAppCheck(context: Context, intent: Intent? = null) {
    try {
        val appContext = context.applicationContext ?: context
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        installAppCheckProvider(appContext, intent)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check: ${e::class.java.simpleName}")
    }
}
