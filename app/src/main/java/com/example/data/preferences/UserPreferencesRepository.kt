package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.TextSizeOption
import com.example.data.remote.BackendUrlConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.paySaathiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "paysaathi_accessibility_prefs"
)

data class UserAccessibilityPrefs(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val textSize: TextSizeOption = TextSizeOption.LARGE,
    val autoReadSaathi: Boolean = true,
    val slowVoice: Boolean = true,
    val fastApiBaseUrl: String = DEFAULT_BACKEND_URL,
    val selectedCountryIso: String = "IN"
) {
    companion object {
        val DEFAULT_BACKEND_URL: String
            get() = BackendUrlConfig.defaultBackendUrl()
    }
}

class UserPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.paySaathiDataStore

    val preferencesFlow: Flow<UserAccessibilityPrefs> = dataStore.data.map { prefs ->
        val savedUrl = prefs[KEY_FASTAPI_URL]?.trim().orEmpty()
        UserAccessibilityPrefs(
            language = AppLanguage.fromCode(prefs[KEY_LANGUAGE]),
            textSize = TextSizeOption.fromCode(prefs[KEY_TEXT_SIZE] ?: TextSizeOption.LARGE.code),
            autoReadSaathi = prefs[KEY_AUTO_READ] ?: true,
            slowVoice = prefs[KEY_SLOW_VOICE] ?: true,
            fastApiBaseUrl = BackendUrlConfig.resolveEffectiveBaseUrl(savedUrl),
            selectedCountryIso = prefs[KEY_COUNTRY_ISO]?.uppercase() ?: "IN"
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_LANGUAGE] = language.code }
    }

    suspend fun setTextSize(option: TextSizeOption) {
        dataStore.edit { it[KEY_TEXT_SIZE] = option.code }
    }

    suspend fun setAutoReadSaathi(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_READ] = enabled }
    }

    suspend fun setSlowVoice(enabled: Boolean) {
        dataStore.edit { it[KEY_SLOW_VOICE] = enabled }
    }

    suspend fun setFastApiBaseUrl(url: String) {
        dataStore.edit { it[KEY_FASTAPI_URL] = url.trim() }
    }

    suspend fun setSelectedCountryIso(isoCode: String) {
        dataStore.edit { it[KEY_COUNTRY_ISO] = isoCode.trim().uppercase() }
    }

    private companion object {
        val KEY_LANGUAGE = stringPreferencesKey("language_code")
        val KEY_TEXT_SIZE = stringPreferencesKey("text_size_option")
        val KEY_AUTO_READ = booleanPreferencesKey("auto_read_saathi")
        val KEY_SLOW_VOICE = booleanPreferencesKey("slow_voice_speed")
        val KEY_FASTAPI_URL = stringPreferencesKey("fastapi_base_url")
        val KEY_COUNTRY_ISO = stringPreferencesKey("selected_country_iso")
    }
}
