package com.memoryai.core.language

import java.util.Locale

data class AppLanguageOption(
    val tag: String,
    val promptName: String?
)

object AppLanguages {
    const val AUTO = "auto"
    const val PORTUGUESE_BRAZIL = "pt-BR"
    const val ENGLISH_US = "en-US"
    const val SPANISH = "es-ES"

    val supportedOptions = listOf(
        AppLanguageOption(AUTO, null),
        AppLanguageOption(PORTUGUESE_BRAZIL, "Brazilian Portuguese"),
        AppLanguageOption(ENGLISH_US, "English"),
        AppLanguageOption(SPANISH, "Spanish")
    )

    fun defaultFromDevice(locale: Locale = Locale.getDefault()): String {
        return when (locale.language.lowercase(Locale.US)) {
            "pt" -> PORTUGUESE_BRAZIL
            "en" -> ENGLISH_US
            "es" -> SPANISH
            else -> AUTO
        }
    }

    fun normalizeTag(tag: String?): String {
        val normalized = tag
            ?.trim()
            ?.replace('_', '-')
            ?.takeIf { it.isNotBlank() }
            ?: return AUTO

        return when (normalized.lowercase(Locale.US)) {
            AUTO -> AUTO
            "pt", "pt-br", "ptb", "br", "portuguese", "portuguese-brazil" -> PORTUGUESE_BRAZIL
            "en", "en-us", "english" -> ENGLISH_US
            "es", "es-es", "spanish", "espanol" -> SPANISH
            else -> AUTO
        }
    }

    fun promptName(tag: String?): String? {
        val normalized = normalizeTag(tag)
        return supportedOptions.firstOrNull { it.tag == normalized }?.promptName
    }

    fun isConcreteLanguage(tag: String?): Boolean = promptName(tag) != null
}
