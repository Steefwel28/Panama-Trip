package com.panamatrip.app.domain.passport

import java.time.Instant
import java.time.ZoneId

/**
 * Conteo acumulado (xN) de cada insignia a partir de la evidencia del usuario:
 * regiones (`PA-*`) y retos de expedición. Puro e idempotente: la misma
 * evidencia produce siempre el mismo conteo, sin inventar logros.
 */
object BadgeCounter {

    fun count(
        hikes: List<HikeEvidence>,
        odometerMeters: Int,
        zoneId: ZoneId = ZoneId.of("America/Panama"),
    ): List<BadgeCount> {
        if (hikes.isEmpty()) return emptyList()
        val result = mutableListOf<BadgeCount>()

        // Regiones: una captura por caminata completada en esa provincia/comarca.
        hikes
            .groupBy { it.province?.trim()?.takeIf { name -> name.isNotEmpty() } }
            .filterKeys { it != null }
            .forEach { (province, group) ->
                val region = PassportCatalog.all.firstOrNull { it.name == province }
                if (region != null) {
                    result += BadgeCount(
                        badgeId = region.code,
                        count = group.size,
                        lastEarnedEpochMillis = group.maxOf { it.finishedAtEpochMillis },
                    )
                }
            }

        // Primer paso: único, con la fecha de la primera caminata.
        result += BadgeCount(
            badgeId = PassportBadge.FIRST_STEP.name,
            count = 1,
            lastEarnedEpochMillis = hikes.minOf { it.finishedAtEpochMillis },
        )

        // A Puro Pulmón (oro): hito único del odómetro, fechado con la última caminata.
        if (odometerMeters >= PassportEvaluator.A_PURO_PULMON_METERS) {
            result += BadgeCount(
                badgeId = PassportBadge.A_PURO_PULMON.name,
                count = 1,
                lastEarnedEpochMillis = hikes.maxOf { it.finishedAtEpochMillis },
            )
        }

        // Cazador de Amaneceres: una captura por caminata iniciada entre 4 y 7 h.
        hikes.filter { PassportEvaluator.isDawn(it.startedAtEpochMillis, zoneId) }
            .takeIf { it.isNotEmpty() }
            ?.let { dawnHikes ->
                result += BadgeCount(
                    badgeId = PassportBadge.CAZADOR_DE_AMANECERES.name,
                    count = dawnHikes.size,
                    lastEarnedEpochMillis = dawnHikes.maxOf { it.finishedAtEpochMillis },
                )
            }

        // Dos Océanos: hito único fechado con la caminata que completó el segundo litoral.
        twoOceanCompletion(hikes)?.let { completionMillis ->
            result += BadgeCount(
                badgeId = PassportBadge.DOS_OCEANOS.name,
                count = 1,
                lastEarnedEpochMillis = completionMillis,
            )
        }

        // A Prueba de Bajareque: una captura por caminata en temporada lluviosa.
        hikes.filter { PassportEvaluator.isRainySeason(it.startedAtEpochMillis, zoneId) }
            .takeIf { it.isNotEmpty() }
            ?.let { rainHikes ->
                result += BadgeCount(
                    badgeId = PassportBadge.A_PRUEBA_DE_BAJAREQUE.name,
                    count = rainHikes.size,
                    lastEarnedEpochMillis = rainHikes.maxOf { it.finishedAtEpochMillis },
                )
            }

        return result
    }

    /** Instante en que la evidencia cubre por primera vez ambos litorales; nulo si no. */
    private fun twoOceanCompletion(hikes: List<HikeEvidence>): Long? {
        val chronological = hikes.sortedBy { it.finishedAtEpochMillis }
        var hasCaribbean = false
        var hasPacific = false
        for (hike in chronological) {
            when (hike.province?.trim()) {
                in PassportEvaluator.CARIBBEAN_PROVINCES -> hasCaribbean = true
                in PassportEvaluator.PACIFIC_PROVINCES -> hasPacific = true
            }
            if (hasCaribbean && hasPacific) return hike.finishedAtEpochMillis
        }
        return null
    }
}
