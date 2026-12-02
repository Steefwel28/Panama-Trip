package com.panamatrip.app.domain.search

import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.geo.GeoCalculator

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
 * Matcher puro de la pestaña Buscar: consulta libre contra nombre y
 * provincia de destinos, texto de publicaciones (con #hashtags) y autores
 * de la comunidad. Los destinos se ordenan por distancia real (Haversine).
 */
object SearchMatcher {

    const val MAX_DESTINATION_HITS = 10
    const val MAX_POST_HITS = 15
    const val MAX_AUTHOR_HITS = 8

    fun search(
        query: String,
        destinations: List<Destination>,
        posts: List<CommunityPost>,
        origin: GeoPoint,
    ): SearchResults {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return SearchResults(emptyList(), emptyList(), emptyList())

        val destinationHits = destinations.asSequence()
            .filter { destination ->
                destination.name.lowercase().contains(normalized) ||
                    destination.province.lowercase().contains(normalized)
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
                post.caption.lowercase().contains(normalized) ||
                    post.destination.name.lowercase().contains(normalized) ||
                    post.authorName.lowercase().contains(normalized)
            }
            .map(::PostHit)
            .take(MAX_POST_HITS)
            .toList()

        val authorHits = posts.asSequence()
            .map { post -> AuthorHit(post.authorName, post.authorRole, post.authorInitials) }
            .distinctBy { it.name }
            .filter { it.name.lowercase().contains(normalized) }
            .take(MAX_AUTHOR_HITS)
            .toList()

        return SearchResults(destinationHits, postHits, authorHits)
    }
}
