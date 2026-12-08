package com.example.data.remote

import com.example.BuildConfig

internal object BackendUrlConfig {
    fun defaultBackendUrl(): String = BuildConfig.RELEASE_BACKEND_URL

    fun resolveEffectiveBaseUrl(savedUrl: String): String =
        savedUrl.trim().ifBlank { defaultBackendUrl() }
}
