package com.panamatrip.app.core.designsystem.theme

/**
 * Paleta de marca en ARGB puro. Separada de Compose para que pueda verificarse
 * con pruebas de unidad de contraste sin depender del runtime de Android.
 */
object BrandPalette {

    // Verde selva
    const val JungleDeep = 0xFF00210F
    const val JungleShadow = 0xFF14523A
    const val Jungle = 0xFF2C694E
    const val ForestPrimary = 0xFF1B5E3A
    const val CyanAccent = 0xFF14BECD
    const val JungleLight = 0xFF95D5B2
    const val JungleMist = 0xFFB0F1CD

    // Piedra volcánica
    const val StoneDeep = 0xFF0C1F15
    const val StoneShadow = 0xFF374B3E
    const val Stone = 0xFF4F6357
    const val StoneLight = 0xFFB5CCB9
    const val StoneMist = 0xFFD1E8D8

    // Terracota
    const val TerracottaDeep = 0xFF5B1A00
    const val TerracottaShadow = 0xFF7B2F11
    const val Terracotta = 0xFF9C4425
    const val TerracottaLight = 0xFFFFB59B
    const val TerracottaMist = 0xFFFFDBCF

    // Neutros cálidos de día
    const val Sand = 0xFFFBFDF8
    const val SandLow = 0xFFF5F8F2
    const val SandMid = 0xFFEFF2EC
    const val SandHigh = 0xFFE9EDE7
    const val SandHighest = 0xFFE4E8E2
    const val SandVariant = 0xFFDCE5DD
    const val Ink = 0xFF191C1A
    const val InkMuted = 0xFF404943
    const val OutlineLight = 0xFF707972
    const val OutlineVariantLight = 0xFFC0C9C2

    // Neutros oscuros Noche (carbón selva, distinto de OLED puro)
    const val Night = 0xFF101513
    const val NightLow = 0xFF161C19
    const val NightMid = 0xFF1C231F
    const val NightHigh = 0xFF232B26
    const val NightHighest = 0xFF2B342E
    const val NightVariant = 0xFF3A433D
    const val Paper = 0xFFE6E9E5
    const val PaperMuted = 0xFFC0C9C2
    const val OutlineDark = 0xFF8A938C

    // Neutros OLED puro (#000000) de alto contraste con escalón tonal legible sin sombras
    const val OledBlack = 0xFF000000
    const val OledLow = 0xFF121614
    const val OledMid = 0xFF171C19
    const val OledHigh = 0xFF1E2420
    const val OledHighest = 0xFF262D28
    const val OledPaper = 0xFFF2F5F2

    // Neutros puros
    const val White = 0xFFFFFFFF
    const val Black = 0xFF000000
    const val SurfaceLowestDark = 0xFF000000

    // Estados semánticos opacos (chips de vía, alertas y trazos de mapa)
    const val SuccessContainerLight = 0xFFD6E9DB
    const val OnSuccessContainerLight = 0xFF0F522B
    const val SuccessContainerDark = 0xFF193C26
    const val OnSuccessContainerDark = 0xFF9BE6B0
    const val DangerContainerLight = 0xFFF7DCD9
    const val OnDangerContainerLight = 0xFF8C1D18
    const val DangerContainerDark = 0xFF4D1F1C
    const val OnDangerContainerDark = 0xFFFFB4AB
    const val TrackStart = 0xFF2E7D32
    const val TrackEnd = 0xFFC62828

    // Error
    const val ErrorLight = 0xFFBA1A1A
    const val ErrorContainerLight = 0xFFFFDAD6
    const val OnErrorContainerLight = 0xFF410002
    const val ErrorDark = 0xFFFFB4AB
    const val OnErrorDark = 0xFF690005
    const val ErrorContainerDark = 0xFF93000A
    const val OnErrorContainerDark = 0xFFFFDAD6
}
