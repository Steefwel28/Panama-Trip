package com.panamatrip.app.domain.i18n

import java.util.Locale

/**
 * Idiomas turísticos de Panama-Trip.
 *
 * Español (ES) e Inglés (EN) están activos en v0.12.1-alpha. Portugués (PT),
 * Francés (FR) y Alemán (DE) quedan declarados en el catálogo para habilitarse
 * en futuras 0.12.x-alpha sin romper el respaldo automático hacia inglés.
 */
enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    val codeLabel: String,
    val isEnabled: Boolean,
) {
    SPANISH(tag = "es", nativeName = "Español", codeLabel = "ES", isEnabled = true),
    ENGLISH(tag = "en", nativeName = "English", codeLabel = "EN", isEnabled = true),
    PORTUGUESE(tag = "pt", nativeName = "Português", codeLabel = "PT", isEnabled = false),
    FRENCH(tag = "fr", nativeName = "Français", codeLabel = "FR", isEnabled = false),
    GERMAN(tag = "de", nativeName = "Deutsch", codeLabel = "DE", isEnabled = false);

    fun toLocale(): Locale = Locale.forLanguageTag(resolveEffective(this).tag)

    companion object {
        val activeLanguages: List<AppLanguage> get() = entries.filter { it.isEnabled }
        val upcomingLanguages: List<AppLanguage> get() = entries.filterNot { it.isEnabled }

        /**
         * Resuelve el idioma efectivo para cargar recursos: si un idioma futuro
         * todavía no está habilitado, cae limpiamente a [ENGLISH].
         */
        fun resolveEffective(requested: AppLanguage): AppLanguage =
            if (requested.isEnabled) requested else ENGLISH

        fun fromStorage(raw: String?): AppLanguage {
            if (raw.isNullOrBlank()) return SPANISH
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.tag.equals(raw, ignoreCase = true)
            } ?: ENGLISH
        }
    }
}
