package com.panamatrip.app.core.designsystem.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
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
    surfaceTint = Color.Transparent,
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

/**
 * Tokens táctiles globales derivados de [LocalResolvedTheme]:
 * - **OLED** (`activeStyle == null`): completamente plano, sin sombras ni degradados.
 * - **Neomorphism**: sombras duales suaves (brillo superior-izquierdo + sombra difusa)
 *   y bordes tenues tonales.
 * - **Skeuomorphism**: mayor profundidad, degradados contenidos y separadores marcados.
 */
@Immutable
data class ThemeStyleTokens(
    val activeStyle: AppThemeStyle?,
    val isDark: Boolean,
    val cardElevation: Dp,
    val chipElevation: Dp,
    val buttonElevation: Dp,
    val dividerThickness: Dp,
    val dividerAlpha: Float,
) {
    companion object {
        fun from(resolved: ResolvedTheme): ThemeStyleTokens = when (resolved.activeStyle) {
            null -> ThemeStyleTokens(
                activeStyle = null,
                isDark = true,
                cardElevation = 0.dp,
                chipElevation = 0.dp,
                buttonElevation = 0.dp,
                dividerThickness = 1.dp,
                dividerAlpha = 0.28f,
            )
            AppThemeStyle.NEOMORPHISM -> ThemeStyleTokens(
                activeStyle = AppThemeStyle.NEOMORPHISM,
                isDark = resolved.darkTheme,
                cardElevation = if (resolved.darkTheme) 5.dp else 7.dp,
                chipElevation = if (resolved.darkTheme) 2.dp else 3.dp,
                buttonElevation = if (resolved.darkTheme) 4.dp else 6.dp,
                dividerThickness = 1.dp,
                dividerAlpha = if (resolved.darkTheme) 0.24f else 0.30f,
            )
            AppThemeStyle.SKEUOMORPHISM -> ThemeStyleTokens(
                activeStyle = AppThemeStyle.SKEUOMORPHISM,
                isDark = resolved.darkTheme,
                cardElevation = if (resolved.darkTheme) 10.dp else 12.dp,
                chipElevation = if (resolved.darkTheme) 4.dp else 6.dp,
                buttonElevation = if (resolved.darkTheme) 8.dp else 10.dp,
                dividerThickness = 1.5.dp,
                dividerAlpha = if (resolved.darkTheme) 0.55f else 0.62f,
            )
        }
    }
}

val LocalThemeStyleTokens = staticCompositionLocalOf {
    ThemeStyleTokens.from(
        ThemeResolver.resolve(
            mode = ThemeMode.SYSTEM,
            selectedStyle = AppThemeStyle.NEOMORPHISM,
            isSystemInDarkTheme = false,
        ),
    )
}

/** Indica si el usuario activó «Quitar animaciones» en los ajustes del sistema. */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun PanamaTripTheme(
    resolvedTheme: ResolvedTheme,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    val colorScheme = when {
        resolvedTheme.isOled -> OledColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (resolvedTheme.darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }
        resolvedTheme.darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val styleTokens = ThemeStyleTokens.from(resolvedTheme)

    CompositionLocalProvider(
        LocalResolvedTheme provides resolvedTheme,
        LocalThemeStyleTokens provides styleTokens,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PanamaTripTypography,
            content = content,
        )
    }
}

/**
 * Cálculo puro de paradas de color para Neomorphism y Skeuomorphism.
 * Separado para validar contraste WCAG AA en pruebas unitarias sin lavar
 * botones o contenedores saturados (como `primary` en modo claro).
 */
internal object ThemeChromeMath {
    private const val SATURATED_LUMINANCE_THRESHOLD = 0.35f

    fun neoHighlightFactor(isDark: Boolean, baseLuminance: Float): Float = when {
        isDark -> 0.08f
        baseLuminance < SATURATED_LUMINANCE_THRESHOLD -> 0.09f
        else -> 0.55f
    }

    fun neoLowFactor(isDark: Boolean, baseLuminance: Float): Float = when {
        isDark -> 0.20f
        baseLuminance < SATURATED_LUMINANCE_THRESHOLD -> 0.14f
        else -> 0.06f
    }

    fun skeuoCrownFactor(isDark: Boolean, baseLuminance: Float): Float = when {
        isDark -> 0.12f
        baseLuminance < SATURATED_LUMINANCE_THRESHOLD -> 0.11f
        else -> 0.65f
    }

    fun skeuoBevelFactor(isDark: Boolean, baseLuminance: Float): Float = when {
        isDark -> 0.26f
        baseLuminance < SATURATED_LUMINANCE_THRESHOLD -> 0.18f
        else -> 0.55f
    }

    fun skeuoBevelUsesDarkTarget(isDark: Boolean, baseLuminance: Float): Boolean =
        isDark || baseLuminance < SATURATED_LUMINANCE_THRESHOLD
}

/**
 * Aplica la decoración táctil del tema global a cualquier superficie opaca
 * (tarjetas, chips, cápsulas o botones) respetando OLED 100 % plano y
 * preservando contraste WCAG AA sobre contenedores oscuros o saturados.
 */
