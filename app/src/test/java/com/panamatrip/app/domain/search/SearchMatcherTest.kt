package com.panamatrip.app.domain.search

import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchMatcherTest {

    private val origin = GeoPoint(8.9824, -79.5199)

    @Test
    fun `consulta vacia no devuelve nada`() {
        val results = SearchMatcher.search(
            query = "   ",
            destinations = listOf(boqueteDestination()),
            posts = listOf(post(caption = "Ruta #Boquete")),
            origin = origin,
        )

        assertTrue(results.isEmpty)
    }

    @Test
    fun `encuentra destinos por provincia y ordena por cercania`() {
        val results = SearchMatcher.search(
            query = "chiriquí",
            destinations = listOf(boqueteDestination(), anotherBoquete()),
            posts = emptyList(),
            origin = origin,
        )

        assertEquals(2, results.destinations.size)
        assertTrue(results.destinations[0].distanceMeters <= results.destinations[1].distanceMeters)
    }

    @Test
    fun `encuentra publicaciones por hashtag y por autor`() {
        val byTag = SearchMatcher.search(
            query = "#boquete",
            destinations = emptyList(),
            posts = listOf(post(caption = "Cumbre limpia #boquete")),
            origin = origin,
        )
        assertEquals(1, byTag.posts.size)

        val byAuthor = SearchMatcher.search(
            query = "ana",
            destinations = emptyList(),
            posts = listOf(post(caption = "Sin relación")),
            origin = origin,
        )
        assertEquals(listOf("Ana"), byAuthor.authors.map { it.name })
    }

    @Test
    fun `los autores salen unicos y con su rol`() {
        val results = SearchMatcher.search(
            query = "ana",
            destinations = emptyList(),
            posts = listOf(
                post(caption = "uno", createdAt = 1L),
                post(caption = "dos", createdAt = 2L),
            ),
            origin = origin,
        )

        assertEquals(1, results.authors.size)
        assertEquals("Guía local", results.authors.single().role)
    }

    @Test
    fun `encuentra destinos y provincias sin tildes incluyendo La Silampa`() {
        val silampa = destination(
            id = "la-silampa",
            name = "La Silampa (acceso largo)",
            parking = GeoPoint(8.56, -80.42),
            province = "Coclé",
        )
        val byName = SearchMatcher.search(
            query = "la silampa",
            destinations = listOf(boqueteDestination(), silampa),
            posts = emptyList(),
            origin = origin,
        )
        assertEquals(listOf("la-silampa"), byName.destinations.map { it.destination.id })

        val byProvinceNoAccent = SearchMatcher.search(
            query = "cocle",
            destinations = listOf(boqueteDestination(), silampa),
            posts = emptyList(),
            origin = origin,
        )
        assertEquals(listOf("la-silampa"), byProvinceNoAccent.destinations.map { it.destination.id })

        val byChiriquiNoAccent = SearchMatcher.search(
            query = "chiriqui",
            destinations = listOf(boqueteDestination(), silampa),
            posts = emptyList(),
            origin = origin,
        )
        assertEquals(listOf("boquete"), byChiriquiNoAccent.destinations.map { it.destination.id })
    }

    @Test
    fun `soporta filtros por Lugares Personas Hashtags y respeta bloqueados`() {
        val posts = listOf(
            post(caption = "Amanecer en #Montaña #Coclé", createdAt = 2L, authorName = "Mariela"),
            post(caption = "Vista en #Montaña", createdAt = 1L, authorName = "Oculto"),
        )
        val placesOnly = SearchMatcher.search(
            query = "boquete",
            destinations = listOf(boqueteDestination()),
            posts = posts,
            origin = origin,
            filter = SearchFilter.PLACES,
        )
        assertEquals(1, placesOnly.destinations.size)
        assertTrue(placesOnly.posts.isEmpty())
        assertTrue(placesOnly.authors.isEmpty())

        val peopleOnly = SearchMatcher.search(
            query = "mariela",
            destinations = listOf(boqueteDestination()),
            posts = posts,
            origin = origin,
            filter = SearchFilter.PEOPLE,
            blockedAuthors = setOf("Oculto"),
        )
        assertEquals(listOf("Mariela"), peopleOnly.authors.map { it.name })
        assertTrue(peopleOnly.destinations.isEmpty())
        assertTrue(peopleOnly.posts.isEmpty())

        val hashtagsNoAccent = SearchMatcher.search(
            query = "montana",
            destinations = listOf(boqueteDestination()),
            posts = posts,
            origin = origin,
            filter = SearchFilter.HASHTAGS,
            blockedAuthors = setOf("Oculto"),
        )
        assertEquals(1, hashtagsNoAccent.hashtags.size)
        assertEquals(1, hashtagsNoAccent.posts.size)
        assertEquals("Mariela", hashtagsNoAccent.posts.single().post.authorName)
    }

    private fun boqueteDestination(): Destination = destination(
        id = "boquete",
        name = "Boquete",
        parking = GeoPoint(8.78, -82.44),
    )

    private fun anotherBoquete(): Destination = destination(
        id = "boquete-2",
        name = "Volcán Barú",
        parking = GeoPoint(8.808, -82.543),
    )

    private fun destination(
        id: String,
        name: String,
        parking: GeoPoint,
        province: String = "Chiriquí",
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

    private fun post(
        caption: String,
        createdAt: Long = 0L,
        authorName: String = "Ana",
    ): CommunityPost = CommunityPost(
        id = "post-$createdAt",
        destination = boqueteDestination(),
        authorName = authorName,
        authorRole = "Guía local",
        authorInitials = "AN",
        caption = caption,
        imageUrl = "",
        visitedYear = 2026,
        visitedMonth = 1,
        vehicleUsed = VehicleType.SUV,
        walkDistanceMeters = 1200,
        walkMinutes = 35,
        activityTag = null,
        likeCount = 0,
        isLiked = false,
        commentCount = 0,
        savedCollectionIds = emptySet(),
        createdAt = createdAt,
    )
}
