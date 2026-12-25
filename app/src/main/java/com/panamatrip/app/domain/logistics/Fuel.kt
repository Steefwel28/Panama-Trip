package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.model.AccessStatus
import com.panamatrip.app.domain.model.VehicleType
import kotlin.math.roundToInt

/** Combustibles disponibles en las estaciones panameñas para este bloque. */
enum class FuelType {
    GASOLINE_91,
    GASOLINE_95,
    DIESEL,
}

/**
 * Multiplicadores de consumo configurables por categoría abierta de vehículo
 * (Sedán, SUV y 4x4). Permite ajustar el rendimiento real según carga, clima
 * o cilindrada sin amarrar la app a modelos comerciales específicos.
 */
data class VehicleConsumptionMultipliers(
    val sedan: Double = DEFAULT_MULTIPLIER,
    val suv: Double = DEFAULT_MULTIPLIER,
    val fourByFour: Double = DEFAULT_MULTIPLIER,
) {
    fun forVehicle(vehicle: VehicleType): Double = when (vehicle) {
        VehicleType.SEDAN -> clamp(sedan)
        VehicleType.SUV -> clamp(suv)
        VehicleType.FOUR_BY_FOUR -> clamp(fourByFour)
    }

    fun updated(vehicle: VehicleType, multiplier: Double): VehicleConsumptionMultipliers {
        val safe = clamp(multiplier)
        return when (vehicle) {
            VehicleType.SEDAN -> copy(sedan = safe)
            VehicleType.SUV -> copy(suv = safe)
            VehicleType.FOUR_BY_FOUR -> copy(fourByFour = safe)
        }
    }

    companion object {
        const val DEFAULT_MULTIPLIER = 1.0
        const val MIN_MULTIPLIER = 0.65
        const val MAX_MULTIPLIER = 1.60
        val PRESETS: List<Double> = listOf(0.85, 1.0, 1.15, 1.30)

        fun clamp(value: Double): Double =
            if (value.isNaN() || value.isInfinite()) {
                DEFAULT_MULTIPLIER
            } else {
                value.coerceIn(MIN_MULTIPLIER, MAX_MULTIPLIER)
            }
    }
}

/** Adecuación de una categoría abierta de vehículo para aproximarse al parking. */
enum class ParkingApproachSuitability {
    OPTIMAL,
    CAUTION,
    RESTRICTED,
}

/** Criterio de aproximación vehicular al punto de estacionamiento de un destino. */
data class ParkingApproachCriteria(
    val vehicle: VehicleType,
    val recommendedVehicle: VehicleType,
    val suitability: ParkingApproachSuitability,
    val communityStatus: AccessStatus?,
)

/**
 * Evalúa la aproximación al estacionamiento según la categoría abierta elegida
 * (Sedán, SUV o 4x4), el requisito base del destino y el semáforo comunitario.
 */
object VehicleParkingCriteria {

    private fun capabilityRank(vehicle: VehicleType): Int = when (vehicle) {
        VehicleType.SEDAN -> 1
        VehicleType.SUV -> 2
        VehicleType.FOUR_BY_FOUR -> 3
    }

    fun evaluate(
        vehicle: VehicleType,
        recommendedVehicle: VehicleType,
        communityStatus: AccessStatus? = null,
    ): ParkingApproachCriteria {
        val suitability = when (communityStatus) {
            AccessStatus.BLOCKED, AccessStatus.CLOSED -> ParkingApproachSuitability.RESTRICTED
            AccessStatus.CAUTION -> ParkingApproachSuitability.CAUTION
            AccessStatus.CLEAR -> ParkingApproachSuitability.OPTIMAL
            null -> {
                val gap = capabilityRank(recommendedVehicle) - capabilityRank(vehicle)
                when {
                    gap <= 0 -> ParkingApproachSuitability.OPTIMAL
                    gap == 1 -> ParkingApproachSuitability.CAUTION
                    else -> ParkingApproachSuitability.RESTRICTED
                }
            }
        }
        return ParkingApproachCriteria(
            vehicle = vehicle,
            recommendedVehicle = recommendedVehicle,
            suitability = suitability,
            communityStatus = communityStatus,
        )
    }
}

/**
 * Resultado del cálculo de combustible para el viaje completo. Todos los
 * importes se guardan en centavos de dólar para evitar errores de redondeo.
 */
data class FuelEstimate(
    val fuelType: FuelType,
    val vehicle: VehicleType,
    val roundTripKilometers: Double,
    val effectiveLiters: Double,
    val pricePerGallonCents: Int,
    val costCents: Int,
    val surchargeApplied: Boolean,
    val consumptionMultiplier: Double = VehicleConsumptionMultipliers.DEFAULT_MULTIPLIER,
) {
    val surchargePercent: Int
        get() = if (surchargeApplied) FuelCalculator.MOUNTAIN_SURCHARGE_PERCENT else 0

    val effectiveLitersPer100Km: Double
        get() = FuelCalculator.consumptionLitersPer100Km(vehicle, consumptionMultiplier)
}

