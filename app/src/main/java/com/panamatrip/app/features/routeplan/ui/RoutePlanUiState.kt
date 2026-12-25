package com.panamatrip.app.features.routeplan.ui

import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.domain.currency.AppCurrency
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.LogisticsPlan
import com.panamatrip.app.domain.logistics.ParkingApproachCriteria
import com.panamatrip.app.domain.logistics.RoadRoute
import com.panamatrip.app.domain.logistics.RoadRouteFallbackReason
import com.panamatrip.app.domain.logistics.RoutePick
import com.panamatrip.app.domain.logistics.RoutePlaceOption
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.logistics.VehicleConsumptionMultipliers
import com.panamatrip.app.domain.logistics.VehicleParkingCriteria
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.track.CuratedGpxTrack
import com.panamatrip.app.domain.track.TrailPoi

/** Hora de salida predeterminada al abrir un destino (5:30 a. m.). */
const val DEFAULT_SCHEDULE_MINUTE = 5 * 60 + 30

/** Origen elegido para el cálculo logístico. */
enum class OriginMode {
    CURRENT_LOCATION,
    CUSTOM,
}

/** Los dos tramos conmutables del planificador sobre un único mapa. */
enum class RouteLegTab {
    /** Tramo 1: origen → estacionamiento en vehículo (carretera, Sedán/SUV/4x4, Waze/Maps). */
    ROAD_TO_PARKING,

    /** Tramo 2: estacionamiento → sendero/GPX a pie con métricas reales y POIs. */
    TRAIL_FROM_PARKING,
}

/** Estilo del mapa único compartido entre Tramo 1 y Tramo 2. */
enum class RouteMapStyle {
    STREET,
    RELIEF,
    SATELLITE_HYBRID;

    fun next(): RouteMapStyle = entries[(ordinal + 1) % entries.size]

    companion object {
        /** Estilo automático por defecto según el tramo activo. */
        fun defaultFor(leg: RouteLegTab): RouteMapStyle = when (leg) {
            RouteLegTab.ROAD_TO_PARKING -> STREET
            RouteLegTab.TRAIL_FROM_PARKING -> RELIEF
        }

        /** Respeta el cambio manual del usuario durante la sesión activa. */
        fun resolve(leg: RouteLegTab, manualOverride: RouteMapStyle?): RouteMapStyle =
            manualOverride ?: defaultFor(leg)
    }
}

/** Estado del proveedor de ruteo vial real para Tramo 1. */
sealed interface RoadRouteState {
    data object Idle : RoadRouteState
    data object Loading : RoadRouteState
    data class Ready(val route: RoadRoute) : RoadRouteState
    data class OfflineFallback(val reason: RoadRouteFallbackReason) : RoadRouteState
}

/** Campo activo al abrir el selector estilo inDrive o «Elegir en el mapa». */
enum class RouteEndpointField {
    ORIGIN,
    DESTINATION,
}

/** Fila compacta del histórico de planes guardados en Room. */
data class SavedPlanUi(
    val id: String,
    val fuelType: FuelType,
    val mountainSurcharge: Boolean,
    val departureMinuteOfDay: Int,
    val totalCents: Int,
    val cashOnlyCents: Int,
    val createdAtEpochMillis: Long,
)

/**
 * Selector de destino estilo inDrive + Marketplace: dos campos apilados
 * (Origen y Destino/Parking), cercanía GPS real (Haversine), favoritos,
 * recientes, «Elegir en el mapa» y planificación en dos tramos conmutables.
 */
sealed interface RoutePlanUiState {

    data object Loading : RoutePlanUiState

    data class Content(
        val destination: Destination,
        val origin: GeoPoint,
        val originMode: OriginMode,
        val isLocatingOrigin: Boolean = false,
        val vehicle: VehicleType,
        val fuelType: FuelType,
        val surchargeEnabled: Boolean,
        val scheduleMode: ScheduleTimeMode = ScheduleTimeMode.DEPARTURE,
        val selectedMinuteOfDay: Int = DEFAULT_SCHEDULE_MINUTE,
        val cashAlertsEnabled: Boolean,
        val preferredCurrency: AppCurrency = AppCurrency.USD,
        val plan: LogisticsPlan,
        val savedPlans: List<SavedPlanUi>,
        val originLabel: String? = null,
        val effectiveParking: GeoPoint = destination.parking,
        val customParkingLabel: String? = null,
        val activeLeg: RouteLegTab = RouteLegTab.ROAD_TO_PARKING,
        val curatedTracks: List<CuratedGpxTrack> = emptyList(),
        val trailPois: List<TrailPoi> = emptyList(),
        val terrainTags: List<String> = emptyList(),
        val favoritePlaces: List<RoutePlaceOption> = emptyList(),
        val recentPlaces: List<RoutePlaceOption> = emptyList(),
        val allDestinations: List<Destination> = emptyList(),
        val consumptionMultiplier: Double = VehicleConsumptionMultipliers.DEFAULT_MULTIPLIER,
        val parkingApproach: ParkingApproachCriteria = VehicleParkingCriteria.evaluate(
            vehicle = vehicle,
            recommendedVehicle = destination.recommendedVehicle,
            communityStatus = destination.vehicleAccess[vehicle]?.status,
        ),
        val roadRouteState: RoadRouteState = RoadRouteState.Idle,
        val mapStyle: RouteMapStyle = RouteMapStyle.defaultFor(activeLeg),
        val manualMapStyleOverride: Boolean = false,
    ) : RoutePlanUiState {
        val roadPolyline: List<GeoPoint>
            get() = (roadRouteState as? RoadRouteState.Ready)?.route?.polyline.orEmpty()

        val isOfflineRoadFallback: Boolean
            get() = roadRouteState is RoadRouteState.OfflineFallback

        val isLoadingRoadRoute: Boolean
            get() = roadRouteState is RoadRouteState.Loading
    }

    data class PickDestination(
        val origin: GeoPoint,
        val originMode: OriginMode,
        val isLocatingOrigin: Boolean = false,
        val query: String,
        /** `null` = «Sin límite»: sin recorte por distancia, solo orden por cercanía. */
        val radiusKm: Int?,
        val picks: List<RoutePick>,
        val originLabel: String? = null,
        val favoritePlaces: List<RoutePlaceOption> = emptyList(),
        val recentPlaces: List<RoutePlaceOption> = emptyList(),
        val allDestinations: List<Destination> = emptyList(),
    ) : RoutePlanUiState

    data class Error(val error: UiError) : RoutePlanUiState
}
