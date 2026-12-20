package com.arzhiva.domain.model

/**
 * Injected default language used when no explicit [AppLanguage] preference has been saved yet.
 * Iran store flavors (`myket`, `bazaar`) supply [AppLanguage.PERSIAN]; direct/desktop builds supply
 * [AppLanguage.ENGLISH]. Users can override this at any time in Settings.
 */
data class DefaultAppLanguage(
    val language: AppLanguage = AppLanguage.ENGLISH
)
