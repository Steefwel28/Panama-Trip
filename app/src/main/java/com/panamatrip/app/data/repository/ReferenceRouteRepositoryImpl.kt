package com.panamatrip.app.data.repository

import com.panamatrip.app.core.database.dao.ReferenceRouteDao
import com.panamatrip.app.core.database.entity.ReferenceRouteEntity
import com.panamatrip.app.core.database.entity.ReferenceRoutePointEntity
import com.panamatrip.app.data.mapper.toDomain
import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.repository.ReferenceRoute
import com.panamatrip.app.domain.repository.ReferenceRouteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Rutas de referencia trazadas a mano. La escritura de ruta + puntos es una
 * sola transacción en el DAO; borrar la ruta arrastra sus puntos por la FK
 * CASCADE declarada en la entidad. La distancia estimada se recalcula aquí
 * con la misma haversine del dominio que usa el mapa.
 */
class ReferenceRouteRepositoryImpl(
    private val referenceRouteDao: ReferenceRouteDao,
) : ReferenceRouteRepository {

    override fun observeRoutes(destinationId: String): Flow<List<ReferenceRoute>> =
        referenceRouteDao.observeRoutesWithPoints(destinationId).map { routes ->
            routes.map { it.toDomain() }
        }

    override suspend fun save(name: String, destinationId: String, points: List<Pair<Double, Double>>) {
        // Una ruta con menos de dos puntos no dibuja nada: se ignora
        // limpiamente en la frontera de datos, sin filas vacías en Room.
        if (points.size < MINIMUM_ROUTE_POINTS) return
        val geoPoints = points.map { (latitude, longitude) -> GeoPoint(latitude, longitude) }
        referenceRouteDao.insertRouteWithPoints(
            route = ReferenceRouteEntity(
                destinationId = destinationId,
                name = name,
                distanceMeters = estimatedDistanceMeters(geoPoints),
                createdAt = System.currentTimeMillis(),
            ),
            points = geoPoints.mapIndexed { index, point ->
                ReferenceRoutePointEntity(
                    routeId = 0L,
                    sequence = index,
                    lat = point.latitude,
                    lon = point.longitude,
                )
            },
        )
    }

    override suspend fun deleteRoute(routeId: Long) {
        referenceRouteDao.deleteRoute(routeId)
    }

    /** Suma de las haversine consecutivas del trazo, en metros. */
    private fun estimatedDistanceMeters(points: List<GeoPoint>): Double =
        points.zipWithNext().sumOf { (from, to) ->
            GeoCalculator.distanceMeters(from, to).toDouble()
        }
}

private const val MINIMUM_ROUTE_POINTS = 2
