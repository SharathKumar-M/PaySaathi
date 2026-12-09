package com.example.core.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AppCheckInit"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val isProviderInstalled = AtomicBoolean(false)

internal fun installAppCheckProvider(
    context: Context,
    @Suppress("UNUSED_PARAMETER") intent: Intent?
) {
    if (!isProviderInstalled.compareAndSet(false, true)) {
        return
    }
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId != 0) {
        val siteKey = context.getString(resId)
        if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        } else {
            isProviderInstalled.set(false)
            Log.e(TAG, "recaptcha_site_key resource string is blank.")
        }
    } else {
        isProviderInstalled.set(false)
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
    }
}
