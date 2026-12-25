package com.panamatrip.app.domain.social

import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.search.AuthorHit
import com.panamatrip.app.domain.search.SearchMatcher

/**
 * Reglas puras del grafo social local:
 * - Inicio: exclusivamente posts del usuario actual y de personas seguidas (orden cronológico).
 * - Lupa en reposo: descubrimiento de personas y publicaciones que aún NO sigue,
 *   respetando exclusiones/bloqueos.
 */
object SocialFeedFilter {

    fun normalizeAuthorKey(name: String): String =
        SearchMatcher.normalize(name).removePrefix("@")

    fun isBlocked(authorName: String, blockedAuthors: Set<String>): Boolean {
        if (blockedAuthors.isEmpty()) return false
        val key = normalizeAuthorKey(authorName)
        return blockedAuthors.any { normalizeAuthorKey(it) == key }
    }

    fun isFollowed(authorName: String, followedAuthors: Set<String>): Boolean {
        if (followedAuthors.isEmpty()) return false
        val key = normalizeAuthorKey(authorName)
        return followedAuthors.any { normalizeAuthorKey(it) == key }
    }

    fun isOwnPost(
        post: CommunityPost,
        currentUserName: String,
        currentUserHandle: String,
        guestAuthorName: String = "",
    ): Boolean {
        val authorKey = normalizeAuthorKey(post.authorName)
        if (authorKey.isEmpty()) return false
        val nameKey = normalizeAuthorKey(currentUserName)
        val handleKey = normalizeAuthorKey(currentUserHandle)
        val guestKey = normalizeAuthorKey(guestAuthorName)
        return (nameKey.isNotEmpty() && authorKey == nameKey) ||
            (handleKey.isNotEmpty() && authorKey == handleKey) ||
            (nameKey.isEmpty() && handleKey.isEmpty() && guestKey.isNotEmpty() && authorKey == guestKey)
    }

    /**
     * Feed de Inicio: exclusivamente publicaciones del usuario actual y de personas
     * que sigue, excluyendo bloqueados, ordenadas cronológicamente (más recientes primero).
     */
    fun filterHomeFeed(
        posts: List<CommunityPost>,
        currentUserName: String,
        currentUserHandle: String,
        followedAuthors: Set<String>,
        blockedAuthors: Set<String>,
        guestAuthorName: String = "",
    ): List<CommunityPost> {
        val blockedKeys = blockedAuthors.map(::normalizeAuthorKey).filter { it.isNotEmpty() }.toSet()
        val followedKeys = followedAuthors.map(::normalizeAuthorKey).filter { it.isNotEmpty() }.toSet()
        return posts
            .asSequence()
            .filter { post ->
                val key = normalizeAuthorKey(post.authorName)
                if (key in blockedKeys) return@filter false
                isOwnPost(post, currentUserName, currentUserHandle, guestAuthorName) || key in followedKeys
            }
            .sortedByDescending { it.createdAt }
            .toList()
    }

    /**
     * Descubrimiento en reposo (Lupa): publicaciones de personas que NO sigue,
     * excluyendo al usuario actual y a cualquier persona bloqueada/excluida.
     */
    fun discoverPosts(
        posts: List<CommunityPost>,
        currentUserName: String,
        currentUserHandle: String,
        followedAuthors: Set<String>,
        blockedAuthors: Set<String>,
        guestAuthorName: String = "",
    ): List<CommunityPost> {
        val blockedKeys = blockedAuthors.map(::normalizeAuthorKey).filter { it.isNotEmpty() }.toSet()
        val followedKeys = followedAuthors.map(::normalizeAuthorKey).filter { it.isNotEmpty() }.toSet()
        return posts
            .asSequence()
            .filter { post ->
                val key = normalizeAuthorKey(post.authorName)
                if (key in blockedKeys) return@filter false
                if (key in followedKeys) return@filter false
                !isOwnPost(post, currentUserName, currentUserHandle, guestAuthorName)
            }
            .sortedByDescending { it.createdAt }
            .toList()
    }

    /**
     * Personas sugeridas para seguir en Lupa: autores que NO sigue, ni son el usuario
     * actual ni están bloqueados.
     */
    fun discoverAuthors(
        posts: List<CommunityPost>,
        currentUserName: String,
        currentUserHandle: String,
        followedAuthors: Set<String>,
        blockedAuthors: Set<String>,
        guestAuthorName: String = "",
    ): List<AuthorHit> = discoverPosts(
        posts = posts,
        currentUserName = currentUserName,
        currentUserHandle = currentUserHandle,
        followedAuthors = followedAuthors,
        blockedAuthors = blockedAuthors,
        guestAuthorName = guestAuthorName,
    )
        .asSequence()
        .map { post -> AuthorHit(post.authorName, post.authorRole, post.authorInitials) }
        .distinctBy { normalizeAuthorKey(it.name) }
        .toList()

    /** Extrae hashtags (#etiqueta) de una publicación, preservando su forma legible. */
    fun extractHashtags(post: CommunityPost): List<String> {
        val found = linkedMapOf<String, String>()
        CaptionTagParser.parse(post.caption).hashtags.forEach { raw ->
            val key = SearchMatcher.normalize(raw)
            if (key.length > 1) found.putIfAbsent(key, raw)
        }
        post.activityTag?.trim()?.takeIf { it.isNotBlank() }?.let { tag ->
            val clean = tag.replace(Regex("\\s+"), "")
            val raw = if (clean.startsWith("#")) clean else "#$clean"
            val key = SearchMatcher.normalize(raw)
            if (key.length > 1) found.putIfAbsent(key, raw)
        }
        return found.values.toList()
    }

    /** Extrae menciones válidas de usuarios/cuentas (`@cuenta`) desde una publicación. */
    fun extractMentions(post: CommunityPost): List<String> =
        CaptionTagParser.parse(post.caption).mentions
}
