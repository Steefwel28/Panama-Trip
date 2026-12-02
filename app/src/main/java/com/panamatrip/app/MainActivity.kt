package com.panamatrip.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.designsystem.theme.PanamaTripTheme
import com.panamatrip.app.features.onboarding.ui.OnboardingRoute
import com.panamatrip.app.features.onboarding.ui.PanamaSplash
import com.panamatrip.app.navigation.PanamaTripApp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as PanamaTripApplication).container
        setContent {
            // Caché ligera sincronizada solo con la versión instalada: decide
            // sin bloquear si toca el splash largo de estreno o el corto diario.
            val splashCache = remember { getSharedPreferences(SPLASH_CACHE, Context.MODE_PRIVATE) }
            val fullSplash = remember {
                splashCache.getString(KEY_LAST_SPLASH_VERSION, null) != container.appVersion
            }
            val preferences by container.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = null)

            val darkTheme = when (preferences?.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.NIGHT -> true
                // Sin datos aún (o «Según sistema»): el SO manda.
                else -> isSystemInDarkTheme()
            }
            PanamaTripTheme(darkTheme = darkTheme) {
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

                when {
                    showSplash -> PanamaSplash(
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
                    preferences == null -> Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surface,
                    ) {}
                    preferences?.hasCompletedOnboarding == true -> PanamaTripApp(container)
                    else -> OnboardingRoute(container)
                }
            }
        }
    }

    private companion object {
        /** Margen amplio sobre los ~4.5 s reales del splash; el toque manda. */
        const val SPLASH_WATCHDOG_MILLIS = 8_000L
        const val SHORT_SPLASH_WATCHDOG_MILLIS = 4_000L
        const val SPLASH_CACHE = "splash_cache"
        const val KEY_LAST_SPLASH_VERSION = "last_splash_version"
    }
}
