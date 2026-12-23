package com.panamatrip.app

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.panamatrip.app.core.datastore.EmojiStyle
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.designsystem.component.LocalEmojiFontFamily
import com.panamatrip.app.core.designsystem.theme.PanamaTripTheme
import com.panamatrip.app.features.onboarding.ui.OnboardingRoute
import com.panamatrip.app.features.onboarding.ui.PanamaSplash
import com.panamatrip.app.navigation.PanamaTripApp
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as PanamaTripApplication).container
        setContent {
            // Caché ligera sincronizada con DataStore: decide sin bloquear tanto
            // el splash como el tema inicial desde el primer frame sin parpadeo.
            val splashCache = remember { getSharedPreferences(SPLASH_CACHE, Context.MODE_PRIVATE) }
            val fullSplash = remember {
                splashCache.getString(KEY_LAST_SPLASH_VERSION, null) != container.appVersion
            }
            val cachedThemeMode = remember {
                splashCache.getString(KEY_THEME_MODE, null)
                    ?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                    ?: ThemeMode.SYSTEM
            }
            val preferences by container.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = null)

            val resolvedThemeMode = preferences?.themeMode ?: cachedThemeMode
            LaunchedEffect(preferences?.themeMode) {
                val persisted = preferences?.themeMode ?: return@LaunchedEffect
                splashCache.edit().putString(KEY_THEME_MODE, persisted.name).apply()
            }

            val darkTheme = when (resolvedThemeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.NIGHT -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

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

            // Fuente de emojis Noto 3D bajo demanda: se descarga una sola vez
            // a filesDir/fonts; sin red o si falla, la familia queda null y
            // todos los emojis caen al sistema sin cambios visibles.
            val emojiStyle = preferences?.emojiStyle
            val emojiFontFile by produceState<java.io.File?>(
                initialValue = null,
                key1 = emojiStyle,
            ) {
                value = if (emojiStyle == EmojiStyle.NOTO_3D) {
                    runCatching { container.emojiFontStore.ensureDownloaded() }.getOrNull()
                } else {
                    null
                }
            }
            val emojiFamily = remember(emojiFontFile) {
                emojiFontFile?.let { file -> FontFamily(Font(file)) }
            }

            PanamaTripTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(LocalEmojiFontFamily provides emojiFamily) {
                    // rememberSaveable: rotar o volver de un diálogo de permisos no
                    // repite el splash; solo un arranque nuevo de Activity lo ve.
                    var showSplash by rememberSaveable { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        if (showSplash) {
                            // Red de seguridad, no cronómetro: la coreografía completa
                            // (~4.5 s) o el acto corto (~1.6 s) corren íntegras y solo
                            // el toque del usuario las salta.
                            delay(if (fullSplash) SPLASH_WATCHDOG_MILLIS else SHORT_SPLASH_WATCHDOG_MILLIS)
                            showSplash = false
                        }
                    }

                    // El splash se va con crossfade: nunca un corte seco hacia
                    // la app ni hacia la superficie de carga de DataStore.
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
                                    // El estreno de esta versión ya se vio: los próximos
                                    // arranques usan el acto corto. `apply()` escribe en
                                    // segundo plano sin bloquear el hilo principal.
                                    splashCache.edit().putString(KEY_LAST_SPLASH_VERSION, container.appVersion).apply()
                                },
                                full = fullSplash,
                            )
                            // DataStore aún carga: superficie sólida, sin repetir splash.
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
        /** Margen amplio sobre los ~4.5 s reales del splash; el toque manda. */
        const val SPLASH_WATCHDOG_MILLIS = 8_000L
        const val SHORT_SPLASH_WATCHDOG_MILLIS = 4_000L
        /** Crossfade de salida del splash: corto, sin corte seco. */
        const val SPLASH_EXIT_FADE_MILLIS = 320
        const val SPLASH_CACHE = "splash_cache"
        const val KEY_LAST_SPLASH_VERSION = "last_splash_version"
        const val KEY_THEME_MODE = "theme_mode"
    }
}

/** Puertas de la pantalla inicial: splash, carga, onboarding y app. */
private enum class SplashGate { SPLASH, LOADING, APP, ONBOARDING }
