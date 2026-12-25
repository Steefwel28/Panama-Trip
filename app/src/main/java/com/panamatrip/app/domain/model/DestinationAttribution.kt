package com.panamatrip.app.domain.model

/** Estado editorial/comunitario de un registro en el catálogo semilla. */
enum class SeedVerificationStatus(val wireValue: String) {
    VERIFIED("verified"),
    COMMUNITY("community"),
    PENDING("pending");

    companion object {
        fun fromWire(raw: String): SeedVerificationStatus? =
            entries.firstOrNull { it.wireValue.equals(raw.trim(), ignoreCase = true) }
    }
}

/** Entorno natural amplio usado para adaptar notas logísticas y clasificación del catálogo. */
enum class DestinationEnvironment(val wireValue: String) {
    MOUNTAIN_SUMMIT("mountain_summit"),
    LAKE_LAGOON("lake_lagoon"),
    RIVER_WATERFALL("river_waterfall"),
    FOREST_HIGHLAND("forest_highland"),
    COAST("coast");

    companion object {
        fun fromWire(raw: String): DestinationEnvironment? =
            entries.firstOrNull { it.wireValue.equals(raw.trim(), ignoreCase = true) }
    }
}

/** Tipo de acceso de Tramo 2, separado estrictamente del acceso vial (Tramo 1). */
enum class Leg2AccessKind(val wireValue: String) {
    /** Tramo a pie respaldado por GPX y/o telemetría validada. */
    GPX_TRAIL("gpx_trail"),

    /** Sendero de referencia sin GPX curado todavía. */
    TRAIL_REFERENCE("trail_reference"),

    /** Acceso directo de orilla (lago, laguna, río o costa) desde el parking. */
    SHORE_ACCESS("shore_access");

    companion object {
        fun fromWire(raw: String): Leg2AccessKind? =
            entries.firstOrNull { it.wireValue.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Metadatos de atribución abierta, verificación y honestidad de elevación.
 * Solo fuentes abiertas atribuibles (OpenStreetMap/Overpass ODbL, Wikimedia Commons CC).
 */
data class SeedAttribution(
    val geoSource: String,
    val geoLicense: String,
    val mediaSource: String,
    val mediaLicense: String,
    val verifiedDate: String,
    val status: SeedVerificationStatus,
    /** `true` cuando no existe DEM ni telemetría GPS/reloj validada para el destino. */
    val elevationEstimated: Boolean,
)

/** Perfil logístico adaptado por entorno natural. */
data class EnvironmentLogisticsProfile(
    val environment: DestinationEnvironment,
    val leg2AccessKind: Leg2AccessKind,
    val note: String,
    val focusKeys: List<String>,
)

fun Ecosystem.toDestinationEnvironment(): DestinationEnvironment = when (this) {
    Ecosystem.MOUNTAIN -> DestinationEnvironment.MOUNTAIN_SUMMIT
    Ecosystem.LAGOON, Ecosystem.PINE_FOREST -> DestinationEnvironment.LAKE_LAGOON
    Ecosystem.WATERFALL -> DestinationEnvironment.RIVER_WATERFALL
    Ecosystem.CLOUD_FOREST -> DestinationEnvironment.FOREST_HIGHLAND
    Ecosystem.COAST -> DestinationEnvironment.COAST
}

/**
 * Adapta las notas logísticas del Tramo 2 según el entorno real del destino:
 * - Lagos/lagunas y ríos/cascadas: acceso de orilla, sombra, kayak/baño y riesgo de crecidas.
 * - Montaña y bosque/altura: desnivel, ritmo de ascenso y ventana de regreso con luz.
 * - Costas: acceso de orilla, sombra, baño/kayak y mareas/oleaje.
 */
object EnvironmentLogisticsAdvisor {

    fun profileFor(
        environment: DestinationEnvironment,
        leg2AccessKind: Leg2AccessKind,
        elevationGainMeters: Int,
        elevationEstimated: Boolean,
    ): EnvironmentLogisticsProfile = when (environment) {
        DestinationEnvironment.LAKE_LAGOON -> EnvironmentLogisticsProfile(
            environment = environment,
            leg2AccessKind = leg2AccessKind,
            note = "Acceso de orilla desde el estacionamiento. Busca sombra natural en las horas " +
                "de mayor sol; apto para kayak ligero o baño en zonas calmas y revisa crecidas " +
                "o cambios de viento si llueve en la cuenca.",
            focusKeys = listOf("shore_access", "shade", "kayak_swim", "flood_watch"),
        )
        DestinationEnvironment.RIVER_WATERFALL -> EnvironmentLogisticsProfile(
            environment = environment,
            leg2AccessKind = leg2AccessKind,
            note = "Acceso a poza y orilla con tramos de sombra de galería y roca húmeda. " +
                "Verifica el caudal antes de entrar al baño y sal de inmediato ante lluvia río " +
                "arriba por riesgo de crecidas súbitas.",
            focusKeys = listOf("shore_access", "shade", "swim_safety", "flood_watch"),
        )
        DestinationEnvironment.MOUNTAIN_SUMMIT -> {
            val elevQualifier = if (elevationEstimated) "estimado" else "validado"
            EnvironmentLogisticsProfile(
                environment = environment,
                leg2AccessKind = leg2AccessKind,
                note = "Tramo de montaña con +${elevationGainMeters} m de desnivel ($elevQualifier). " +
                    "Sal temprano para evitar calor de mediodía y fija una ventana de regreso con " +
                    "luz suficiente antes del anochecer.",
                focusKeys = listOf("elevation_gain", "return_window", "hydration"),
            )
        }
        DestinationEnvironment.FOREST_HIGHLAND -> {
            val elevQualifier = if (elevationEstimated) "estimado" else "validado"
            EnvironmentLogisticsProfile(
                environment = environment,
                leg2AccessKind = leg2AccessKind,
                note = "Bosque de altura con +${elevationGainMeters} m de desnivel ($elevQualifier) " +
                    "y sendero húmedo bajo dosel. La neblina suele cerrar a media tarde: respeta " +
                    "la ventana de regreso con visibilidad.",
                focusKeys = listOf("elevation_gain", "return_window", "mist_and_layers"),
            )
        }
        DestinationEnvironment.COAST -> EnvironmentLogisticsProfile(
            environment = environment,
            leg2AccessKind = leg2AccessKind,
            note = "Acceso de orilla costera desde el área de estacionamiento. Planifica sombra " +
                "y protección solar, confirma mareas y oleaje antes de kayak o baño y revisa " +
                "corrientes locales.",
            focusKeys = listOf("shore_access", "shade", "kayak_swim", "tide_watch"),
        )
    }
}
