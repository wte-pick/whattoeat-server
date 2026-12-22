package com.rubp.whattoeat.server.core.i18n

import java.util.Locale

enum class Language(
    val locale: Locale,
    val separator: String
) {
    CHINESE(Locale.CHINESE, "、"),
    ENGLISH(Locale.ENGLISH, ", ");

    companion object {
        val DEFAULT = CHINESE

        fun fromLocale(locale: Locale): Language =
            entries.find { it.locale.language == locale.language } ?: DEFAULT
    }
}