@Composable
fun Modifier.themeAwareChrome(
    shape: Shape,
    baseColor: Color,
    elevation: Dp? = null,
): Modifier {
    val tokens = LocalThemeStyleTokens.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val highest = MaterialTheme.colorScheme.surfaceContainerHighest
    val baseLum = baseColor.luminance()

    return when (tokens.activeStyle) {
        null -> this
            .clip(shape)
            .background(baseColor)

        AppThemeStyle.NEOMORPHISM -> {
            // Sombras duales suaves: luz superior-izquierda + sombra inferior-derecha + borde tenue.
            val lightHighlight = lerp(
                baseColor,
                Color.White,
                ThemeChromeMath.neoHighlightFactor(tokens.isDark, baseLum),
            )
            val softLow = lerp(
                baseColor,
                if (tokens.isDark || baseLum < 0.35f) Color.Black else onSurface,
                ThemeChromeMath.neoLowFactor(tokens.isDark, baseLum),
            )
            val subtleRim = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (tokens.isDark || baseLum < 0.35f) 0.16f else 0.78f),
                    onSurface.copy(alpha = if (tokens.isDark) 0.24f else 0.12f),
                ),
            )
            val shadowDp = elevation ?: tokens.cardElevation
            this
                .shadow(
                    elevation = shadowDp,
                    shape = shape,
                    ambientColor = onSurface.copy(alpha = if (tokens.isDark) 0.24f else 0.12f),
                    spotColor = onSurface.copy(alpha = if (tokens.isDark) 0.36f else 0.18f),
                )
                .clip(shape)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(lightHighlight, baseColor, softLow),
                    ),
                )
                .drawWithContent {
                    drawContent()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        brush = subtleRim,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
        }

        AppThemeStyle.SKEUOMORPHISM -> {
            // Mayor profundidad, degradado contenido y bisel superior/inferior marcado.
            val crown = lerp(
                baseColor,
                Color.White,
                ThemeChromeMath.skeuoCrownFactor(tokens.isDark, baseLum),
            )
            val bevelTarget = if (ThemeChromeMath.skeuoBevelUsesDarkTarget(tokens.isDark, baseLum)) {
                Color.Black
            } else {
                highest
            }
            val bevel = lerp(
                baseColor,
                bevelTarget,
                ThemeChromeMath.skeuoBevelFactor(tokens.isDark, baseLum),
            )
            val bevelRim = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (tokens.isDark || baseLum < 0.35f) 0.22f else 0.88f),
                    Color.Transparent,
                    Color.Black.copy(alpha = if (tokens.isDark) 0.44f else 0.24f),
                ),
            )
            val shadowDp = elevation ?: tokens.cardElevation
            this
                .shadow(
                    elevation = shadowDp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.28f),
                    spotColor = Color.Black.copy(alpha = 0.40f),
                )
                .clip(shape)
                .background(
                    brush = Brush.verticalGradient(listOf(crown, baseColor, bevel)),
                )
                .drawWithContent {
                    drawContent()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        brush = bevelRim,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
        }
    }
}

/**
 * Superficie de tarjeta consciente de [LocalResolvedTheme]:
 * - En **OLED** (`activeStyle == null`): superficie plana y limpia de alto contraste.
 * - En **Neomorphism**: sombras duales suaves y borde tenue tonal.
 * - En **Skeuomorphism**: mayor profundidad, degradado contenido y bisel marcado.
 *
 * Siempre opaca (sin blur, sin vidrio translúcido y sin `BorderStroke` gris)
 * y propaga [LocalContentColor] coherente con [baseColor].
 */
@Composable
fun ThemeAwareCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Dimens.cardCorner),
    baseColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalThemeStyleTokens.current
    val resolvedContentColor = MaterialTheme.colorScheme.contentColorFor(baseColor)
    val clickableModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    if (tokens.activeStyle == null) {
        Surface(
            modifier = modifier.then(clickableModifier),
            shape = shape,
            color = baseColor,
            contentColor = resolvedContentColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Box(content = content)
        }
    } else {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            Box(
                modifier = modifier
                    .themeAwareChrome(shape = shape, baseColor = baseColor)
                    .then(clickableModifier),
                content = content,
            )
        }
    }
}

/**
 * Separador consciente del tema global: sutil en OLED/Neomorphism y con doble
 * relieve (sombra + brillo) marcado en Skeuomorphism.
 */
@Composable
fun ThemeAwareDivider(
    modifier: Modifier = Modifier,
) {
    val tokens = LocalThemeStyleTokens.current
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    when (tokens.activeStyle) {
        AppThemeStyle.SKEUOMORPHISM -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = if (tokens.isDark) 0.45f else 0.18f),
                                Color.White.copy(alpha = if (tokens.isDark) 0.12f else 0.70f),
                            ),
                        ),
                    ),
            )
        }
        else -> {
            HorizontalDivider(
                modifier = modifier,
                thickness = tokens.dividerThickness,
                color = outlineColor.copy(alpha = tokens.dividerAlpha),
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

    fun <T> spatial(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 700f)

    fun <T> bouncy(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.55f, stiffness = 600f)
}
