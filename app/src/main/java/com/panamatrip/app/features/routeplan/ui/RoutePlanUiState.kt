package com.panamatrip.app.features.routeplan.ui

import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.domain.currency.AppCurrency
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.LogisticsPlan
import com.panamatrip.app.domain.logistics.RoutePick
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType

/** Hora de salida predeterminada al abrir un destino (5:30 a. m.). */
const val DEFAULT_SCHEDULE_MINUTE = 5 * 60 + 30

/** Origen elegido para el cálculo logístico. */
enum class OriginMode {
    CURRENT_LOCATION,
    CUSTOM,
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
 * Selector de destino estilo Marketplace: cercanía GPS real (Haversine),
 * buscador por nombre/provincia y radio ajustable en kilómetros. Sin
 * destino activo, esta pantalla ES «Mi Ruta».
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
    ) : RoutePlanUiState

    data class PickDestination(
        val origin: GeoPoint,
        val originMode: OriginMode,
        val isLocatingOrigin: Boolean = false,
        val query: String,
        /** `null` = «Sin límite»: sin recorte por distancia, solo orden por cercanía. */
        val radiusKm: Int?,
        val picks: List<RoutePick>,
    ) : RoutePlanUiState

    data class Error(val error: UiError) : RoutePlanUiState
}
