package com.panamatrip.app.domain.social

import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.search.SearchMatcher

/** Tipo de token semántico admitido en la descripción de una actividad. */
enum class CaptionTokenKind(val prefix: Char) {
    /** Exclusivo para cuentas/usuarios (`@usuario`). */
    MENTION('@'),

    /** Exclusivo para lugares, ecosistemas y temas (`#cerropicacho`, `#cascadas`, `#4x4`). */
    HASHTAG('#'),
}

/** Resultado estructurado del parser de menciones y hashtags en un texto. */
data class ParsedCaptionTags(
    val mentions: List<String>,
    val hashtags: List<String>,
)

/** Token activo al final del cursor/texto mientras la persona escribe. */
data class ActiveCaptionToken(
    val kind: CaptionTokenKind,
    val startIndex: Int,
    val rawQuery: String,
)

/**
 * Parser y generador puro de menciones (`@`) y hashtags (`#`) para «Guardar actividad»
 * y el feed social:
 * - `@` queda estrictamente reservado para usuarios/cuentas.
 * - `#` concentra lugares, ecosistemas y temas.
 * - Nunca produce prefijos duplicados (`@@`, `@ @`, `##`, `# #`).
 */
object CaptionTagParser {

    private val mentionRegex = Regex("""(?:^|[\s(\[.,;!?])@+([\p{L}\p{N}._-]+)""")
    private val hashtagRegex = Regex("""(?:^|[\s(\[.,;!?])#+([\p{L}\p{N}_-]+)""")
    private val trailingMentionRegex = Regex("""(?:^|[\s\n])(@+\s*@*[\p{L}\p{N}._-]*)$""")
    private val trailingHashtagRegex = Regex("""(?:^|[\s\n])(#+\s*#*[\p{L}\p{N}_-]*)$""")
    private val parentheticalRegex = Regex("""\([^)]*\)""")
    private val nonHandleCharsRegex = Regex("""[^a-z0-9._-]""")
    private val nonHashtagCharsRegex = Regex("""[^a-z0-9_-]""")

    /** Cuentas semilla/comunitarias de respaldo cuando aún no hay historial local. */
    val DEFAULT_COMMUNITY_ACCOUNTS: List<String> = listOf(
        "@panamatrip",
        "@valeriaquintero",
        "@diegoaparicio",
        "@marielacedeno",
        "@rafaelbeitia",
        "@sofialasso",
    )

    /** Hashtags temáticos y de lugares icónicos de Panamá. */
    val DEFAULT_TOPIC_HASHTAGS: List<String> = listOf(
        "#cerropicacho",
        "#lasilampa",
        "#lagunadesancarlos",
        "#rios",
        "#cascadas",
        "#4x4",
    )

    /**
     * Términos de lugares/ecosistemas/temas que nunca deben sugerirse bajo `@`.
     * Mantiene la separación estricta: `@` solo para cuentas/usuarios.
     */
    private val nonAccountSlugGuard: Set<String> = setOf(
        "cerropicacho",
        "lasilampa",
        "lagunadesancarlos",
        "cascadaelsalto",
        "cerroazul",
        "elvalledeanton",
        "playavenao",
        "bahiadeportobelo",
        "bahiaportobelo",
        "lospicachosdeola",
        "layeguada",
        "riolagarto",
        "calobre",
        "senderismo",
        "rios",
        "cascadas",
        "lagos",
        "lagunas",
        "bosque",
        "montana",
        "costas",
        "4x4",
    )

    /** Normaliza una cuenta a un único `@handle` sin espacios ni prefijos repetidos. */
    fun normalizeMention(raw: String): String {
        val stripped = raw.trim().trimStart('@', '#', ' ')
        val normalized = SearchMatcher.normalize(stripped)
            .replace(Regex("""\s+"""), "")
            .replace(nonHandleCharsRegex, "")
            .trim('.', '-', '_')
        if (normalized.isEmpty()) return ""
        return "@$normalized"
    }

    /** Convierte un nombre visible o handle de persona en un `@handle` de cuenta válido. */
    fun toAccountHandle(nameOrHandle: String): String = normalizeMention(nameOrHandle)

    /** Normaliza un lugar, ecosistema o tema a un único `#hashtag` limpio. */
    fun normalizeHashtag(raw: String): String {
        val stripped = raw.trim().trimStart('#', '@', ' ')
        val normalized = SearchMatcher.normalize(stripped)
            .replace(Regex("""\s+"""), "")
            .replace(nonHashtagCharsRegex, "")
            .trim('-', '_')
        if (normalized.isEmpty()) return ""
        return "#$normalized"
    }

    /** Deriva el hashtag canónico de un destino (ej. «Laguna de San Carlos» -> `#lagunadesancarlos`). */
    fun destinationHashtag(destination: Destination): String {
        val cleanName = destination.name.replace(parentheticalRegex, "").trim()
        val fromName = normalizeHashtag(cleanName)
        if (fromName.isNotEmpty()) return fromName
        return normalizeHashtag(destination.id.replace("-", ""))
    }

    /** Hashtags de ecosistema acordes al entorno natural del destino. */
    fun ecosystemHashtags(ecosystem: Ecosystem): List<String> = when (ecosystem) {
        Ecosystem.MOUNTAIN -> listOf("#senderismo", "#cumbre", "#4x4")
        Ecosystem.CLOUD_FOREST -> listOf("#bosque", "#senderismo", "#altura")
        Ecosystem.WATERFALL -> listOf("#rios", "#cascadas", "#4x4")
        Ecosystem.LAGOON -> listOf("#lagunas", "#rios", "#kayak")
        Ecosystem.PINE_FOREST -> listOf("#bosque", "#lagunas", "#senderismo")
        Ecosystem.COAST -> listOf("#costas", "#playa", "#bano")
    }

