package com.panamatrip.app.domain.update

/**
 * Comparación de versiones semánticas (`v0.12.1-alpha`, `0.12.2-alpha`,
 * `0.12.3-alpha`, `1.0.0`…): limpia prefijo `v`/`V`, compara segmentos
 * numéricos y, a igualdad, ordena pre-releases y prioriza la estable.
 */
object VersionComparator {

    fun isNewer(candidate: String, current: String): Boolean =
        normalize(candidate) > normalize(current)

    fun normalize(raw: String): Version = raw
        .trim()
        .removePrefix("v")
        .removePrefix("V")
        .let { text ->
            val withoutBuild = text.substringBefore('+')
            val (core, suffix) = withoutBuild.split('-', limit = 2).let { parts ->
                parts.first() to parts.drop(1).firstOrNull()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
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
                preReleaseLabel = suffix,
            )
        }

    data class Version(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: Boolean,
        val preReleaseLabel: String? = null,
    ) : Comparable<Version> {
        override fun compareTo(other: Version): Int {
            val coreDiff = compareValuesBy(
                this,
                other,
                { it.major },
                { it.minor },
                { it.patch },
                // Estable > pre-release: 1.0.0 > 1.0.0-alpha.
                { !it.preRelease },
            )
            if (coreDiff != 0 || !preRelease || !other.preRelease) return coreDiff
            return comparePreRelease(preReleaseLabel.orEmpty(), other.preReleaseLabel.orEmpty())
        }

        private fun comparePreRelease(a: String, b: String): Int {
            if (a == b) return 0
            val aParts = a.split('.')
            val bParts = b.split('.')
            val max = maxOf(aParts.size, bParts.size)
            for (i in 0 until max) {
                val left = aParts.getOrNull(i) ?: return -1
                val right = bParts.getOrNull(i) ?: return 1
                val leftNum = left.toIntOrNull()
                val rightNum = right.toIntOrNull()
                val diff = when {
                    leftNum != null && rightNum != null -> leftNum.compareTo(rightNum)
                    else -> left.compareTo(right)
                }
                if (diff != 0) return diff
            }
            return 0
        }
    }
}
