package com.panamatrip.app.domain.passport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Conteo acumulado (xN) de insignias: regiones y retos desde la evidencia real. */
class BadgeCounterTest {

    private val zone: ZoneId = ZoneId.of("America/Panama")

    private fun at(hour: Int, day: Int = 1, month: Int = 1): Long =
        ZonedDateTime.of(2026, month, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `sin caminatas no hay insignias ni conteos inventados`() {
        val counts = BadgeCounter.count(hikes = emptyList(), odometerMeters = 0, zoneId = zone)
        assertTrue(counts.isEmpty())
    }

    @Test
    fun `region acumula una captura por caminata completada en ella`() {
        val hikes = listOf(
            HikeEvidence("Chiriquí", at(6), 300, at(6) + 3_600_000L),
            HikeEvidence("Chiriquí", at(7, 2), 200, at(7, 2) + 3_600_000L),
            HikeEvidence("Guna Yala", at(8), 100, at(8) + 3_600_000L),
        )

        val counts = BadgeCounter.count(hikes, odometerMeters = 5_000, zoneId = zone)

        val chiriqui = counts.first { it.badgeId == "PA-CHI" }
        assertEquals(2, chiriqui.count)
        assertEquals(at(7, 2) + 3_600_000L, chiriqui.lastEarnedEpochMillis)

        val gunaYala = counts.first { it.badgeId == "PA-GUN" }
        assertEquals(1, gunaYala.count)
    }

    @Test
    fun `provincia desconocida no genera insignia de region`() {
        val counts = BadgeCounter.count(
            hikes = listOf(HikeEvidence("Atlantis", at(6), 0, at(6))),
            odometerMeters = 0,
            zoneId = zone,
        )
        assertTrue(counts.none { it.badgeId.startsWith("PA-") })
    }

    @Test
    fun `primer paso es unico y lleva la fecha de la primera caminata`() {
        val first = HikeEvidence("Chiriquí", at(6), 0, finishedAtEpochMillis = 100L)
        val second = HikeEvidence("Coclé", at(6, 2), 0, finishedAtEpochMillis = 200L)

        val counts = BadgeCounter.count(listOf(second, first), odometerMeters = 0, zoneId = zone)

        val firstStep = counts.first { it.badgeId == PassportBadge.FIRST_STEP.name }
        assertEquals(1, firstStep.count)
        assertEquals(100L, firstStep.lastEarnedEpochMillis)
    }

    @Test
    fun `amaneceres cuentan por caminata iniciada entre 4 y 7`() {
        val hikes = listOf(
            HikeEvidence("Chiriquí", at(5), 0, finishedAtEpochMillis = 10L),
            HikeEvidence("Coclé", at(6, 2), 0, finishedAtEpochMillis = 20L),
            HikeEvidence("Colón", at(8, 3), 0, finishedAtEpochMillis = 30L),
        )

        val counts = BadgeCounter.count(hikes, odometerMeters = 0, zoneId = zone)

        val dawn = counts.first { it.badgeId == PassportBadge.CAZADOR_DE_AMANECERES.name }
        assertEquals(2, dawn.count)
        assertEquals(20L, dawn.lastEarnedEpochMillis)
    }

    @Test
    fun `bajareque cuenta por caminata en temporada lluviosa`() {
        val rainyJune = HikeEvidence("Veraguas", at(10, month = 6), 0, finishedAtEpochMillis = 10L)
        val rainyNovember = HikeEvidence("Veraguas", at(10, 20, month = 11), 0, finishedAtEpochMillis = 20L)
        // Enero: temporada seca, no cuenta.
        val dryJanuary = HikeEvidence("Herrera", at(10, 30, month = 1), 0, finishedAtEpochMillis = 30L)

        val counts = BadgeCounter.count(
            hikes = listOf(rainyJune, dryJanuary, rainyNovember),
            odometerMeters = 0,
            zoneId = zone,
        )

        val rain = counts.first { it.badgeId == PassportBadge.A_PRUEBA_DE_BAJAREQUE.name }
        assertEquals(2, rain.count)
    }

    @Test
    fun `a puro pulmon aparece una sola vez al llegar al millon de metros`() {
        val hike = HikeEvidence("Chiriquí", at(6), 0, finishedAtEpochMillis = 42L)

        val without = BadgeCounter.count(listOf(hike), odometerMeters = 999_999, zoneId = zone)
        assertTrue(without.none { it.badgeId == PassportBadge.A_PURO_PULMON.name })

        val with = BadgeCounter.count(listOf(hike), odometerMeters = 1_000_000, zoneId = zone)
        val gold = with.first { it.badgeId == PassportBadge.A_PURO_PULMON.name }
        assertEquals(1, gold.count)
        assertEquals(42L, gold.lastEarnedEpochMillis)
    }

    @Test
    fun `dos oceanos se fecha con la caminata que completo el segundo litoral`() {
        val caribbean = HikeEvidence("Colón", at(6), 0, finishedAtEpochMillis = 100L)
        val pacific = HikeEvidence("Herrera", at(6, 5), 0, finishedAtEpochMillis = 500L)

        val chronological = BadgeCounter.count(
            hikes = listOf(pacific, caribbean),
            odometerMeters = 0,
            zoneId = zone,
        )
        val oceans = chronological.first { it.badgeId == PassportBadge.DOS_OCEANOS.name }
        assertEquals(1, oceans.count)
        assertEquals(500L, oceans.lastEarnedEpochMillis)

        val onlyPacific = BadgeCounter.count(
            hikes = listOf(HikeEvidence("Herrera", at(6), 0, at(6))),
            odometerMeters = 0,
            zoneId = zone,
        )
        assertTrue(onlyPacific.none { it.badgeId == PassportBadge.DOS_OCEANOS.name })
    }

    @Test
    fun `el conteo es idempotente con la misma evidencia`() {
        val hikes = listOf(HikeEvidence("Darién", at(6), 0, finishedAtEpochMillis = 7L))
        val first = BadgeCounter.count(hikes, odometerMeters = 100, zoneId = zone)
        val second = BadgeCounter.count(hikes, odometerMeters = 100, zoneId = zone)
        assertEquals(first, second)
    }
}
