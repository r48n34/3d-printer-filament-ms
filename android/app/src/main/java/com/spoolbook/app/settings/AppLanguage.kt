package com.spoolbook.app.settings

import java.util.Locale

/** Device-local app language. System default follows the Android locale list. */
enum class AppLanguage(
    val storageValue: String,
    val languageTag: String?,
    val nativeName: String,
) {
    SYSTEM("system", null, ""),
    ENGLISH("en", "en", "English"),
    TRADITIONAL_CHINESE("zh-TW", "zh-TW", "繁體中文"),
    SIMPLIFIED_CHINESE("zh-CN", "zh-CN", "简体中文"),
    JAPANESE("ja", "ja", "日本語"),
    ;

    fun resolve(tags: List<String>): AppLanguage {
        if (this != SYSTEM) return this
        for (tag in tags) {
            val locale = Locale.forLanguageTag(tag.replace('_', '-'))
            when (locale.language.lowercase()) {
                "zh" -> {
                    val script = locale.script.lowercase()
                    val country = locale.country.uppercase()
                    return when {
                        script == "hant" || country in setOf("TW", "HK", "MO") -> TRADITIONAL_CHINESE
                        script == "hans" || country in setOf("CN", "SG") -> SIMPLIFIED_CHINESE
                        else -> SIMPLIFIED_CHINESE
                    }
                }
                "ja" -> return JAPANESE
                "en" -> return ENGLISH
            }
        }
        return ENGLISH
    }

    companion object {
        fun fromStorage(value: String?): AppLanguage = entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}
