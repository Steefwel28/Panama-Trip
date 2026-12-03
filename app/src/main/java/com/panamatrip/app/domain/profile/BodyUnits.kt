package com.panamatrip.app.domain.profile

import kotlin.math.roundToInt

/**
 * Unidades de biometría de la ficha de emergencia. El valor canónico vive
 * siempre en cm/kg (una sola verdad en DataStore); la unidad activa solo
 * cambia lo que el usuario ve y escribe, así alternar cm/in o kg/lb jamás
 * acumula redondeos en el dato guardado.
 */
enum class HeightUnit(val symbol: String) {
    CM("cm") {
        override fun fromCanonical(centimeters: Int): Int = centimeters
        override fun toCanonical(input: Int): Int = input
    },
    IN("in") {
        override fun fromCanonical(centimeters: Int): Int =
            (centimeters / CM_PER_INCH).roundToInt()

        override fun toCanonical(input: Int): Int =
            (input * CM_PER_INCH).roundToInt()
    },
    ;

    /**
     * Rango aceptado en esta unidad: la proyección exacta del rango
     * canónico de [IdentityValidator], para mensajes de error honestos.
     */
    val validRange: IntRange
        get() = when (this) {
            CM -> IdentityValidator.MIN_HEIGHT_CM..IdentityValidator.MAX_HEIGHT_CM
            IN -> IN_MIN..IN_MAX
        }

    /** Convierte lo escrito en esta unidad a centímetros canónicos. */
    abstract fun toCanonical(input: Int): Int

    /** Convierte el centímetro canónico al valor que se muestra. */
    abstract fun fromCanonical(centimeters: Int): Int

    private companion object {
        const val CM_PER_INCH = 2.54
        val IN_MIN = (IdentityValidator.MIN_HEIGHT_CM / CM_PER_INCH).roundToInt()
        val IN_MAX = (IdentityValidator.MAX_HEIGHT_CM / CM_PER_INCH).roundToInt()
    }
}

/** Igual contrato que [HeightUnit] para el peso (canónico en kg). */
enum class WeightUnit(val symbol: String) {
    KG("kg") {
        override fun fromCanonical(kilograms: Int): Int = kilograms
        override fun toCanonical(input: Int): Int = input
    },
    LB("lb") {
        override fun fromCanonical(kilograms: Int): Int =
            (kilograms * KG_PER_LB).roundToInt()

        override fun toCanonical(input: Int): Int =
            (input / KG_PER_LB).roundToInt()
    },
    ;

    val validRange: IntRange
        get() = when (this) {
            KG -> IdentityValidator.MIN_WEIGHT_KG..IdentityValidator.MAX_WEIGHT_KG
            LB -> LB_MIN..LB_MAX
        }

    abstract fun toCanonical(input: Int): Int

    abstract fun fromCanonical(kilograms: Int): Int

    private companion object {
        const val KG_PER_LB = 2.20462
        val LB_MIN = (IdentityValidator.MIN_WEIGHT_KG * KG_PER_LB).roundToInt()
        val LB_MAX = (IdentityValidator.MAX_WEIGHT_KG * KG_PER_LB).roundToInt()
    }
}
