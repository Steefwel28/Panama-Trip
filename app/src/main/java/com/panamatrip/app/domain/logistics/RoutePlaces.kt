package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import java.text.Normalizer

/**
 * Punto seleccionable en el planificador estilo inDrive (origen, destino o parking).
 */
data class RoutePlaceOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val point: GeoPoint,
    val destinationId: String? = null,
    val isFavorite: Boolean = false,
    val isRecent: Boolean = false,
)

/**
 * Catálogo offline de puntos de salida frecuentes en Panamá y utilidades puras
 * para búsqueda, orden por cercanía y etiquetado al mover el pin en el mapa.
 */
object PanamaPlaceCatalog {

    val commonOrigins: List<RoutePlaceOption> = listOf(
        RoutePlaceOption(
            id = "hub-panama-city",
            name = "Ciudad de Panamá",
            subtitle = "Panamá · Centro",
            point = GeoPoint(8.9824, -79.5199),
        ),
        RoutePlaceOption(
            id = "hub-albrook",
            name = "Terminal de Albrook",
            subtitle = "Panamá · Transporte",
            point = GeoPoint(8.9735, -79.5515),
        ),
        RoutePlaceOption(
            id = "hub-tocumen",
            name = "Aeropuerto de Tocumen",
            subtitle = "Panamá · Este",
            point = GeoPoint(9.0714, -79.3835),
        ),
        RoutePlaceOption(
            id = "hub-la-chorrera",
            name = "La Chorrera",
            subtitle = "Panamá Oeste",
            point = GeoPoint(8.8803, -79.7833),
        ),
        RoutePlaceOption(
            id = "hub-coronado",
            name = "Coronado",
            subtitle = "Panamá Oeste · Costa",
            point = GeoPoint(8.5378, -79.8825),
        ),
        RoutePlaceOption(
            id = "hub-penonome",
            name = "Penonomé",
            subtitle = "Coclé",
            point = GeoPoint(8.5189, -80.3556),
        ),
        RoutePlaceOption(
            id = "hub-santiago",
            name = "Santiago",
            subtitle = "Veraguas",
            point = GeoPoint(8.1000, -80.9833),
        ),
        RoutePlaceOption(
            id = "hub-chitre",
            name = "Chitré",
            subtitle = "Herrera · Azuero",
            point = GeoPoint(7.9608, -80.4294),
        ),
        RoutePlaceOption(
            id = "hub-david",
            name = "David",
            subtitle = "Chiriquí",
            point = GeoPoint(8.4273, -82.4308),
        ),
        RoutePlaceOption(
            id = "hub-boquete",
            name = "Boquete",
            subtitle = "Chiriquí · Tierras Altas",
            point = GeoPoint(8.7802, -82.4414),
        ),
        RoutePlaceOption(
            id = "hub-colon",
            name = "Colón",
            subtitle = "Colón · Caribe",
            point = GeoPoint(9.3545, -79.9001),
        ),
    )

    /**
     * Filtra lugares (destinos y puntos de referencia) por texto normalizado
     * (sin tildes ni mayúsculas) y los ordena por cercanía a [referenceOrigin].
     */
    fun filterOptions(
        query: String,
        destinations: List<Destination>,
        includeHubs: Boolean,
        referenceOrigin: GeoPoint,
        favoriteIds: Set<String> = emptySet(),
        recentIds: Set<String> = emptySet(),
    ): List<RoutePlaceOption> {
        val destinationOptions = destinations.map { dest ->
            RoutePlaceOption(
                id = "dest-${dest.id}",
                name = dest.name,
                subtitle = dest.province,
                point = dest.parking,
                destinationId = dest.id,
                isFavorite = dest.id in favoriteIds,
                isRecent = dest.id in recentIds,
            )
        }
        val pool = if (includeHubs) {
            commonOrigins + destinationOptions
        } else {
            destinationOptions
        }
        val normalizedQuery = normalize(query)
        val filtered = if (normalizedQuery.isEmpty()) {
            pool
        } else {
            pool.filter { option ->
                normalize(option.name).contains(normalizedQuery) ||
                    normalize(option.subtitle).contains(normalizedQuery)
            }
        }
        return filtered.sortedWith(
            compareByDescending<RoutePlaceOption> { it.isFavorite }
                .thenByDescending { it.isRecent }
                .thenBy { GeoCalculator.distanceMeters(referenceOrigin, it.point) },
        )
    }

    /**
     * Resuelve una etiqueta legible cercana para un pin elegido en el mapa.
     * Si hay un destino o punto conocido a menos de [NEARBY_THRESHOLD_METERS],
     * devuelve su nombre; de lo contrario `null` para mostrar coordenadas limpias.
     */
    fun nearestPlaceLabel(
        point: GeoPoint,
        destinations: List<Destination>,
    ): String? {
        val candidates = destinations.map { it.name to it.parking } +
            commonOrigins.map { it.name to it.point }
        val closest = candidates.minByOrNull { (_, candidate) ->
            GeoCalculator.distanceMeters(point, candidate)
        } ?: return null
        val distance = GeoCalculator.distanceMeters(point, closest.second)
        return closest.first.takeIf { distance <= NEARBY_THRESHOLD_METERS }
    }

    /** Encuentra el destino más cercano a un punto elegido en el mapa. */
    fun nearestDestination(
        point: GeoPoint,
        destinations: List<Destination>,
    ): Destination? = destinations.minByOrNull { dest ->
        GeoCalculator.distanceMeters(point, dest.parking)
    }

    private fun normalize(raw: String): String =
        Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
            .replace(DIACRITICS_REGEX, "")

    private const val NEARBY_THRESHOLD_METERS = 3_500
    private val DIACRITICS_REGEX = Regex("\\p{Mn}+")
}
