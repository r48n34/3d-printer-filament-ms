package com.spoolbook.app.settings

/** Device-local presentation choice shared by the app and its widgets. */
enum class AppTheme(
    val storageValue: String,
    val label: String,
) {
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    SYSTEM("system", "System default"),
    ;

    fun resolve(systemDark: Boolean): Boolean =
        when (this) {
            LIGHT -> false
            DARK -> true
            SYSTEM -> systemDark
        }

    companion object {
        fun fromStorage(value: String?): AppTheme = entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}