/**
 * Motor de combustible ida y vuelta. El precio se publica por galón en
 * Panamá, pero el consumo se modela en litros cada 100 km: se convierte en un
 * único punto para que la UI nunca repita la fórmula.
 */
object FuelCalculator {

    const val MOUNTAIN_SURCHARGE_PERCENT = 15

    private const val SURCHARGE_FACTOR = 1.15
    private const val LITERS_PER_GALLON = 3.78541

    // Tarifas referenciales por galón (USD). Se muestran siempre como estimado.
    private const val GASOLINE_91_CENTS_PER_GALLON = 330
    private const val GASOLINE_95_CENTS_PER_GALLON = 355
    private const val DIESEL_CENTS_PER_GALLON = 320

    private const val SEDAN_LITERS_PER_100_KM = 7.8
    private const val SUV_LITERS_PER_100_KM = 10.6
    private const val FOUR_BY_FOUR_LITERS_PER_100_KM = 13.4

    fun pricePerGallonCents(fuelType: FuelType): Int = when (fuelType) {
        FuelType.GASOLINE_91 -> GASOLINE_91_CENTS_PER_GALLON
        FuelType.GASOLINE_95 -> GASOLINE_95_CENTS_PER_GALLON
        FuelType.DIESEL -> DIESEL_CENTS_PER_GALLON
    }

    /** Rendimiento base referencial (L/100 km) por categoría abierta de vehículo. */
    fun baseConsumptionLitersPer100Km(vehicle: VehicleType): Double = when (vehicle) {
        VehicleType.SEDAN -> SEDAN_LITERS_PER_100_KM
        VehicleType.SUV -> SUV_LITERS_PER_100_KM
        VehicleType.FOUR_BY_FOUR -> FOUR_BY_FOUR_LITERS_PER_100_KM
    }

    fun consumptionLitersPer100Km(
        vehicle: VehicleType,
        consumptionMultiplier: Double = VehicleConsumptionMultipliers.DEFAULT_MULTIPLIER,
    ): Double = baseConsumptionLitersPer100Km(vehicle) *
        VehicleConsumptionMultipliers.clamp(consumptionMultiplier)

    /**
     * Estimación referencial directa sin multiplicador manual ni recargo inline:
     * usa únicamente la distancia vial (OSRM/caché o fallback offline), el perfil
     * de vehículo y el combustible configurado.
     */
    fun estimateReference(
        oneWayRoadMeters: Int,
        vehicle: VehicleType,
        fuelType: FuelType,
    ): FuelEstimate = estimate(
        oneWayRoadMeters = oneWayRoadMeters,
        vehicle = vehicle,
        fuelType = fuelType,
        mountainSurcharge = false,
        consumptionMultiplier = VehicleConsumptionMultipliers.DEFAULT_MULTIPLIER,
    )

    /**
     * @param oneWayRoadMeters distancia vial de ida (real por carretera cuando hay
     * ruteo activo, o estimación offline por sinuosidad si no hay red).
     */
    fun estimate(
        oneWayRoadMeters: Int,
        vehicle: VehicleType,
        fuelType: FuelType,
        mountainSurcharge: Boolean = false,
        consumptionMultiplier: Double = VehicleConsumptionMultipliers.DEFAULT_MULTIPLIER,
    ): FuelEstimate {
        val safeMultiplier = VehicleConsumptionMultipliers.clamp(consumptionMultiplier)
        val roundTripMeters = oneWayRoadMeters.coerceAtLeast(0) * ROUND_TRIP_FACTOR
        val roundTripKilometers = roundTripMeters / METERS_PER_KILOMETER
        val baseLiters = roundTripKilometers / 100.0 * consumptionLitersPer100Km(vehicle, safeMultiplier)
        val factor = if (mountainSurcharge) SURCHARGE_FACTOR else 1.0
        val effectiveLiters = baseLiters * factor
        val gallons = effectiveLiters / LITERS_PER_GALLON
        val priceCents = pricePerGallonCents(fuelType)
        val costCents = (gallons * priceCents).roundToInt()

        return FuelEstimate(
            fuelType = fuelType,
            vehicle = vehicle,
            roundTripKilometers = roundTripKilometers,
            effectiveLiters = effectiveLiters,
            pricePerGallonCents = priceCents,
            costCents = costCents,
            surchargeApplied = mountainSurcharge,
            consumptionMultiplier = safeMultiplier,
        )
    }

    private const val ROUND_TRIP_FACTOR = 2
    private const val METERS_PER_KILOMETER = 1_000.0
}
