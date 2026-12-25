package com.panamatrip.app.core.database.seed

import com.panamatrip.app.domain.model.DestinationEnvironment
import com.panamatrip.app.domain.model.EnvironmentLogisticsAdvisor
import com.panamatrip.app.domain.model.Leg2AccessKind
import com.panamatrip.app.domain.model.SeedVerificationStatus
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanamaSeedFixtureTest {

    private fun loadFixtureJson(): String {
        val candidates = listOf(
            File("src/main/assets/${PanamaSeedFixture.ASSET_PATH}"),
            File("app/src/main/assets/${PanamaSeedFixture.ASSET_PATH}"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("No se encontró ${PanamaSeedFixture.ASSET_PATH} desde ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun `fixture offline cumple validacion de fuentes licencias estados y sin NP300`() {
        val raw = loadFixtureJson()
        val records = PanamaSeedFixture.parse(raw)
        val errors = PanamaSeedFixture.validate(raw, records)

        assertTrue("Errores de validación del seed: $errors", errors.isEmpty())
        assertFalse("No debe contener referencias a NP300", raw.contains("np300", ignoreCase = true))
    }

    @Test
    fun `fixture cubre los cinco entornos y los ocho destinos ancla`() {
        val records = PanamaSeedFixture.parse(loadFixtureJson())
        val ids = records.map { it.id }.toSet()
        val environments = records.map { it.environment }.toSet()

        val requiredDestinations = setOf(
            "cerro-picacho",
            "laguna-san-carlos",
            "la-silampa",
            "cascada-el-salto",
            "cerro-azul",
            "el-valle-de-anton",
            "playa-venao",
            "bahia-portobelo",
        )
        assertTrue(ids.containsAll(requiredDestinations))
        assertEquals(DestinationEnvironment.entries.toSet(), environments)
    }

    @Test
    fun `tramo 1 y tramo 2 mantienen separacion estricta de geometria estilos y bandera de elevacion`() {
        val records = PanamaSeedFixture.parse(loadFixtureJson())

        records.forEach { rec ->
            assertEquals("${rec.id} Tramo 1 debe usar callejero", "street", rec.leg1MapStyle)
            assertEquals("${rec.id} Tramo 2 debe usar relieve", "relief", rec.leg2MapStyle)
            assertTrue("${rec.id} parking y destino deben separarse", rec.parking != rec.attraction)
            if (rec.id == "la-silampa") {
                assertEquals(Leg2AccessKind.GPX_TRAIL, rec.leg2AccessKind)
                assertTrue(rec.gpxAssets.isNotEmpty())
                assertFalse("La Silampa tiene telemetría/GPX validada", rec.attribution.elevationEstimated)
            } else {
                assertTrue(
                    "${rec.id} sin DEM/GPX validado debe marcar elevación estimada",
                    rec.attribution.elevationEstimated,
                )
            }
        }

        val statuses = records.map { it.attribution.status }.toSet()
        assertTrue(SeedVerificationStatus.VERIFIED in statuses)
        assertTrue(SeedVerificationStatus.COMMUNITY in statuses)
        assertTrue(SeedVerificationStatus.PENDING in statuses)
    }

    @Test
    fun `notas logisticas se adaptan al entorno en lagos rios montana bosque y costas`() {
        val lagoon = EnvironmentLogisticsAdvisor.profileFor(
            environment = DestinationEnvironment.LAKE_LAGOON,
            leg2AccessKind = Leg2AccessKind.SHORE_ACCESS,
            elevationGainMeters = 15,
            elevationEstimated = true,
        )
        assertTrue(lagoon.note.contains("orilla", ignoreCase = true))
        assertTrue(lagoon.note.contains("sombra", ignoreCase = true))
        assertTrue(lagoon.note.contains("kayak", ignoreCase = true))
        assertTrue(lagoon.note.contains("crecidas", ignoreCase = true))

        val river = EnvironmentLogisticsAdvisor.profileFor(
            environment = DestinationEnvironment.RIVER_WATERFALL,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            elevationGainMeters = 180,
            elevationEstimated = true,
        )
        assertTrue(river.note.contains("orilla", ignoreCase = true))
        assertTrue(river.note.contains("crecidas", ignoreCase = true))

        val mountain = EnvironmentLogisticsAdvisor.profileFor(
            environment = DestinationEnvironment.MOUNTAIN_SUMMIT,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            elevationGainMeters = 310,
            elevationEstimated = true,
        )
        assertTrue(mountain.note.contains("desnivel", ignoreCase = true))
        assertTrue(mountain.note.contains("regreso", ignoreCase = true))
        assertTrue(mountain.note.contains("estimado", ignoreCase = true))
    }
}
