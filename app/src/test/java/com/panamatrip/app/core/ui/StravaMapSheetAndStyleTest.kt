package com.panamatrip.app.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StravaMapSheetAndStyleTest {

    @Test
    fun `fling hacia abajo expande el mapa y fling hacia arriba contrae o colapsa`() {
        val min = 120f
        val balanced = 240f
        val max = 460f

        assertEquals(
            MapSheetDetent.EXPANDED,
            StravaMapSheetState.resolveTargetDetent(250f, min, balanced, max, velocityY = 900f),
        )
        assertEquals(
            MapSheetDetent.BALANCED,
            StravaMapSheetState.resolveTargetDetent(140f, min, balanced, max, velocityY = 900f),
        )
        assertEquals(
            MapSheetDetent.COLLAPSED,
            StravaMapSheetState.resolveTargetDetent(230f, min, balanced, max, velocityY = -900f),
        )
        assertEquals(
            MapSheetDetent.BALANCED,
            StravaMapSheetState.resolveTargetDetent(420f, min, balanced, max, velocityY = -900f),
        )
    }

    @Test
    fun `sin fling asienta en la parada mas cercana`() {
        assertEquals(
            MapSheetDetent.COLLAPSED,
            StravaMapSheetState.resolveTargetDetent(130f, 120f, 240f, 460f, velocityY = 0f),
        )
        assertEquals(
            MapSheetDetent.BALANCED,
            StravaMapSheetState.resolveTargetDetent(260f, 120f, 240f, 460f, velocityY = 0f),
        )
        assertEquals(
            MapSheetDetent.EXPANDED,
            StravaMapSheetState.resolveTargetDetent(410f, 120f, 240f, 460f, velocityY = 0f),
        )
    }

    @Test
    fun `estilo satelital incluye capas hibridas de vias y etiquetas`() {
        assertTrue(ESRI_SATELLITE_STYLE_JSON.contains("World_Imagery"))
        assertTrue(ESRI_SATELLITE_STYLE_JSON.contains("World_Transportation"))
        assertTrue(ESRI_SATELLITE_STYLE_JSON.contains("World_Boundaries_and_Places"))
    }
}
