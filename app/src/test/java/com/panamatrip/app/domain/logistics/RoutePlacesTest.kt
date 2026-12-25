package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePlacesTest {

    private val panamaCity = GeoPoint(8.9824, -79.5199)
    private val silampa = destination("la-silampa", "La Silampa", "Veraguas", GeoPoint(8.471275, -80.900096))
    private val portobelo = destination("portobelo", "Portobelo", "Colón", GeoPoint(9.555, -79.655))

    @Test
    fun `filtrar destinos ignora tildes y prioriza favoritos y recientes`() {
        val results = PanamaPlaceCatalog.filterOptions(
            query = "",
            destinations = listOf(silampa, portobelo),
            includeHubs = false,
            referenceOrigin = panamaCity,
            favoriteIds = setOf("la-silampa"),
        )
        assertEquals(listOf("la-silampa", "portobelo"), results.map { it.destinationId })
        assertTrue(results.first().isFavorite)

        val searchColon = PanamaPlaceCatalog.filterOptions(
            query = "colon",
            destinations = listOf(silampa, portobelo),
            includeHubs = false,
            referenceOrigin = panamaCity,
        )
        assertEquals(listOf("portobelo"), searchColon.map { it.destinationId })
    }

    @Test
    fun `origen incluye puntos frecuentes de Panama y resuelve etiqueta cercana en mapa`() {
        val origins = PanamaPlaceCatalog.filterOptions(
            query = "penonome",
            destinations = listOf(silampa),
            includeHubs = true,
            referenceOrigin = panamaCity,
        )
        assertTrue(origins.any { it.name == "Penonomé" })

        val nearAlbrook = PanamaPlaceCatalog.nearestPlaceLabel(
            point = GeoPoint(8.9740, -79.5510),
            destinations = listOf(silampa),
        )
        assertEquals("Terminal de Albrook", nearAlbrook)

        val remotePin = PanamaPlaceCatalog.nearestPlaceLabel(
            point = GeoPoint(7.5000, -81.5000),
            destinations = listOf(silampa),
        )
        assertNull(remotePin)
    }

    @Test
    fun `nearestDestination encuentra el destino mas cercano a un pin personalizado`() {
        val nearest = PanamaPlaceCatalog.nearestDestination(
            point = GeoPoint(8.4720, -80.9010),
            destinations = listOf(portobelo, silampa),
        )
        assertEquals("la-silampa", nearest?.id)
    }

    private fun destination(
        id: String,
        name: String,
        province: String,
        parking: GeoPoint,
    ): Destination = Destination(
        id = id,
        name = name,
        province = province,
        ecosystem = Ecosystem.WATERFALL,
        summary = "Resumen",
        description = "Descripción",
        accessNotes = "Notas",
        parking = parking,
        attraction = parking,
        heroImageUrl = "",
        walkDistanceMeters = 1_500,
        walkMinutes = 40,
        elevationGainMeters = 250,
        recommendedVehicle = VehicleType.FOUR_BY_FOUR,
        vehicleAccess = emptyMap(),
        averageRating = 4.8,
        reviewCount = 12,
        featuredOrder = 0,
    )
}
