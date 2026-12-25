package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType

/** Modo del reloj logístico en «Mi Ruta»: salir a cierta hora o llegar a cierta hora. */
enum class ScheduleTimeMode {
    /** El viajero fija cuándo sale y la app estima la llegada. */
    DEPARTURE,

    /** El viajero fija cuándo desea llegar y la app resta la duración vial para indicar cuándo salir. */
    ARRIVAL,
}

/** Resultado resuelto de salida y llegada dentro del ciclo de 24 horas. */
data class ResolvedSchedule(
    val departureMinuteOfDay: Int,
    val arrivalMinuteOfDay: Int,
    /** `true` si al restar la duración vial en modo llegada toca salir antes de medianoche. */
    val leavesPreviousDay: Boolean = false,
)

/** Entradas seleccionables por el viajero para recalcular el plan al instante. */
data class LogisticsInput(
    val origin: GeoPoint,
    val destination: Destination,
    val vehicle: VehicleType,
    val fuelType: FuelType,
    val mountainSurcharge: Boolean = false,
    val departureMinuteOfDay: Int,
    val month: Int,
    /** Si no es nulo, se calcula la hora de salida restando la duración vial a esta meta. */
    val targetArrivalMinuteOfDay: Int? = null,
    /** Multiplicador de consumo (1.0x por defecto; cálculo referencial directo). */
    val consumptionMultiplier: Double = VehicleConsumptionMultipliers.DEFAULT_MULTIPLIER,
    /** Geometría y métricas viales reales obtenidas por carretera; null = respaldo offline. */
    val roadRouteOverride: RoadRoute? = null,
)

/** Plan logístico completo, listo para pintar y para guardar en Room. */
data class LogisticsPlan(
    val oneWayDistanceMeters: Int,
    val oneWayRoadMeters: Int,
    val driveMinutes: Int,
    val roundTripMinutes: Int,
    val fuel: FuelEstimate,
    val tollSegments: List<TollSegment>,
    val tollRoundTripCents: Int,
    val cashOnlyRoundTripCents: Int,
    val weather: WeatherOutlook,
    val foodStops: List<FoodStopSuggestion>,
    val departureMinuteOfDay: Int,
    val arrivalMinuteOfDay: Int,
    val returnMinuteOfDay: Int,
    val leavesPreviousDay: Boolean = false,
    /** `true` si distancia, tiempo, combustible y peajes vienen de ruteo vial real. */
    val usesRealRoadRoute: Boolean = false,
) {
    val cashOnlyTollSegments: List<TollSegment> get() = tollSegments.filter { it.isCashOnly }
    val totalRoundTripCents: Int get() = fuel.costCents + tollRoundTripCents
}

/**
 * Coordina los motores del bloque: distancia, horarios dinámicos, combustible,
 * peajes, clima y paradas. No conoce Android ni Compose, así que puede probarse en JVM.
 */
object LogisticsEngine {

    private const val MINUTES_PER_DAY = 24 * 60
    private const val METERS_PER_KILOMETER = 1_000.0

