package com.example.core.i18n

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val localeTag: String,
    val bcp47Tag: String
) {
    ENGLISH("en", "English", "English", "en", "en-IN"),
    HINDI("hi", "हिन्दी", "Hindi", "hi", "hi-IN"),
    KANNADA("kn", "ಕನ್ನಡ", "Kannada", "kn", "kn-IN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class TextSizeOption(val code: String, val scale: Float) {
    NORMAL("normal", 1.0f),
    LARGE("large", 1.14f),
    EXTRA_LARGE("extra_large", 1.28f);

    companion object {
        fun fromCode(code: String?): TextSizeOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NORMAL
    }
}
