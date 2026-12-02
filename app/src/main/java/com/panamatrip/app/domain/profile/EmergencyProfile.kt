package com.panamatrip.app.domain.profile

/**
 * Datos sensibles del perfil local: género, biometría y grupo sanguíneo.
 * Se persisten solo en este teléfono (DataStore) y jamás se exponen al
 * feed público ni a entidades Room compartidas.
 */
data class EmergencyProfile(
    val gender: UserGender = UserGender.UNSPECIFIED,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val bloodType: BloodType? = null,
) {
    /** `true` cuando todavía no hay nada útil que mostrar en la ficha. */
    val isEmpty: Boolean
        get() = heightCm == null && weightKg == null && bloodType == null &&
            gender == UserGender.UNSPECIFIED
}

/** Género editable del perfil; «sin especificar» es el estado inicial. */
enum class UserGender {
    MALE,
    FEMALE,
    NON_BINARY,
    UNSPECIFIED,
}

/** Grupo sanguíneo cerrado: nada de texto libre en un dato crítico. */
enum class BloodType(val symbol: String) {
    A_POSITIVE("A+"),
    A_NEGATIVE("A-"),
    B_POSITIVE("B+"),
    B_NEGATIVE("B-"),
    AB_POSITIVE("AB+"),
    AB_NEGATIVE("AB-"),
    O_POSITIVE("O+"),
    O_NEGATIVE("O-"),
}

/**
 * Validaciones de identidad compartidas por onboarding y edición de perfil.
 * Un solo lugar para rangos y formato del @usuario.
 */
object IdentityValidator {
    /** Igual criterio que el onboarding: minúsculas, números, punto, guion bajo. */
    val HANDLE_REGEX = Regex("^[a-z0-9._]{3,20}$")

    const val MAX_NAME_LENGTH = 40
    const val MIN_HEIGHT_CM = 80
    const val MAX_HEIGHT_CM = 250
    const val MIN_WEIGHT_KG = 25
    const val MAX_WEIGHT_KG = 300

    fun validName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.isNotEmpty() && trimmed.length <= MAX_NAME_LENGTH
    }

    /** Acepta un @ inicial escrito a mano; nunca se persisten @@. */
    fun validHandle(rawHandle: String): Boolean =
        HANDLE_REGEX.matches(rawHandle.trim().trimStart('@').lowercase())

    /** Nulo = campo vacío permitido; el rango solo aplica con valor. */
    fun validHeightCm(heightCm: Int?): Boolean =
        heightCm == null || heightCm in MIN_HEIGHT_CM..MAX_HEIGHT_CM

    fun validWeightKg(weightKg: Int?): Boolean =
        weightKg == null || weightKg in MIN_WEIGHT_KG..MAX_WEIGHT_KG
}
