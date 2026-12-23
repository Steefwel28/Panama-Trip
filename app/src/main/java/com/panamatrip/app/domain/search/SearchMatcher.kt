package com.panamatrip.app.domain.search

import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import java.text.Normalizer

/** Resultado de búsqueda de la pestaña Buscar: destinos por cercanía. */
data class DestinationHit(
    val destination: Destination,
    val distanceMeters: Int,
)

/** Resultado de búsqueda: publicación cuyo texto o destino coincide. */
data class PostHit(val post: CommunityPost)

/** Resultado de búsqueda: autor local de la comunidad. */
data class AuthorHit(
    val name: String,
    val role: String,
    val initials: String,
)

data class SearchResults(
    val destinations: List<DestinationHit>,
    val posts: List<PostHit>,
    val authors: List<AuthorHit>,
) {
    val isEmpty: Boolean
        get() = destinations.isEmpty() && posts.isEmpty() && authors.isEmpty()
}

/**
 * Matcher puro de la pestaña Buscar: consulta libre sin sensibilidad a tildes
 * ni mayúsculas contra destinos (nombre, provincia, resumen, descripción y
 * ecosistema), publicaciones (texto, #hashtags, destino, provincia, etiqueta y
 * autor) y personas de la comunidad. Los destinos se ordenan por distancia real
 * (Haversine).
 */
object SearchMatcher {

    const val MAX_DESTINATION_HITS = 10
    const val MAX_POST_HITS = 15
    const val MAX_AUTHOR_HITS = 8

    private val combiningMarks = Regex("\\p{Mn}+")

    fun normalize(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .lowercase()

    fun search(
        query: String,
        destinations: List<Destination>,
        posts: List<CommunityPost>,
        origin: GeoPoint,
    ): SearchResults {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return SearchResults(emptyList(), emptyList(), emptyList())
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val handleQuery = normalized.removePrefix("@")

        val destinationHits = destinations.asSequence()
            .filter { destination ->
                val searchable = normalize(
                    "${destination.name} ${destination.province} ${destination.summary} " +
                        "${destination.description} ${destination.ecosystem.name}",
                )
                searchable.contains(normalized) || tokens.all { token -> searchable.contains(token) }
            }
            .map { destination ->
                DestinationHit(
                    destination = destination,
                    distanceMeters = GeoCalculator.distanceMeters(origin, destination.parking),
                )
            }
            .sortedBy { it.distanceMeters }
            .take(MAX_DESTINATION_HITS)
            .toList()

        val postHits = posts.asSequence()
            .filter { post ->
                val searchable = normalize(
                    "${post.caption} ${post.destination.name} ${post.destination.province} " +
                        "${post.authorName} ${post.authorRole} ${post.activityTag.orEmpty()}",
                )
                searchable.contains(normalized) ||
                    (handleQuery.isNotEmpty() && searchable.contains(handleQuery)) ||
                    tokens.all { token -> searchable.contains(token) }
            }
            .map(::PostHit)
            .take(MAX_POST_HITS)
            .toList()

        val authorHits = posts.asSequence()
            .map { post -> AuthorHit(post.authorName, post.authorRole, post.authorInitials) }
            .distinctBy { it.name }
            .filter { author ->
                val searchable = normalize("${author.name} ${author.role}")
                searchable.contains(normalized) ||
                    (handleQuery.isNotEmpty() && searchable.contains(handleQuery)) ||
                    tokens.all { token -> searchable.contains(token) }
            }
            .take(MAX_AUTHOR_HITS)
            .toList()

        return SearchResults(destinationHits, postHits, authorHits)
    }
}
