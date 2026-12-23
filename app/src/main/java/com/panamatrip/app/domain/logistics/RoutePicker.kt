package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.search.SearchMatcher

/**
 * Recomendación del selector de destino de «Mi Ruta»: destino + distancia
 * real (Haversine) al origen + marca de si cae dentro del radio elegido.
 */
data class RoutePick(
    val destination: Destination,
    val distanceMeters: Int,
    val withinRadius: Boolean,
)

/**
 * Filtro puro del picker estilo Marketplace: sin búsqueda muestra los
 * destinos dentro del radio ordenados por distancia real; con búsqueda,
 * el match de nombre o provincia gana al radio (la coincidencia se
 * muestra y se marca «fuera del radio»). `radiusKm == null` significa
 * «Sin límite»: no se recorta por distancia, solo ordena por cercanía.
 */
object RoutePicker {
    const val MIN_RADIUS_KM = 5
    const val MAX_RADIUS_KM = 150
    const val DEFAULT_RADIUS_KM = 40

    fun select(
        destinations: List<Destination>,
        origin: GeoPoint,
        query: String,
        radiusKm: Int?,
    ): List<RoutePick> {
        val radiusMeters = radiusKm
            ?.coerceIn(MIN_RADIUS_KM, MAX_RADIUS_KM)
            ?.times(1_000)
        val normalizedQuery = SearchMatcher.normalize(query)
        return destinations.asSequence()
            .map { destination ->
                val distance = GeoCalculator.distanceMeters(origin, destination.parking)
                RoutePick(
                    destination = destination,
                    distanceMeters = distance,
                    withinRadius = radiusMeters == null || distance <= radiusMeters,
                )
            }
            .filter { pick ->
                if (normalizedQuery.isEmpty()) {
                    pick.withinRadius
                } else {
                    matches(pick.destination, normalizedQuery)
                }
            }
            .sortedBy { pick -> pick.distanceMeters }
            .toList()
    }

    private fun matches(destination: Destination, normalizedQuery: String): Boolean {
        val haystack = SearchMatcher.normalize(
            "${destination.name} ${destination.province} ${destination.summary}",
        )
        return haystack.contains(normalizedQuery)
    }
}
