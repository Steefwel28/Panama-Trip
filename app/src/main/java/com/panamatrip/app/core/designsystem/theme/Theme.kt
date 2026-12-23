package com.panamatrip.app.core.designsystem.theme

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.domain.theme.AppThemeStyle
import com.panamatrip.app.domain.theme.ResolvedTheme
import com.panamatrip.app.domain.theme.ThemeResolver

private val LightColorScheme = lightColorScheme(
    primary = Color(BrandPalette.Jungle),
    onPrimary = Color(BrandPalette.White),
    primaryContainer = Color(BrandPalette.JungleMist),
    onPrimaryContainer = Color(BrandPalette.JungleDeep),
    inversePrimary = Color(BrandPalette.JungleLight),
    secondary = Color(BrandPalette.Stone),
    onSecondary = Color(BrandPalette.White),
    secondaryContainer = Color(BrandPalette.StoneMist),
    onSecondaryContainer = Color(BrandPalette.StoneDeep),
    tertiary = Color(BrandPalette.Terracotta),
    onTertiary = Color(BrandPalette.White),
    tertiaryContainer = Color(BrandPalette.TerracottaMist),
    onTertiaryContainer = Color(BrandPalette.TerracottaDeep),
    background = Color(BrandPalette.Sand),
    onBackground = Color(BrandPalette.Ink),
    surface = Color(BrandPalette.Sand),
    onSurface = Color(BrandPalette.Ink),
    surfaceVariant = Color(BrandPalette.SandVariant),
    onSurfaceVariant = Color(BrandPalette.InkMuted),
    surfaceTint = Color(BrandPalette.Jungle),
    inverseSurface = Color(BrandPalette.Ink),
    inverseOnSurface = Color(BrandPalette.Sand),
    error = Color(BrandPalette.ErrorLight),
    onError = Color(BrandPalette.White),
    errorContainer = Color(BrandPalette.ErrorContainerLight),
    onErrorContainer = Color(BrandPalette.OnErrorContainerLight),
    outline = Color(BrandPalette.OutlineLight),
    outlineVariant = Color(BrandPalette.OutlineVariantLight),
    scrim = Color(BrandPalette.Black),
    surfaceContainerLowest = Color(BrandPalette.White),
    surfaceContainerLow = Color(BrandPalette.SandLow),
    surfaceContainer = Color(BrandPalette.SandMid),
    surfaceContainerHigh = Color(BrandPalette.SandHigh),
    surfaceContainerHighest = Color(BrandPalette.SandHighest),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(BrandPalette.JungleLight),
    onPrimary = Color(BrandPalette.JungleDeep),
    primaryContainer = Color(BrandPalette.ForestPrimary),
    onPrimaryContainer = Color(BrandPalette.JungleMist),
    inversePrimary = Color(BrandPalette.ForestPrimary),
    secondary = Color(BrandPalette.StoneLight),
    onSecondary = Color(BrandPalette.StoneDeep),
    secondaryContainer = Color(BrandPalette.StoneShadow),
    onSecondaryContainer = Color(BrandPalette.StoneMist),
    tertiary = Color(BrandPalette.CyanAccent),
    onTertiary = Color(BrandPalette.JungleDeep),
    tertiaryContainer = Color(BrandPalette.TerracottaShadow),
    onTertiaryContainer = Color(BrandPalette.TerracottaMist),
    background = Color(BrandPalette.Night),
    onBackground = Color(BrandPalette.Paper),
    surface = Color(BrandPalette.Night),
    onSurface = Color(BrandPalette.Paper),
    surfaceVariant = Color(BrandPalette.NightVariant),
    onSurfaceVariant = Color(BrandPalette.PaperMuted),
    surfaceTint = Color(BrandPalette.ForestPrimary),
    inverseSurface = Color(BrandPalette.Paper),
    inverseOnSurface = Color(BrandPalette.Ink),
    error = Color(BrandPalette.ErrorDark),
    onError = Color(BrandPalette.OnErrorDark),
    errorContainer = Color(BrandPalette.ErrorContainerDark),
    onErrorContainer = Color(BrandPalette.OnErrorContainerDark),
    outline = Color(BrandPalette.OutlineDark),
    outlineVariant = Color(BrandPalette.NightVariant),
    scrim = Color(BrandPalette.Black),
    surfaceContainerLowest = Color(BrandPalette.SurfaceLowestDark),
    surfaceContainerLow = Color(BrandPalette.NightLow),
    surfaceContainer = Color(BrandPalette.NightMid),
    surfaceContainerHigh = Color(BrandPalette.NightHigh),
    surfaceContainerHighest = Color(BrandPalette.NightHighest),
)

