package com.panamatrip.app.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Estado de verificación de una ruta de referencia dibujada a mano:
 * REFERENCE nace del trazo del usuario; GPS_VERIFIED la promociona el
 * repositorio cuando un track grabado la confirma sobre el terreno.
 */
enum class ReferenceRouteStatus { REFERENCE, GPS_VERIFIED }

/** Ruta de referencia de un destino, lista para pintarse en el mapa. */
data class ReferenceRoute(
    val id: Long,
    val name: String,
    val destinationId: String,
    val status: ReferenceRouteStatus,
    /** Pares `(latitud, longitud)` en orden de recorrido. */
    val points: List<Pair<Double, Double>>,
)

/**
 * Contrato de persistencia de rutas de referencia por destino. La
 * implementación vive en data y se cablea en `AppContainer`.
 */
interface ReferenceRouteRepository {

    fun observeRoutes(destinationId: String): Flow<List<ReferenceRoute>>

    suspend fun save(name: String, destinationId: String, points: List<Pair<Double, Double>>)

    /** Borra una ruta guardada y, por la FK CASCADE, sus puntos. */
    suspend fun deleteRoute(routeId: Long)
}