    fun normalizeMinuteOfDay(minute: Int): Int =
        ((minute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY

    /** Resuelve salida y llegada según el modo elegido y los minutos de manejo estimados. */
    fun resolveSchedule(
        mode: ScheduleTimeMode,
        selectedMinuteOfDay: Int,
        driveMinutes: Int,
    ): ResolvedSchedule {
        val normalized = normalizeMinuteOfDay(selectedMinuteOfDay)
        val safeDrive = driveMinutes.coerceAtLeast(0)
        return when (mode) {
            ScheduleTimeMode.DEPARTURE -> ResolvedSchedule(
                departureMinuteOfDay = normalized,
                arrivalMinuteOfDay = normalizeMinuteOfDay(normalized + safeDrive),
                leavesPreviousDay = false,
            )
            ScheduleTimeMode.ARRIVAL -> {
                val rawDeparture = normalized - safeDrive
                ResolvedSchedule(
                    departureMinuteOfDay = normalizeMinuteOfDay(rawDeparture),
                    arrivalMinuteOfDay = normalized,
                    leavesPreviousDay = rawDeparture < 0,
                )
            }
        }
    }

    fun plan(input: LogisticsInput): LogisticsPlan {
        val oneWayDistance = GeoCalculator.distanceMeters(input.origin, input.destination.parking)
        val realRoute = input.roadRouteOverride?.takeIf { it.isValid }
        val corridor = CorridorCatalog.of(input.destination.province, input.destination.parking)
        val oneWayRoadMeters = realRoute?.distanceMeters ?: GeoCalculator.roadDistanceMeters(oneWayDistance)
        val driveMinutes = realRoute?.durationMinutes?.coerceAtLeast(1)
            ?: GeoCalculator.estimatedDriveMinutes(oneWayDistance, corridor)
        val schedule = if (input.targetArrivalMinuteOfDay != null) {
            resolveSchedule(
                mode = ScheduleTimeMode.ARRIVAL,
                selectedMinuteOfDay = input.targetArrivalMinuteOfDay,
                driveMinutes = driveMinutes,
            )
        } else {
            resolveSchedule(
                mode = ScheduleTimeMode.DEPARTURE,
                selectedMinuteOfDay = input.departureMinuteOfDay,
                driveMinutes = driveMinutes,
            )
        }

        val fuel = FuelCalculator.estimate(
            oneWayRoadMeters = oneWayRoadMeters,
            vehicle = input.vehicle,
            fuelType = input.fuelType,
            mountainSurcharge = input.mountainSurcharge,
            consumptionMultiplier = input.consumptionMultiplier,
        )
        val tollSegments = TollCatalog.segmentsFor(
            province = input.destination.province,
            parking = input.destination.parking,
            polyline = realRoute?.polyline.orEmpty(),
        )
        val weather = WeatherAdvisor.outlookFor(input.destination.ecosystem, input.month)
        val foodCorridor = FoodStopCatalog.corridorFor(input.destination.province)
        val foodStops = FoodStopAdvisor.suggest(
            departureMinuteOfDay = schedule.departureMinuteOfDay,
            driveMinutes = driveMinutes,
            walkMinutes = input.destination.walkMinutes,
            corridor = foodCorridor,
            routeKilometers = oneWayRoadMeters / METERS_PER_KILOMETER,
        )

        return LogisticsPlan(
            oneWayDistanceMeters = oneWayDistance,
            oneWayRoadMeters = oneWayRoadMeters,
            driveMinutes = driveMinutes,
            roundTripMinutes = driveMinutes * 2 + input.destination.walkMinutes,
            fuel = fuel,
            tollSegments = tollSegments,
            tollRoundTripCents = TollCatalog.roundTripCents(tollSegments),
            cashOnlyRoundTripCents = TollCatalog.cashOnlyRoundTripCents(tollSegments),
            weather = weather,
            foodStops = foodStops,
            departureMinuteOfDay = schedule.departureMinuteOfDay,
            arrivalMinuteOfDay = schedule.arrivalMinuteOfDay,
            returnMinuteOfDay = normalizeMinuteOfDay(
                schedule.departureMinuteOfDay +
                    driveMinutes * 2 +
                    input.destination.walkMinutes,
            ),
            leavesPreviousDay = schedule.leavesPreviousDay,
            usesRealRoadRoute = realRoute != null,
        )
    }

    /**
     * El recargo de montaña se sugiere cuando el destino exige 4x4 o el
     * ecosistema castiga el consumo, pero el viajero siempre puede desactivarlo.
     */
    fun suggestsMountainSurcharge(destination: Destination): Boolean =
        destination.recommendedVehicle == VehicleType.FOUR_BY_FOUR ||
            destination.ecosystem == Ecosystem.MOUNTAIN ||
            destination.ecosystem == Ecosystem.CLOUD_FOREST
}