/** Modo OLED independiente: negro #000000 puro y alto contraste, sin temas encima. */
private val OledColorScheme = darkColorScheme(
    primary = Color(BrandPalette.JungleLight),
    onPrimary = Color(BrandPalette.JungleDeep),
    primaryContainer = Color(BrandPalette.ForestPrimary),
    onPrimaryContainer = Color(BrandPalette.JungleMist),
    inversePrimary = Color(BrandPalette.ForestPrimary),
    secondary = Color(BrandPalette.StoneLight),
    onSecondary = Color(BrandPalette.StoneDeep),
    secondaryContainer = Color(BrandPalette.StoneShadow),
    onSecondaryContainer = Color(BrandPalette.StoneMist),
    tertiary = Color(BrandPalette.CyanAccent),
    onTertiary = Color(BrandPalette.JungleDeep),
    tertiaryContainer = Color(BrandPalette.TerracottaShadow),
    onTertiaryContainer = Color(BrandPalette.TerracottaMist),
    background = Color(BrandPalette.OledBlack),
    onBackground = Color(BrandPalette.OledPaper),
    surface = Color(BrandPalette.OledBlack),
    onSurface = Color(BrandPalette.OledPaper),
    surfaceVariant = Color(BrandPalette.NightVariant),
    onSurfaceVariant = Color(BrandPalette.PaperMuted),
    surfaceTint = Color(BrandPalette.ForestPrimary),
    inverseSurface = Color(BrandPalette.OledPaper),
    inverseOnSurface = Color(BrandPalette.Ink),
    error = Color(BrandPalette.ErrorDark),
    onError = Color(BrandPalette.OnErrorDark),
    errorContainer = Color(BrandPalette.ErrorContainerDark),
    onErrorContainer = Color(BrandPalette.OnErrorContainerDark),
    outline = Color(BrandPalette.OutlineDark),
    outlineVariant = Color(BrandPalette.NightVariant),
    scrim = Color(BrandPalette.OledBlack),
    surfaceContainerLowest = Color(BrandPalette.OledBlack),
    surfaceContainerLow = Color(BrandPalette.OledLow),
    surfaceContainer = Color(BrandPalette.OledMid),
    surfaceContainerHigh = Color(BrandPalette.OledHigh),
    surfaceContainerHighest = Color(BrandPalette.OledHighest),
)

/** Estado de apariencia resuelto, accesible por cualquier tarjeta del design system. */
val LocalResolvedTheme = staticCompositionLocalOf {
    ThemeResolver.resolve(
        mode = ThemeMode.SYSTEM,
        selectedStyle = AppThemeStyle.NEOMORPHISM,
        isSystemInDarkTheme = false,
    )
}

@Composable
fun PanamaTripTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val fallback = ThemeResolver.resolve(
        mode = if (darkTheme) ThemeMode.NIGHT else ThemeMode.LIGHT,
        selectedStyle = AppThemeStyle.NEOMORPHISM,
        isSystemInDarkTheme = darkTheme,
    )
    PanamaTripTheme(
        resolvedTheme = fallback,
        dynamicColor = dynamicColor,
        content = content,
    )
}

@Composable
fun PanamaTripTheme(
    resolvedTheme: ResolvedTheme,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        resolvedTheme.isOled -> OledColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (resolvedTheme.darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }
        resolvedTheme.darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(LocalResolvedTheme provides resolvedTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PanamaTripTypography,
            content = content,
        )
    }
}

/**
 * Superficie de tarjeta consciente de [LocalResolvedTheme]:
 * - En **OLED** (`activeStyle == null`): superficie plana y limpia de alto contraste.
 * - En **Neomorphism**: profundidad suave tonal con sombra difusa.
 * - En **Skeuomorphism**: relieve táctil opaco con gradiente superior suave y sombra elevada.
 *
 * Siempre opaca (sin blur, sin vidrio translúcido y sin `BorderStroke` gris).
 */
@Composable
fun ThemeAwareCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Dimens.cardCorner),
    baseColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolved = LocalResolvedTheme.current
    val style = resolved.activeStyle

    when (style) {
        null -> {
            Surface(
                modifier = modifier,
                shape = shape,
                color = baseColor,
                tonalElevation = 0.dp,
            ) {
                Box(content = content)
            }
        }
        AppThemeStyle.NEOMORPHISM -> {
            val topHighlight = lerp(
                baseColor,
                if (resolved.darkTheme) Color.White else Color.White,
                if (resolved.darkTheme) 0.05f else 0.45f,
            )
            val bottomTone = lerp(
                baseColor,
                if (resolved.darkTheme) Color.Black else MaterialTheme.colorScheme.primary,
                if (resolved.darkTheme) 0.14f else 0.03f,
            )
            val shadowElevation = if (resolved.darkTheme) 4.dp else 6.dp
            Box(
                modifier = modifier
                    .shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        ambientColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                        spotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                    )
                    .clip(shape)
                    .background(
                        brush = Brush.verticalGradient(listOf(topHighlight, baseColor, bottomTone)),
                    ),
                content = content,
            )
        }
        AppThemeStyle.SKEUOMORPHISM -> {
            val crown = lerp(
                baseColor,
                Color.White,
                if (resolved.darkTheme) 0.09f else 0.65f,
            )
            val bevel = lerp(
                baseColor,
                if (resolved.darkTheme) Color.Black else MaterialTheme.colorScheme.surfaceContainerHighest,
                if (resolved.darkTheme) 0.24f else 0.55f,
            )
            Box(
                modifier = modifier
                    .shadow(
                        elevation = if (resolved.darkTheme) 8.dp else 10.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.24f),
                        spotColor = Color.Black.copy(alpha = 0.32f),
                    )
                    .clip(shape)
                    .background(
                        brush = Brush.verticalGradient(listOf(crown, baseColor, bevel)),
                    ),
                content = content,
            )
        }
    }
}

/**
 * Esquema de movimiento expresivo de Panama-Trip: respuesta rápida y rebote
 * controlado. Material3 1.4.0 mantiene `MotionScheme` como API interna, así que
 * la app expone sus propios resortes y los usa en toda la UI.
 */
object PanamaMotion {

    fun <T> spatial(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.78f, stiffness = 700f)

    fun <T> bouncy(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.55f, stiffness = 600f)
}
