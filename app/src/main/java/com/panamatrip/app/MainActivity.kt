package com.panamatrip.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.designsystem.theme.PanamaTripTheme
import com.panamatrip.app.domain.i18n.AppLanguage
import com.panamatrip.app.domain.theme.AppThemeStyle
import com.panamatrip.app.domain.theme.ThemeResolver
import com.panamatrip.app.features.onboarding.ui.OnboardingRoute
import com.panamatrip.app.features.onboarding.ui.PanamaSplash
import com.panamatrip.app.navigation.PanamaTripApp
import kotlinx.coroutines.delay
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var bootLanguage: AppLanguage = AppLanguage.SPANISH

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(SPLASH_CACHE, Context.MODE_PRIVATE)
        val language = AppLanguage.fromStorage(prefs.getString(KEY_APP_LANGUAGE, null))
        bootLanguage = AppLanguage.resolveEffective(language)
        val locale = bootLanguage.toLocale()
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration).apply {
            setLocales(LocaleList(locale))
        }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as PanamaTripApplication).container
        setContent {
            // Caché ligera sincronizada con DataStore: decide sin bloquear tanto
            // el splash como la apariencia y el idioma desde el primer frame.
            val splashCache = remember { getSharedPreferences(SPLASH_CACHE, Context.MODE_PRIVATE) }
            val fullSplash = remember {
                splashCache.getString(KEY_LAST_SPLASH_VERSION, null) != container.appVersion
            }
            val cachedThemeMode = remember {
                splashCache.getString(KEY_THEME_MODE, null)
                    ?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                    ?: ThemeMode.SYSTEM
            }
            val cachedThemeStyle = remember {
                splashCache.getString(KEY_THEME_STYLE, null)
                    ?.let { raw -> runCatching { AppThemeStyle.valueOf(raw) }.getOrNull() }
                    ?: AppThemeStyle.NEOMORPHISM
            }
            val cachedLanguage = remember {
                AppLanguage.fromStorage(splashCache.getString(KEY_APP_LANGUAGE, null))
            }
            val preferences by container.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = null)

            val activeMode = preferences?.themeMode ?: cachedThemeMode
            val activeStyle = preferences?.themeStyle ?: cachedThemeStyle
            val activeLanguage = AppLanguage.resolveEffective(preferences?.appLanguage ?: cachedLanguage)

            LaunchedEffect(preferences?.themeMode, preferences?.themeStyle, preferences?.appLanguage) {
                val persisted = preferences ?: return@LaunchedEffect
                val effective = AppLanguage.resolveEffective(persisted.appLanguage)
                splashCache.edit()
                    .putString(KEY_THEME_MODE, persisted.themeMode.name)
                    .putString(KEY_THEME_STYLE, persisted.themeStyle.name)
                    .putString(KEY_APP_LANGUAGE, effective.name)
                    .apply()
                if (effective != bootLanguage) {
                    bootLanguage = effective
                    Locale.setDefault(effective.toLocale())
                }
            }

            val resolvedTheme = ThemeResolver.resolve(
                mode = activeMode,
                selectedStyle = activeStyle,
                isSystemInDarkTheme = isSystemInDarkTheme(),
            )
            val darkTheme = resolvedTheme.darkTheme

            // Sincroniza los íconos de barra de estado y navegación al cambiar el tema.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            // Provee `LocalResources` y `LocalConfiguration` localizados sin envolver
            // `LocalContext` (el Activity permanece intacto para intents y launchers).
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val locale = remember(activeLanguage) { activeLanguage.toLocale() }
            LaunchedEffect(locale) {
                Locale.setDefault(locale)
            }
            val localizedConfig = remember(baseConfig, locale) {
                Configuration(baseConfig).apply {
                    setLocales(LocaleList(locale))
                }
            }
            val localizedResources = remember(baseContext, localizedConfig) {
                baseContext.createConfigurationContext(localizedConfig).resources
            }

            CompositionLocalProvider(
                LocalResources provides localizedResources,
                LocalConfiguration provides localizedConfig,
            ) {
                PanamaTripTheme(resolvedTheme = resolvedTheme) {
                    // rememberSaveable: rotar o volver de un diálogo de permisos no
                    // repite el splash; solo un arranque nuevo de Activity lo ve.
                    var showSplash by rememberSaveable { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        if (showSplash) {
                            delay(if (fullSplash) SPLASH_WATCHDOG_MILLIS else SHORT_SPLASH_WATCHDOG_MILLIS)
                            showSplash = false
                        }
                    }

                    Crossfade(
                        targetState = if (showSplash) {
                            SplashGate.SPLASH
                        } else {
                            when {
                                preferences == null -> SplashGate.LOADING
                                preferences?.hasCompletedOnboarding == true -> SplashGate.APP
                                else -> SplashGate.ONBOARDING
                            }
                        },
                        animationSpec = tween(durationMillis = SPLASH_EXIT_FADE_MILLIS),
                        label = "splash-exit",
                    ) { gate ->
                        when (gate) {
                            SplashGate.SPLASH -> PanamaSplash(
                                onFinished = {
                                    showSplash = false
                                    splashCache.edit()
                                        .putString(KEY_LAST_SPLASH_VERSION, container.appVersion)
                                        .apply()
                                },
                                full = fullSplash,
                            )
                            SplashGate.LOADING -> Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.surface,
                            ) {}
                            SplashGate.APP -> PanamaTripApp(container)
                            SplashGate.ONBOARDING -> OnboardingRoute(container)
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val SPLASH_WATCHDOG_MILLIS = 8_000L
        const val SHORT_SPLASH_WATCHDOG_MILLIS = 4_000L
        const val SPLASH_EXIT_FADE_MILLIS = 320
        const val SPLASH_CACHE = "splash_cache"
        const val KEY_LAST_SPLASH_VERSION = "last_splash_version"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_THEME_STYLE = "theme_style"
        const val KEY_APP_LANGUAGE = "app_language"
    }
}

/** Puertas de la pantalla inicial: splash, carga, onboarding y app. */
private enum class SplashGate { SPLASH, LOADING, APP, ONBOARDING }
