package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePickerTest {

    private val origin = GeoPoint(8.9824, -79.5199)

    @Test
    fun `sin busqueda muestra solo los destinos dentro del radio ordenados por distancia`() {
        val picks = RoutePicker.select(
            destinations = listOf(farDestination(), nearDestination()),
            origin = origin,
            query = "",
            radiusKm = 40,
        )

        assertEquals(listOf("near", "far"), picks.map { it.destination.id })
        assertTrue(picks.all { it.withinRadius })
        assertTrue(picks[0].distanceMeters <= picks[1].distanceMeters)
    }

    @Test
    fun `el radio minimo recorta los destinos lejanos`() {
        val picks = RoutePicker.select(
            destinations = listOf(farDestination(), nearDestination()),
            origin = origin,
            query = "",
            radiusKm = RoutePicker.MIN_RADIUS_KM,
        )

        assertEquals(listOf("near"), picks.map { it.destination.id })
    }

    @Test
    fun `la busqueda por nombre gana al radio y marca fuera de radio`() {
        val picks = RoutePicker.select(
            destinations = listOf(nearDestination(), boqueteDestination()),
            origin = origin,
            query = "boquete",
            radiusKm = RoutePicker.MIN_RADIUS_KM,
        )

        assertEquals(listOf("boquete"), picks.map { it.destination.id })
        assertFalse(picks.single().withinRadius)
    }

    @Test
    fun `la busqueda por provincia tambien coincide`() {
        val picks = RoutePicker.select(
            destinations = listOf(nearDestination(), boqueteDestination()),
            origin = origin,
            query = "chiriquí",
            radiusKm = RoutePicker.MIN_RADIUS_KM,
        )

        assertEquals(listOf("boquete"), picks.map { it.destination.id })
    }

    @Test
    fun `la busqueda en mayusculas y con espacios coincide igual`() {
        val picks = RoutePicker.select(
            destinations = listOf(boqueteDestination()),
            origin = origin,
            query = "  BOQUETE ",
            radiusKm = RoutePicker.MIN_RADIUS_KM,
        )

        assertEquals(1, picks.size)
    }

    @Test
    fun `radio sin limite muestra todos ordenados por cercania`() {
        val picks = RoutePicker.select(
            destinations = listOf(farDestination(), nearDestination(), boqueteDestination()),
            origin = origin,
            query = "",
            radiusKm = null,
        )

        assertEquals(3, picks.size)
        assertTrue(picks.all { it.withinRadius })
        assertTrue(picks[0].distanceMeters <= picks[1].distanceMeters)
        assertTrue(picks[1].distanceMeters <= picks[2].distanceMeters)
    }

    @Test
    fun `radio sin limite con busqueda sigue encontrando fuera del area`() {
        val picks = RoutePicker.select(
            destinations = listOf(boqueteDestination()),
            origin = origin,
            query = "boquete",
            radiusKm = null,
        )

        assertEquals(listOf("boquete"), picks.map { it.destination.id })
    }

    private fun nearDestination(): Destination = destination(
        id = "near",
        name = "Cerro Picacho",
        province = "Panamá Oeste",
        parking = GeoPoint(8.99, -79.52),
    )

    private fun farDestination(): Destination = destination(
        id = "far",
        name = "Laguna Bayano",
        province = "Panamá",
        parking = GeoPoint(9.3, -79.5),
    )

    private fun boqueteDestination(): Destination = destination(
        id = "boquete",
        name = "Boquete",
        province = "Chiriquí",
        parking = GeoPoint(8.78, -82.44),
    )

    private fun destination(
        id: String,
        name: String,
        province: String,
        parking: GeoPoint,
    ): Destination = Destination(
        id = id,
        name = name,
        province = province,
        ecosystem = Ecosystem.MOUNTAIN,
        summary = "Resumen",
        description = "Descripción",
        accessNotes = "4x4",
        parking = parking,
        attraction = parking,
        heroImageUrl = "",
        walkDistanceMeters = 1000,
        walkMinutes = 60,
        elevationGainMeters = 500,
        recommendedVehicle = VehicleType.FOUR_BY_FOUR,
        vehicleAccess = emptyMap(),
        averageRating = 4.0,
        reviewCount = 0,
        featuredOrder = 0,
    )
}
