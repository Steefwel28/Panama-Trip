package com.panamatrip.app.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.panamatrip.app.R

private val GoogleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

private val UiGoogleFont = GoogleFont("Plus Jakarta Sans")
private val MetricGoogleFont = GoogleFont("Inter")

/**
 * Plus Jakarta Sans para títulos, encabezados y UI general: moderna,
 * limpia y con excelente legibilidad en pantallas outdoor.
 */
private val PlusJakartaFamily = FontFamily(
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Normal,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Medium,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.SemiBold,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Bold,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.ExtraBold,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Black,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Bold,
        style = FontStyle.Italic,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.ExtraBold,
        style = FontStyle.Italic,
    ),
    Font(
        googleFont = UiGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Black,
        style = FontStyle.Italic,
    ),
)

/**
 * Inter con cifras tabulares (`tnum`) para métricas en vivo del grabador,
 * distancia, elevación, ritmo y cronómetro: cada dígito conserva ancho fijo
 * y nunca baila al actualizarse.
 */
private val InterMetricFamily = FontFamily(
    Font(
        googleFont = MetricGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Normal,
    ),
    Font(
        googleFont = MetricGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Medium,
    ),
    Font(
        googleFont = MetricGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.SemiBold,
    ),
    Font(
        googleFont = MetricGoogleFont,
        fontProvider = GoogleFontProvider,
        weight = FontWeight.Bold,
    ),
)

/** Estilos numéricos compartidos por las métricas de toda la app (Inter + tnum). */
object MetricType {
    val Large = TextStyle(
        fontFamily = InterMetricFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    )
    val Medium = TextStyle(
        fontFamily = InterMetricFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum",
    )
    val Small = TextStyle(
        fontFamily = InterMetricFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
}

/** Tipografía editorial completa (los 15 roles): Plus Jakarta Sans para UI y encabezados. */
val PanamaTripTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 52.sp,
        lineHeight = 58.sp,
        letterSpacing = (-1.0).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.9).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)
