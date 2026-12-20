package com.arzhiva.domain.model

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    PERSIAN("fa"),
    RUSSIAN("ru"),
    PORTUGUESE_BR("pt-BR"),
    CHINESE_SIMPLIFIED("zh-CN"),
    SPANISH("es"),
    INDONESIAN("id"),
    ITALIAN("it");

    val isRtl: Boolean
        get() = this == PERSIAN

    val isPersian: Boolean
        get() = this == PERSIAN

    companion object {
        /**
         * Languages with complete resource parity shipped in active builds.
         * Partial translations are archived under `locales-backup/`.
         */
        val SUPPORTED_IN_PICKER: List<AppLanguage> = listOf(SYSTEM, ENGLISH, PERSIAN)

        fun fromCode(code: String?): AppLanguage {
            if (code == null) return SYSTEM
            return entries.firstOrNull {
                it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true)
            } ?: SYSTEM
        }
    }
}
