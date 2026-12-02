package com.panamatrip.app.domain.update

/**
 * Comparación de versiones de release (`v0.7.0-alpha`, `0.7.0`…): numérica
 * por segmentos y, a igualdad, la estable gana al pre-release.
 */
object VersionComparator {

    fun isNewer(candidate: String, current: String): Boolean =
        normalize(candidate) > normalize(current)

    fun normalize(raw: String): Version = raw
        .trim()
        .removePrefix("v")
        .removePrefix("V")
        .let { text ->
            val (core, suffix) = text.split('-', limit = 2).let { parts ->
                parts.first() to parts.drop(1).firstOrNull()
            }
            val numbers = core.split('.').map { segment ->
                segment.filter(Char::isDigit).toIntOrNull() ?: 0
            }.let { list ->
                List(3) { index -> list.getOrElse(index) { 0 } }
            }
            Version(
                major = numbers[0],
                minor = numbers[1],
                patch = numbers[2],
                preRelease = suffix != null,
            )
        }

    data class Version(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: Boolean,
    ) : Comparable<Version> {
        override fun compareTo(other: Version): Int = compareValuesBy(
            this,
            other,
            { it.major },
            { it.minor },
            { it.patch },
            // Estable > pre-release: 1.0.0 > 1.0.0-alpha.
            { !it.preRelease },
        )
    }
}
