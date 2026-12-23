package com.panamatrip.app.domain.theme

import com.panamatrip.app.core.datastore.ThemeMode

/**
 * Estilo visual extensible para las tarjetas y superficies de la app.
 *
 * Cada estilo define relieve/profundidad suave manteniendo contraste AA y
 * superficies sólidas (sin blur translúcido ni bordes grises).
 */
enum class AppThemeStyle {
    NEOMORPHISM,
    SKEUOMORPHISM,
}

/**
 * Resultado inmutable de resolver el modo base, el tema visual y el estado
 * actual del sistema.
 */
data class ResolvedTheme(
    val mode: ThemeMode,
    val darkTheme: Boolean,
    val isOled: Boolean,
    /** `null` cuando OLED está activo: OLED jamás se mezcla con temas. */
    val activeStyle: AppThemeStyle?,
    /** `false` cuando OLED está activo para deshabilitar/ocultar el selector. */
    val themeSelectorEnabled: Boolean,
    /** Tema guardado del usuario; se preserva intacto al entrar y salir de OLED. */
    val preservedStyle: AppThemeStyle,
)

/**
 * Regla estricta de apariencia de Panama-Trip:
 * - [ThemeMode.OLED]: negro puro (#000000) de alto contraste; bloquea e ignora
 *   cualquier [AppThemeStyle] sin borrar el tema elegido por el usuario.
 * - [ThemeMode.SYSTEM]: sigue el modo claro/oscuro del sistema en vivo y sí
 *   aplica el [AppThemeStyle] encima.
 * - [ThemeMode.LIGHT] y [ThemeMode.NIGHT]: aplican el modo fijo y mantienen
 *   habilitado el [AppThemeStyle].
 */
object ThemeResolver {

    fun resolve(
        mode: ThemeMode,
        selectedStyle: AppThemeStyle,
        isSystemInDarkTheme: Boolean,
    ): ResolvedTheme = when (mode) {
        ThemeMode.OLED -> ResolvedTheme(
            mode = mode,
            darkTheme = true,
            isOled = true,
            activeStyle = null,
            themeSelectorEnabled = false,
            preservedStyle = selectedStyle,
        )
        ThemeMode.LIGHT -> ResolvedTheme(
            mode = mode,
            darkTheme = false,
            isOled = false,
            activeStyle = selectedStyle,
            themeSelectorEnabled = true,
            preservedStyle = selectedStyle,
        )
        ThemeMode.NIGHT -> ResolvedTheme(
            mode = mode,
            darkTheme = true,
            isOled = false,
            activeStyle = selectedStyle,
            themeSelectorEnabled = true,
            preservedStyle = selectedStyle,
        )
        ThemeMode.SYSTEM -> ResolvedTheme(
            mode = mode,
            darkTheme = isSystemInDarkTheme,
            isOled = false,
            activeStyle = selectedStyle,
            themeSelectorEnabled = true,
            preservedStyle = selectedStyle,
        )
    }
}
