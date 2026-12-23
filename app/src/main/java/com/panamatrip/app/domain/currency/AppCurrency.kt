package com.panamatrip.app.domain.currency

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Monedas soportadas para mostrar conversiones referenciales offline en
 * Planificar / Mi Ruta. En Panamá el dólar estadounidense (USD) y el balboa
 * panameño (PAB) tienen paridad 1:1 y son siempre la moneda base de la app.
 */
enum class AppCurrency(
    val code: String,
    val symbol: String,
    /** Unidades de esta moneda por cada 1 USD (tasa referencial offline). */
    val unitsPerUsd: Double,
    val showDecimals: Boolean = true,
) {
    USD(code = "USD", symbol = "$", unitsPerUsd = 1.0, showDecimals = true),
    EUR(code = "EUR", symbol = "€", unitsPerUsd = 0.92, showDecimals = true),
    BRL(code = "BRL", symbol = "R$", unitsPerUsd = 5.80, showDecimals = true),
    CAD(code = "CAD", symbol = "CA$", unitsPerUsd = 1.40, showDecimals = true),
    MXN(code = "MXN", symbol = "MX$", unitsPerUsd = 20.20, showDecimals = true),
    COP(code = "COP", symbol = "COP$", unitsPerUsd = 4_350.0, showDecimals = false),
    GBP(code = "GBP", symbol = "£", unitsPerUsd = 0.79, showDecimals = true);

    val isBaseCurrency: Boolean get() = this == USD

    /** Convierte centavos de USD a unidades de esta moneda. */
    fun convertUsdCents(usdCents: Int): Double = (usdCents / CENTS_PER_DOLLAR) * unitsPerUsd

    /** Formatea el monto convertido con símbolo claro, ej. `€18.40` o `COP$87,000`. */
    fun formatConvertedFromUsdCents(usdCents: Int): String {
        val amount = convertUsdCents(usdCents)
        val symbols = DecimalFormatSymbols(Locale.US)
        return if (showDecimals) {
            val formatted = DecimalFormat("#,##0.00", symbols).format(amount)
            "$symbol$formatted"
        } else {
            val rounded = amount.roundToLong()
            val formatted = DecimalFormat("#,##0", symbols).format(rounded)
            "$symbol$formatted"
        }
    }

    /** Etiqueta compacta de tasa referencial para Ajustes, ej. `1 USD ≈ €0.92`. */
    fun referenceRateLabel(): String = if (isBaseCurrency) {
        "1 USD = 1.00 PAB"
    } else if (showDecimals) {
        String.format(Locale.US, "1 USD ≈ %s%.2f", symbol, unitsPerUsd)
    } else {
        val formatted = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)).format(unitsPerUsd.roundToLong())
        "1 USD ≈ $symbol$formatted"
    }

    companion object {
        private const val CENTS_PER_DOLLAR = 100.0

        fun fromStorage(raw: String?): AppCurrency =
            raw?.let { name -> entries.firstOrNull { it.name == name || it.code == name } } ?: USD
    }
}
