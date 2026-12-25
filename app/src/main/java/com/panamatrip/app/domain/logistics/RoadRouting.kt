package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.model.GeoPoint
import java.util.Locale
import kotlin.math.roundToLong

/** Geometría y métricas viales reales devueltas por el servicio de ruteo (Tramo 1). */
data class RoadRoute(
    val polyline: List<GeoPoint>,
    val distanceMeters: Int,
    val durationMinutes: Int,
) {
    val isValid: Boolean
        get() = polyline.size >= 2 && distanceMeters > 0 && durationMinutes > 0
}

/** Motivo por el cual Tramo 1 cayó a estimación offline por línea directa. */
enum class RoadRouteFallbackReason {
    NO_NETWORK,
    TIMEOUT,
    SERVICE_ERROR,
    NO_ROUTE,
}

/** Resultado del cálculo de ruta vial por carretera. */
sealed interface RoadRouteResult {
    data class Success(val route: RoadRoute) : RoadRouteResult
    data class OfflineFallback(val reason: RoadRouteFallbackReason) : RoadRouteResult
}

/**
 * Clave de caché determinista por coordenadas redondeadas a 4 decimales (~11 m).
 * Evita peticiones duplicadas cuando el GPS oscila unos pocos metros.
 */
object RoadRouteCacheKey {
    private const val SCALE = 10_000.0

    fun of(origin: GeoPoint, destination: GeoPoint): String =
        "${round4(origin.latitude)},${round4(origin.longitude)}->" +
            "${round4(destination.latitude)},${round4(destination.longitude)}"

    private fun round4(value: Double): String {
        val rounded = (value * SCALE).roundToLong() / SCALE
        return String.format(Locale.US, "%.4f", rounded)
    }
}

/** Contrato puro de dominio para obtener ruteo vehicular real por carretera. */
interface RoadRoutingProvider {
    suspend fun route(origin: GeoPoint, destination: GeoPoint): RoadRouteResult
}
