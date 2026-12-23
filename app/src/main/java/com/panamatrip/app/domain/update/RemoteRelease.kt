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
    /** Enlace directo al primer `.apk` adjunto en el release, si existe. */
    val apkUrl: String? = null,
    val isPrerelease: Boolean = false,
) {
    /** URL preferida para instalar: APK directo o página del release como respaldo. */
    val downloadUrl: String get() = apkUrl?.takeIf { it.isNotBlank() } ?: htmlUrl
}
