package com.panamatrip.app.domain.update

/**
 * Release público leído del repositorio de GitHub. Solo datos: el origen
 * (`GitHubReleaseDataSource`) la llena y el repositorio la cachea.
 */
data class RemoteRelease(
    val tag: String,
    val name: String?,
    val notes: String?,
    val htmlUrl: String,
)