    /**
     * Extrae menciones (`@cuenta`) y hashtags (`#tema`) válidos de un texto.
     * Ignora direcciones de correo electrónico y colapsa prefijos repetidos (`@@`, `##`).
     */
    fun parse(text: String): ParsedCaptionTags {
        val mentions = linkedMapOf<String, String>()
        mentionRegex.findAll(text).forEach { match ->
            val rawHandle = match.groupValues[1]
            val normalized = normalizeMention(rawHandle)
            val slug = normalized.removePrefix("@")
            if (slug.isNotEmpty() && slug !in nonAccountSlugGuard) {
                mentions.putIfAbsent(slug, normalized)
            }
        }

        val hashtags = linkedMapOf<String, String>()
        hashtagRegex.findAll(text).forEach { match ->
            val rawTag = match.groupValues[1]
            val key = SearchMatcher.normalize(rawTag)
            if (key.isNotEmpty()) {
                hashtags.putIfAbsent(key, "#$rawTag")
            }
        }

        return ParsedCaptionTags(
            mentions = mentions.values.toList(),
            hashtags = hashtags.values.toList(),
        )
    }

    /** Detecta si la persona está escribiendo activamente una mención `@` o un hashtag `#`. */
    fun detectActiveToken(text: String): ActiveCaptionToken? {
        trailingMentionRegex.find(text)?.let { match ->
            val tokenGroup = match.groups[1] ?: return@let
            val query = tokenGroup.value.trimStart('@', ' ')
            return ActiveCaptionToken(
                kind = CaptionTokenKind.MENTION,
                startIndex = tokenGroup.range.first,
                rawQuery = SearchMatcher.normalize(query),
            )
        }
        trailingHashtagRegex.find(text)?.let { match ->
            val tokenGroup = match.groups[1] ?: return@let
            val query = tokenGroup.value.trimStart('#', ' ')
            return ActiveCaptionToken(
                kind = CaptionTokenKind.HASHTAG,
                startIndex = tokenGroup.range.first,
                rawQuery = SearchMatcher.normalize(query),
            )
        }
        return null
    }

    /**
     * Inserta o completa una mención `@` o hashtag `#` al final de la descripción,
     * reemplazando cualquier token activo parcial o prefijo repetido (`@@`, `@ @`, `##`)
     * para garantizar que jamás quede un prefijo duplicado.
     */
    fun insertToken(
        currentText: String,
        rawToken: String,
        kind: CaptionTokenKind,
        maxLength: Int = Int.MAX_VALUE,
    ): String {
        val normalized = when (kind) {
            CaptionTokenKind.MENTION -> normalizeMention(rawToken)
            CaptionTokenKind.HASHTAG -> normalizeHashtag(rawToken)
        }
        if (normalized.isEmpty()) return currentText.take(maxLength)

        val active = detectActiveToken(currentText)
        val updated = when {
            active != null && active.kind == kind -> {
                currentText.substring(0, active.startIndex) + "$normalized "
            }
            currentText.isEmpty() || currentText.endsWith(' ') || currentText.endsWith('\n') -> {
                "$currentText$normalized "
            }
            else -> {
                "$currentText $normalized "
            }
        }
        return updated.take(maxLength)
    }

    /**
     * Sugiere únicamente cuentas/usuarios (`@usuario`), excluyendo lugares, ecosistemas
     * y temas. Filtra dinámicamente si el usuario está escribiendo `@...`.
     */
    fun buildMentionSuggestions(
        captionText: String,
        knownAccounts: List<String> = emptyList(),
        limit: Int = 5,
    ): List<String> {
        val candidates = buildList {
            knownAccounts.forEach { raw ->
                val handle = normalizeMention(raw)
                val slug = handle.removePrefix("@")
                if (slug.isNotEmpty() && slug !in nonAccountSlugGuard) {
                    add(handle)
                }
            }
            DEFAULT_COMMUNITY_ACCOUNTS.forEach { account ->
                val handle = normalizeMention(account)
                if (handle.isNotEmpty()) add(handle)
            }
        }.distinct()

        val active = detectActiveToken(captionText)
        if (active?.kind == CaptionTokenKind.MENTION && active.rawQuery.isNotEmpty()) {
            val filtered = candidates.filter { candidate ->
                candidate.removePrefix("@").contains(active.rawQuery, ignoreCase = true)
            }
            if (filtered.isNotEmpty()) return filtered.take(limit)
        }
        return candidates.take(limit)
    }

    /**
     * Sugiere hashtags (`#`) de lugares, ecosistemas y temas (sin duplicados y sin `@`).
     * Prioriza el destino seleccionado y su ecosistema, seguido de los temas clave.
     */
    fun buildHashtagSuggestions(
        captionText: String,
        selectedDestination: Destination?,
        limit: Int = 6,
    ): List<String> {
        val candidates = buildList {
            selectedDestination?.let { destination ->
                val placeTag = destinationHashtag(destination)
                if (placeTag.isNotEmpty()) add(placeTag)
                addAll(ecosystemHashtags(destination.ecosystem))
            }
            addAll(DEFAULT_TOPIC_HASHTAGS)
        }.map(::normalizeHashtag)
            .filter { it.isNotEmpty() }
            .distinct()

        val active = detectActiveToken(captionText)
        if (active?.kind == CaptionTokenKind.HASHTAG && active.rawQuery.isNotEmpty()) {
            val filtered = candidates.filter { candidate ->
                candidate.removePrefix("#").contains(active.rawQuery, ignoreCase = true)
            }
            if (filtered.isNotEmpty()) return filtered.take(limit)
        }
        return candidates.take(limit)
    }
}
