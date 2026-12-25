package com.panamatrip.app.domain.search

import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.social.SocialFeedFilter
import java.text.Normalizer

/** Filtro de resultados en la pestaña Lupa / Buscar. */
enum class SearchFilter {
    ALL,
    PLACES,
    PEOPLE,
    HASHTAGS,
}

/** Resultado de búsqueda de la pestaña Buscar: destinos por cercanía. */
data class DestinationHit(
    val destination: Destination,
    val distanceMeters: Int,
)

/** Resultado de búsqueda: publicación cuyo texto, hashtag o destino coincide. */
data class PostHit(val post: CommunityPost)

/** Resultado de búsqueda: autor local de la comunidad. */
data class AuthorHit(
    val name: String,
    val role: String,
    val initials: String,
)

/** Resultado de búsqueda: etiqueta #hashtag agregada con conteo de publicaciones. */
data class HashtagHit(
    val tag: String,
    val postCount: Int,
)

data class SearchResults(
    val destinations: List<DestinationHit>,
    val posts: List<PostHit>,
    val authors: List<AuthorHit>,
    val hashtags: List<HashtagHit> = emptyList(),
) {
    val isEmpty: Boolean
        get() = destinations.isEmpty() && posts.isEmpty() && authors.isEmpty() && hashtags.isEmpty()
}

/**
 * Matcher puro de la pestaña Buscar: consulta libre sin sensibilidad a tildes
 * ni mayúsculas contra destinos (nombre, provincia, resumen, descripción y
 * ecosistema), publicaciones (texto, #hashtags, destino, provincia, etiqueta y
 * autor), personas de la comunidad y hashtags. Respeta bloqueos/exclusiones y
 * soporta filtros por Todo, Lugares, Personas y Hashtags.
 */
object SearchMatcher {

    const val MAX_DESTINATION_HITS = 10
    const val MAX_POST_HITS = 15
    const val MAX_AUTHOR_HITS = 8
    const val MAX_HASHTAG_HITS = 12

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
        filter: SearchFilter = SearchFilter.ALL,
        blockedAuthors: Set<String> = emptySet(),
    ): SearchResults {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return SearchResults(emptyList(), emptyList(), emptyList(), emptyList())
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val handleQuery = normalized.removePrefix("@")
        val hashtagQuery = normalized.removePrefix("#")

        val visiblePosts = if (blockedAuthors.isEmpty()) {
            posts
        } else {
            posts.filterNot { SocialFeedFilter.isBlocked(it.authorName, blockedAuthors) }
        }

        val includePlaces = filter == SearchFilter.ALL || filter == SearchFilter.PLACES
        val includePeople = filter == SearchFilter.ALL || filter == SearchFilter.PEOPLE
        val includeHashtags = filter == SearchFilter.ALL || filter == SearchFilter.HASHTAGS

        val destinationHits = if (!includePlaces) {
            emptyList()
        } else {
            destinations.asSequence()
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
        }

        val authorHits = if (!includePeople) {
            emptyList()
        } else {
            visiblePosts.asSequence()
                .map { post -> AuthorHit(post.authorName, post.authorRole, post.authorInitials) }
                .distinctBy { SocialFeedFilter.normalizeAuthorKey(it.name) }
                .filter { author ->
                    val searchable = normalize("${author.name} ${author.role}")
                    searchable.contains(normalized) ||
                        (handleQuery.isNotEmpty() && searchable.contains(handleQuery)) ||
                        tokens.all { token -> searchable.contains(token) }
                }
                .take(MAX_AUTHOR_HITS)
                .toList()
        }

        val hashtagHits = if (!includeHashtags || hashtagQuery.isEmpty()) {
            emptyList()
        } else {
            val counts = linkedMapOf<String, Pair<String, Int>>()
            visiblePosts.forEach { post ->
                SocialFeedFilter.extractHashtags(post).forEach { rawTag ->
                    val tagKey = normalize(rawTag).removePrefix("#")
                    if (tagKey.contains(hashtagQuery) || tokens.all { token ->
                            val cleanToken = token.removePrefix("#")
                            cleanToken.isNotEmpty() && tagKey.contains(cleanToken)
                        }
                    ) {
                        val existing = counts[tagKey]
                        if (existing == null) {
                            counts[tagKey] = rawTag to 1
                        } else {
                            counts[tagKey] = existing.first to (existing.second + 1)
                        }
                    }
                }
            }
            counts.values
                .sortedByDescending { it.second }
                .take(MAX_HASHTAG_HITS)
                .map { (tag, count) -> HashtagHit(tag = tag, postCount = count) }
        }

        val postHits = when (filter) {
            SearchFilter.PLACES,
            SearchFilter.PEOPLE,
            -> emptyList()
            SearchFilter.HASHTAGS -> {
                if (hashtagQuery.isEmpty()) {
                    emptyList()
                } else {
                    visiblePosts.asSequence()
                        .filter { post ->
                            val postTags = SocialFeedFilter.extractHashtags(post)
                                .map { normalize(it).removePrefix("#") }
                            postTags.any { tagKey ->
                                tagKey.contains(hashtagQuery) || tokens.all { token ->
                                    val cleanToken = token.removePrefix("#")
                                    cleanToken.isNotEmpty() && tagKey.contains(cleanToken)
                                }
                            }
                        }
                        .sortedByDescending { it.createdAt }
                        .map(::PostHit)
                        .take(MAX_POST_HITS)
                        .toList()
                }
            }
            SearchFilter.ALL -> {
                visiblePosts.asSequence()
                    .filter { post ->
                        val tagsText = SocialFeedFilter.extractHashtags(post).joinToString(" ")
                        val searchable = normalize(
                            "${post.caption} $tagsText ${post.destination.name} ${post.destination.province} " +
                                "${post.authorName} ${post.authorRole} ${post.activityTag.orEmpty()}",
                        )
                        searchable.contains(normalized) ||
                            (handleQuery.isNotEmpty() && searchable.contains(handleQuery)) ||
                            (hashtagQuery.isNotEmpty() && searchable.contains(hashtagQuery)) ||
                            tokens.all { token -> searchable.contains(token) }
                    }
                    .sortedByDescending { it.createdAt }
                    .map(::PostHit)
                    .take(MAX_POST_HITS)
                    .toList()
            }
        }

        return SearchResults(
            destinations = destinationHits,
            posts = postHits,
            authors = authorHits,
            hashtags = hashtagHits,
        )
    }
}
