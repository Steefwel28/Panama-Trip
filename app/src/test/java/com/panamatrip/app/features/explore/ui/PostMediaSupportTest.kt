package com.panamatrip.app.features.explore.ui

import com.panamatrip.app.core.database.seed.SeedCatalog
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.PostMediaItem
import com.panamatrip.app.domain.model.PostMediaType
import com.panamatrip.app.domain.model.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostMediaSupportTest {

    @Test
    fun `publicaciones semilla se reconocen y sintetizan portada tocable`() {
        assertTrue(SeedCatalog.isSeedPostId("post-picacho-amanecer"))
        assertTrue(SeedCatalog.isSeedPostId("post-salto-pozas"))
        assertTrue(SeedCatalog.isSeedPostId("post-azul-neblina"))
        assertFalse(SeedCatalog.isSeedPostId("post-usuario-uuid-123"))

        val seedPost = dummyPost(id = "post-picacho-amanecer", imageUrl = "https://example.com/picacho.jpg")
        val items = seedPost.effectiveMediaItems()

        assertEquals(1, items.size)
        assertEquals("https://example.com/picacho.jpg", items.single().uri)
        assertEquals(PostMediaType.PHOTO, items.single().type)
        // Proporción vertical 4:5 coherente con el feed (no 4:3 aplastado).
        assertEquals(0.8f, resolveMediaAspectRatio(items.single()), 0.01f)
    }

    @Test
    fun `resolveMediaAspectRatio respeta fotos verticales, panoramicas y videos sin aplastar`() {
        val portrait = PostMediaItem("1", "u", "image/jpeg", PostMediaType.PHOTO, width = 1080, height = 1440)
        val landscape = PostMediaItem("2", "u", "image/jpeg", PostMediaType.PHOTO, width = 1600, height = 1200)
        val verticalVideo = PostMediaItem("3", "u", "video/mp4", PostMediaType.VIDEO, width = 720, height = 1280)

        assertEquals(0.75f, resolveMediaAspectRatio(portrait), 0.01f)
        assertEquals(1.33f, resolveMediaAspectRatio(landscape), 0.02f)
        assertEquals(0.65f, resolveMediaAspectRatio(verticalVideo), 0.01f)
    }

    private fun dummyPost(id: String, imageUrl: String): CommunityPost = CommunityPost(
        id = id,
        destination = Destination(
            id = "cerro-picacho",
            name = "Cerro Picacho",
            province = "Panamá Oeste",
            ecosystem = Ecosystem.MOUNTAIN,
            summary = "",
            description = "",
            accessNotes = "",
            parking = GeoPoint(8.64, -79.95),
            attraction = GeoPoint(8.65, -79.96),
            heroImageUrl = imageUrl,
            walkDistanceMeters = 2300,
            walkMinutes = 65,
            elevationGainMeters = 310,
            recommendedVehicle = VehicleType.SUV,
            vehicleAccess = emptyMap(),
            averageRating = 4.8,
            reviewCount = 2,
            featuredOrder = 1,
        ),
        authorName = "Valeria Quintero",
        authorRole = SeedCatalog.CURATOR_ROLE,
        authorInitials = "VQ",
        caption = "Amanecer en el filo",
        imageUrl = imageUrl,
        visitedYear = 2026,
        visitedMonth = 12,
        vehicleUsed = VehicleType.SUV,
        walkDistanceMeters = 2300,
        walkMinutes = 65,
        activityTag = "Amanecer",
        likeCount = 10,
        isLiked = false,
        commentCount = 1,
        savedCollectionIds = emptySet(),
        createdAt = 0L,
    )
}
