package com.panamatrip.app.core.database.seed

import com.panamatrip.app.domain.model.AccessStatus
import com.panamatrip.app.domain.model.DestinationEnvironment
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.Leg2AccessKind
import com.panamatrip.app.domain.model.SeedAttribution
import com.panamatrip.app.domain.model.SeedVerificationStatus
import com.panamatrip.app.domain.model.SignalLevel
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.model.toDestinationEnvironment

/**
 * Semilla editorial verificada de la v0.2. Es Kotlin puro para poder validar
 * coordenadas, colecciones, semáforos y guías en pruebas JVM sin Android.
 *
 * Las coordenadas son puntos de referencia pública del istmo; el acceso final
 * siempre se confirma con el semáforo comunitario.
 */
object SeedCatalog {

    const val CURATOR_ROLE = "Editor/Curador"

    private val seedPostIds: Set<String> by lazy { posts.map { it.id }.toSet() }
    private val destinationById: Map<String, SeedDestination> by lazy {
        destinations.associateBy { it.id }
    }

    /** Identifica las publicaciones semilla editoriales (solo lectura en el detalle). */
    fun isSeedPostId(postId: String): Boolean = postId in seedPostIds

    /** Devuelve metadatos de atribución abierta para un destino del catálogo semilla. */
    fun attributionFor(destinationId: String): SeedAttribution? =
        destinationById[destinationId]?.attribution

    /** Tipo de acceso de Tramo 2 para un destino del catálogo (GPX, sendero o acceso de orilla). */
    fun leg2AccessKindFor(destinationId: String): Leg2AccessKind =
        destinationById[destinationId]?.leg2AccessKind ?: Leg2AccessKind.TRAIL_REFERENCE

    /** Entorno amplio del destino para adaptar notas logísticas. */
    fun environmentFor(destinationId: String, fallbackEcosystem: Ecosystem): DestinationEnvironment =
        destinationById[destinationId]?.environment ?: fallbackEcosystem.toDestinationEnvironment()

    val destinations: List<SeedDestination> = listOf(
        SeedDestination(
            id = "cerro-picacho",
            name = "Cerro Picacho",
            province = "Panamá Oeste",
            ecosystem = Ecosystem.MOUNTAIN,
            summary = "Mirador de granito sobre la cordillera de Chame con vista al Pacífico.",
            description = "Un filo rocoso que se levanta entre bosque secundario y potreros. " +
                "La subida alterna sombra y tramos expuestos, ideal para arrancar temprano y " +
                "evitar el calor del mediodía. Desde la cima se ven la bahía de Chame y, en " +
                "días claros, el perfil de la cordillera hacia El Valle.",
            accessNotes = "Los últimos 3 km son de terracería con piedra suelta. El " +
                "estacionamiento es un claro junto al portón de la finca; hay espacio para " +
                "cuatro vehículos y no se debe bloquear el paso de camiones.",
            parkingLatitude = 8.6421,
            parkingLongitude = -79.9538,
            attractionLatitude = 8.6479,
            attractionLongitude = -79.9596,
            heroImageUrl = "https://picsum.photos/seed/picacho-hero/1200/1500",
            walkDistanceMeters = 2300,
            walkMinutes = 65,
            elevationGainMeters = 310,
            recommendedVehicle = VehicleType.SUV,
            featuredOrder = 1,
            environment = DestinationEnvironment.MOUNTAIN_SUMMIT,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY-SA 4.0",
                verifiedDate = "2026-12-20",
                status = SeedVerificationStatus.VERIFIED,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "laguna-san-carlos",
            name = "Laguna de San Carlos",
            province = "Panamá Oeste",
            ecosystem = Ecosystem.LAGOON,
            summary = "Espejo de agua dulce rodeado de juncos y garzas en el litoral de San Carlos.",
            description = "Humedal tranquilo de agua dulce a pocos minutos de la playa. " +
                "Al amanecer la superficie queda sin viento y se convierte en espejo. " +
                "Es un punto de avistamiento de aves playeras y garzas; conviene llevar " +
                "binoculares y calzado que se pueda mojar.",
            accessNotes = "Camino de tierra compactada en buen estado hasta el borde de la " +
                "laguna. Acceso de orilla plana con sombra de guayacanes; apto para kayak " +
                "ligero o baño temprano, vigilando crecidas o viento vespertino.",
            parkingLatitude = 8.5334,
            parkingLongitude = -80.0142,
            attractionLatitude = 8.5371,
            attractionLongitude = -80.0089,
            heroImageUrl = "https://picsum.photos/seed/laguna-carlos/1200/1500",
            walkDistanceMeters = 1100,
            walkMinutes = 25,
            elevationGainMeters = 15,
            recommendedVehicle = VehicleType.SUV,
            featuredOrder = 2,
            environment = DestinationEnvironment.LAKE_LAGOON,
            leg2AccessKind = Leg2AccessKind.SHORE_ACCESS,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY 4.0",
                verifiedDate = "2026-12-20",
                status = SeedVerificationStatus.VERIFIED,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "los-picachos-de-ola",
            name = "Los Picachos de Olá",
            province = "Coclé",
            ecosystem = Ecosystem.MOUNTAIN,
            summary = "Tres agujas de roca sobre los cafetales de Olá, la cumbre más técnica del bloque.",
            description = "La ruta trepa por cafetales y bosque de galería hasta el filo de " +
                "los tres picachos. El último tramo exige manos y buen calzado. La vista " +
                "abarca el valle de Olá y, con suerte, la silueta del volcán Barú al oeste.",
            accessNotes = "Requiere 4x4 en temporada de lluvia: hay dos pasos de quebrada y " +
                "pendiente pronunciada. El estacionamiento queda en la finca cafetalera, " +
                "junto al primer portón. Fija ventana de regreso antes del anochecer.",
            parkingLatitude = 8.4198,
            parkingLongitude = -80.6647,
            attractionLatitude = 8.4266,
            attractionLongitude = -80.6702,
            heroImageUrl = "https://picsum.photos/seed/picachos-ola/1200/1500",
            walkDistanceMeters = 3200,
            walkMinutes = 85,
            elevationGainMeters = 520,
            recommendedVehicle = VehicleType.FOUR_BY_FOUR,
            featuredOrder = 3,
            environment = DestinationEnvironment.MOUNTAIN_SUMMIT,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY 4.0",
                verifiedDate = "2026-12-15",
                status = SeedVerificationStatus.COMMUNITY,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "cerro-azul",
            name = "Cerro Azul",
            province = "Panamá",
            ecosystem = Ecosystem.CLOUD_FOREST,
            summary = "Bosque nuboso a una hora de la capital, con senderos de helechos gigantes.",
            description = "Carretera de montaña que termina en un bosque nuboso permanente. " +
                "El sendero principal cruza quebradas pequeñas y desemboca en un mirador " +
                "sobre el lago Alajuela. La neblina entra a media tarde: conviene bajar con luz.",
            accessNotes = "Asfalto hasta el pueblo y 1.5 km de calle de tierra en buen estado. " +
                "Un sedán llega sin problema al estacionamiento del sendero; planifica ventana " +
                "de regreso antes de las 4:00 p. m. por neblina.",
            parkingLatitude = 9.1682,
            parkingLongitude = -79.4215,
            attractionLatitude = 9.1739,
            attractionLongitude = -79.4288,
            heroImageUrl = "https://picsum.photos/seed/cerro-azul/1200/1500",
            walkDistanceMeters = 1400,
            walkMinutes = 35,
            elevationGainMeters = 120,
            recommendedVehicle = VehicleType.SEDAN,
            featuredOrder = 4,
            environment = DestinationEnvironment.FOREST_HIGHLAND,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY 4.0",
                verifiedDate = "2026-12-19",
                status = SeedVerificationStatus.VERIFIED,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "cascada-el-salto",
            name = "Cascada El Salto",
            province = "Chiriquí",
            ecosystem = Ecosystem.WATERFALL,
            summary = "Caída de agua fría entre helechos arborescentes en las afueras de Boquete.",
            description = "Cascada de unos 25 metros con poza natural para remojarse. " +
                "El sendero baja por escalones de tierra y raíces; el piso permanece húmedo " +
                "casi todo el año. Al atardecer el microclima se cierra con neblina.",
            accessNotes = "Se recomienda SUV por el último tramo de lastre y los baches del " +
                "acceso. Acceso sombreado a la orilla de la poza; baño en agua fría y alerta " +
                "de crecidas si llueve en las partes altas.",
            parkingLatitude = 8.7663,
            parkingLongitude = -82.4421,
            attractionLatitude = 8.7702,
            attractionLongitude = -82.4470,
            heroImageUrl = "https://picsum.photos/seed/cascada-salto/1200/1500",
            walkDistanceMeters = 900,
            walkMinutes = 30,
            elevationGainMeters = 180,
            recommendedVehicle = VehicleType.SUV,
            featuredOrder = 5,
            environment = DestinationEnvironment.RIVER_WATERFALL,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY-SA 4.0",
                verifiedDate = "2026-12-18",
                status = SeedVerificationStatus.COMMUNITY,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "la-yeguada",
            name = "La Yeguada",
            province = "Veraguas",
            ecosystem = Ecosystem.PINE_FOREST,
            summary = "Pinar de altura y lago volcánico bajo el antiguo cráter de Calobre.",
            description = "Reserva de pino caribeño y bosque de galería alrededor de un lago " +
                "de origen volcánico. El aire es fresco incluso en abril. Hay senderos cortos " +
                "y miradores con mesas para pasar el día en familia.",
            accessNotes = "Carretera pavimentada hasta la entrada y estacionamiento de " +
                "grava dentro de la reserva. Acceso de orilla sombreado por pinos; ideal para " +
                "picnic y kayak calmo respetando zonas de embalse.",
            parkingLatitude = 8.4632,
            parkingLongitude = -80.8563,
            attractionLatitude = 8.4689,
            attractionLongitude = -80.8615,
            heroImageUrl = "https://picsum.photos/seed/la-yeguada/1200/1500",
            walkDistanceMeters = 800,
            walkMinutes = 18,
            elevationGainMeters = 40,
            recommendedVehicle = VehicleType.SEDAN,
            featuredOrder = 6,
            environment = DestinationEnvironment.LAKE_LAGOON,
            leg2AccessKind = Leg2AccessKind.SHORE_ACCESS,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY-SA 4.0",
                verifiedDate = "2026-12-19",
                status = SeedVerificationStatus.VERIFIED,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "rio-lagarto",
            name = "Río Lagarto",
            province = "Colón",
            ecosystem = Ecosystem.WATERFALL,
            summary = "Saltos de agua dulce y pozas esmeralda escondidos tras Portobelo.",
            description = "El río baja desde la serranía de Portobelo entre árboles de " +
                "guayabo y helechos. Hay tres saltos principales y una poza profunda que " +
                "se puede cruzar con cuidado. Es el plan perfecto cuando el Caribe está " +
                "picado y la playa no es opción.",
            accessNotes = "Últimos dos kilómetros de lastre con baches; acceso sombreado por " +
                "galería ribereña hacia las pozas. Baño con calzado de agarre y vigilancia " +
                "estricta de crecidas súbitas ante lluvia en la serranía.",
            parkingLatitude = 9.5489,
            parkingLongitude = -79.6074,
            attractionLatitude = 9.5530,
            attractionLongitude = -79.6012,
            heroImageUrl = "https://picsum.photos/seed/rio-lagarto/1200/1500",
            walkDistanceMeters = 1200,
            walkMinutes = 30,
            elevationGainMeters = 140,
            recommendedVehicle = VehicleType.SUV,
            featuredOrder = 7,
            environment = DestinationEnvironment.RIVER_WATERFALL,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY 4.0",
                verifiedDate = "2026-12-10",
                status = SeedVerificationStatus.PENDING,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "bahia-portobelo",
            name = "Bahía de Portobelo",
            province = "Colón",
            ecosystem = Ecosystem.COAST,
            summary = "Manglares, fuerte histórico y aguas calmas al borde del Caribe colonense.",
            description = "La bahía forma un abrigo natural que mezcla manglares, muelles " +
                "de pescadores y las ruinas del fuerte San Jerónimo. Al amanecer se puede " +
                "recorrer el malecón y observar garzas y martines pescadores sin multitudes.",
            accessNotes = "Carretera asfaltada hasta el pueblo y estacionamiento público " +
                "frente al malecón. Acceso directo de orilla con sombra junto a manglares; " +
                "apto para kayak tranquilo y baño en aguas calmas.",
            parkingLatitude = 9.5512,
            parkingLongitude = -79.6520,
            attractionLatitude = 9.5560,
            attractionLongitude = -79.6488,
            heroImageUrl = "https://picsum.photos/seed/bahia-portobelo/1200/1500",
            walkDistanceMeters = 700,
            walkMinutes = 18,
            elevationGainMeters = 12,
            recommendedVehicle = VehicleType.SEDAN,
            featuredOrder = 8,
            environment = DestinationEnvironment.COAST,
            leg2AccessKind = Leg2AccessKind.SHORE_ACCESS,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY-SA 4.0",
                verifiedDate = "2026-12-20",
                status = SeedVerificationStatus.VERIFIED,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "la-silampa",
            name = "La Silampa (Calobre)",
            province = "Veraguas",
            ecosystem = Ecosystem.WATERFALL,
            summary = "Sabana abierta, terreno rocoso y pozas cristalinas en Calobre, Veraguas: 3,2 km de ida y 511 m de desnivel.",
            description = "Sendero expuesto de sabana abierta y lomas de terreno rocoso en Calobre, " +
                "Veraguas, que desciende hacia las pozas y cascadas de La Silampa. La ida cubre " +
                "3,20 km en 01:20:06 activo (+511 m de ganancia, hasta 703 m) pasando por el " +
                "refugio intermedio; el regreso suma 2,94 km en 01:10:54 (+496 m). Precauciones: " +
                "exposición solar constante en la sabana, piedra suelta y roca resbalosa cerca de " +
                "la poza; lleva gorra, bloqueador, dos litros de agua y calzado con buen agarre.",
            accessNotes = "Estacionamiento en Calobre (8.471275, -80.900096); se recomienda 4x4 " +
                "por tramos de piedra suelta y pendiente. Baño en poza vigilando crecidas y " +
                "planifica el regreso con margen de luz.",
            parkingLatitude = 8.471275,
            parkingLongitude = -80.900096,
            attractionLatitude = 8.464590,
            attractionLongitude = -80.920720,
            heroImageUrl = "https://picsum.photos/seed/la-silampa/1200/1500",
            walkDistanceMeters = 3200,
            walkMinutes = 80,
            elevationGainMeters = 511,
            recommendedVehicle = VehicleType.FOUR_BY_FOUR,
            featuredOrder = 9,
            movilSignal = SignalLevel.LOW,
            tigoSignal = SignalLevel.LOW,
            environment = DestinationEnvironment.RIVER_WATERFALL,
            leg2AccessKind = Leg2AccessKind.GPX_TRAIL,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass + GPX de campo validado",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY-SA 4.0",
                verifiedDate = "2026-12-20",
                status = SeedVerificationStatus.VERIFIED,
                elevationEstimated = false,
            ),
        ),
        SeedDestination(
            id = "el-valle-de-anton",
            name = "El Valle de Antón",
            province = "Coclé",
            ecosystem = Ecosystem.CLOUD_FOREST,
            summary = "Cráter volcánico habitado rodeado de bosque nuboso, crestas y miradores frescos en Coclé.",
            description = "Senderos de bosque de altura entre helechos, quebradas y miradores " +
                "sobre la caldera volcánica de El Valle. El clima es templado todo el año y " +
                "la neblina suele descender a media tarde sobre las crestas.",
            accessNotes = "Carretera asfaltada completa hasta el poblado y estacionamiento " +
                "señalizado junto al inicio de senderos. Apto para sedán; calcula desnivel y " +
                "ventana de regreso antes de la neblina vespertina.",
            parkingLatitude = 8.6015,
            parkingLongitude = -80.1304,
            attractionLatitude = 8.6134,
            attractionLongitude = -80.1398,
            heroImageUrl = "https://picsum.photos/seed/el-valle-anton/1200/1500",
            walkDistanceMeters = 2600,
            walkMinutes = 75,
            elevationGainMeters = 340,
            recommendedVehicle = VehicleType.SEDAN,
            featuredOrder = 10,
            movilSignal = SignalLevel.HIGH,
            tigoSignal = SignalLevel.HIGH,
            environment = DestinationEnvironment.FOREST_HIGHLAND,
            leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC BY-SA 4.0",
                verifiedDate = "2026-12-22",
                status = SeedVerificationStatus.VERIFIED,
                elevationEstimated = true,
            ),
        ),
        SeedDestination(
            id = "playa-venao",
            name = "Playa Venao",
            province = "Los Santos",
            ecosystem = Ecosystem.COAST,
            summary = "Bahía abierta del Pacífico azuerense con oleaje constante y acceso directo de orilla.",
            description = "Ensenada amplia de arena volcánica en la península de Azuero, " +
                "conocida por sus olas consistentes, atardeceres despejados y extremos " +
                "calmos ideales para caminar la orilla o remar temprano.",
            accessNotes = "Carretera asfaltada desde Pedasí con estacionamiento público junto " +
                "al acceso de orilla. Apto para sedán; lleva sombra propia al mediodía y " +
                "revisa mareas y oleaje antes de baño o kayak.",
            parkingLatitude = 7.4342,
            parkingLongitude = -80.1945,
            attractionLatitude = 7.4316,
            attractionLongitude = -80.1972,
            heroImageUrl = "https://picsum.photos/seed/playa-venao/1200/1500",
            walkDistanceMeters = 450,
            walkMinutes = 10,
            elevationGainMeters = 5,
            recommendedVehicle = VehicleType.SEDAN,
            featuredOrder = 11,
            movilSignal = SignalLevel.HIGH,
            tigoSignal = SignalLevel.MEDIUM,
            environment = DestinationEnvironment.COAST,
            leg2AccessKind = Leg2AccessKind.SHORE_ACCESS,
            attribution = SeedAttribution(
                geoSource = "OpenStreetMap / Overpass",
                geoLicense = "ODbL 1.0",
                mediaSource = "Wikimedia Commons",
                mediaLicense = "CC0 1.0",
                verifiedDate = "2026-12-22",
                status = SeedVerificationStatus.COMMUNITY,
                elevationEstimated = true,
            ),
        ),
    )

    val vehicleReports: List<SeedVehicleReport> = listOf(
        SeedVehicleReport("vr-01", "cerro-picacho", VehicleType.SEDAN, AccessStatus.CAUTION, "Carla Méndez"),
        SeedVehicleReport("vr-02", "cerro-picacho", VehicleType.SUV, AccessStatus.CLEAR, "Valeria Quintero"),
        SeedVehicleReport("vr-03", "cerro-picacho", VehicleType.FOUR_BY_FOUR, AccessStatus.CLEAR, "Mariela Cedeño"),
        SeedVehicleReport("vr-04", "cerro-picacho", VehicleType.SEDAN, AccessStatus.BLOCKED, "Iván Rodríguez"),
        SeedVehicleReport("vr-05", "laguna-san-carlos", VehicleType.SEDAN, AccessStatus.CAUTION, "Diego Aparicio"),
        SeedVehicleReport("vr-06", "laguna-san-carlos", VehicleType.SUV, AccessStatus.CLEAR, "Diego Aparicio"),
        SeedVehicleReport("vr-07", "laguna-san-carlos", VehicleType.FOUR_BY_FOUR, AccessStatus.CLEAR, "Sofía Lasso"),
        SeedVehicleReport("vr-08", "los-picachos-de-ola", VehicleType.SEDAN, AccessStatus.BLOCKED, "Mariela Cedeño"),
        SeedVehicleReport("vr-09", "los-picachos-de-ola", VehicleType.SUV, AccessStatus.CAUTION, "Mariela Cedeño"),
        SeedVehicleReport("vr-10", "los-picachos-de-ola", VehicleType.FOUR_BY_FOUR, AccessStatus.CLEAR, "Rafael Beitia"),
        SeedVehicleReport("vr-11", "los-picachos-de-ola", VehicleType.FOUR_BY_FOUR, AccessStatus.CAUTION, "Iván Rodríguez"),
        SeedVehicleReport("vr-12", "cerro-azul", VehicleType.SEDAN, AccessStatus.CLEAR, "Valeria Quintero"),
        SeedVehicleReport("vr-13", "cerro-azul", VehicleType.SUV, AccessStatus.CLEAR, "Sofía Lasso"),
        SeedVehicleReport("vr-14", "cascada-el-salto", VehicleType.SEDAN, AccessStatus.CAUTION, "Rafael Beitia"),
        SeedVehicleReport("vr-15", "cascada-el-salto", VehicleType.SUV, AccessStatus.CLEAR, "Rafael Beitia"),
        SeedVehicleReport("vr-16", "cascada-el-salto", VehicleType.FOUR_BY_FOUR, AccessStatus.CLEAR, "Carla Méndez"),
        SeedVehicleReport("vr-17", "la-yeguada", VehicleType.SEDAN, AccessStatus.CLEAR, "Diego Aparicio"),
        SeedVehicleReport("vr-18", "la-yeguada", VehicleType.SUV, AccessStatus.CLEAR, "Sofía Lasso"),
        SeedVehicleReport("vr-19", "rio-lagarto", VehicleType.SEDAN, AccessStatus.CAUTION, "Omar Cedeño"),
        SeedVehicleReport("vr-20", "rio-lagarto", VehicleType.SUV, AccessStatus.CLEAR, "Anaís Bethancourt"),
        SeedVehicleReport("vr-21", "rio-lagarto", VehicleType.FOUR_BY_FOUR, AccessStatus.CLEAR, "Omar Cedeño"),
        SeedVehicleReport("vr-22", "bahia-portobelo", VehicleType.SEDAN, AccessStatus.CLEAR, "Anaís Bethancourt"),
        SeedVehicleReport("vr-23", "bahia-portobelo", VehicleType.SUV, AccessStatus.CLEAR, "Rafael Beitia"),
        SeedVehicleReport("vr-24", "bahia-portobelo", VehicleType.FOUR_BY_FOUR, AccessStatus.CLEAR, "Sofía Lasso"),
        SeedVehicleReport("vr-25", "la-silampa", VehicleType.SEDAN, AccessStatus.BLOCKED, "Omar Cedeño"),
        SeedVehicleReport("vr-26", "la-silampa", VehicleType.SUV, AccessStatus.CAUTION, "Anaís Bethancourt"),
        SeedVehicleReport("vr-27", "la-silampa", VehicleType.FOUR_BY_FOUR, AccessStatus.CLEAR, "Rafael Beitia"),
        SeedVehicleReport("vr-28", "el-valle-de-anton", VehicleType.SEDAN, AccessStatus.CLEAR, "Valeria Quintero"),
        SeedVehicleReport("vr-29", "el-valle-de-anton", VehicleType.SUV, AccessStatus.CLEAR, "Diego Aparicio"),
        SeedVehicleReport("vr-30", "playa-venao", VehicleType.SEDAN, AccessStatus.CLEAR, "Sofía Lasso"),
        SeedVehicleReport("vr-31", "playa-venao", VehicleType.SUV, AccessStatus.CLEAR, "Rafael Beitia"),
    )

    val posts: List<SeedPost> = listOf(
        SeedPost(
            id = "post-picacho-amanecer",
            destinationId = "cerro-picacho",
            authorName = "Valeria Quintero",
            authorInitials = "VQ",
            caption = "Salimos a las 4:40 a.m. y llegamos al filo justo cuando el Pacífico " +
                "se puso naranja. El último kilómetro es piedra suelta: con SUV se sube sin " +
                "sufrir. Lleven dos litros de agua por persona.",
            imageUrl = "https://picsum.photos/seed/picacho-post-1/1200/1500",
            visitedDaysAgo = 6,
            vehicleUsed = VehicleType.SUV,
            walkDistanceMeters = 2300,
            walkMinutes = 65,
            activityTag = "Amanecer",
            baseLikeCount = 248,
        ),
        SeedPost(
            id = "post-laguna-aves",
            destinationId = "laguna-san-carlos",
            authorName = "Diego Aparicio",
            authorInitials = "DA",
            caption = "La laguna amaneció sin viento y con garzas en la orilla. " +
                "Con binoculares contamos nueve especies en una hora. El acceso está " +
                "compactado, no hace falta 4x4.",
            imageUrl = "https://picsum.photos/seed/laguna-post-1/1200/1500",
            visitedDaysAgo = 11,
            vehicleUsed = VehicleType.SUV,
            walkDistanceMeters = 1100,
            walkMinutes = 25,
            activityTag = "Avistamiento de aves",
            baseLikeCount = 176,
        ),
        SeedPost(
            id = "post-ola-cumbre",
            destinationId = "los-picachos-de-ola",
            authorName = "Mariela Cedeño",
            authorInitials = "MC",
            caption = "Tres horas de subida y una cumbre que no perdona. La quebrada bajó " +
                "con buen caudal y el paso estaba lodoso; sin 4x4 no lo intenten en invierno. " +
                "El café de la finca al regreso es obligatorio.",
            imageUrl = "https://picsum.photos/seed/ola-post-1/1200/1500",
            visitedDaysAgo = 18,
            vehicleUsed = VehicleType.FOUR_BY_FOUR,
            walkDistanceMeters = 3200,
            walkMinutes = 85,
            activityTag = "Cumbre",
            baseLikeCount = 412,
        ),
        SeedPost(
            id = "post-azul-neblina",
            destinationId = "cerro-azul",
            authorName = "Valeria Quintero",
            authorInitials = "VQ",
            caption = "Bosque nuboso a 50 minutos de la ciudad. Fuimos en sedán y llegamos " +
                "sin problema hasta el estacionamiento. La neblina entró a las 4 p.m. y el " +
                "sendero se volvió mágico.",
            imageUrl = "https://picsum.photos/seed/azul-post-1/1200/1500",
            visitedDaysAgo = 25,
            vehicleUsed = VehicleType.SEDAN,
            walkDistanceMeters = 1400,
            walkMinutes = 35,
            activityTag = "Bosque nuboso",
            baseLikeCount = 331,
        ),
        SeedPost(
            id = "post-salto-pozas",
            destinationId = "cascada-el-salto",
            authorName = "Rafael Beitia",
            authorInitials = "RB",
            caption = "Agua a 14 grados y una poza que invita a quedarse. El descenso tiene " +
                "escalones resbalosos; bastones de trekking ayudan. Estacionamiento techado " +
                "y caseta de registro abierta hasta las 5 p.m.",
            imageUrl = "https://picsum.photos/seed/salto-post-1/1200/1500",
            visitedDaysAgo = 32,
            vehicleUsed = VehicleType.SUV,
            walkDistanceMeters = 900,
            walkMinutes = 30,
            activityTag = "Cascada",
            baseLikeCount = 289,
        ),
        SeedPost(
            id = "post-yeguada-pinar",
            destinationId = "la-yeguada",
            authorName = "Diego Aparicio",
            authorInitials = "DA",
            caption = "Día de picnic en el pinar. Carretera pavimentada hasta la entrada y " +
                "caminata corta al lago. Ideal para ir con niños o con el carro familiar.",
            imageUrl = "https://picsum.photos/seed/yeguada-post-1/1200/1500",
            visitedDaysAgo = 40,
            vehicleUsed = VehicleType.SEDAN,
            walkDistanceMeters = 800,
            walkMinutes = 18,
            activityTag = "Pinar",
            baseLikeCount = 154,
        ),
        SeedPost(
            id = "post-picacho-atardecer",
            destinationId = "cerro-picacho",
            authorName = "Mariela Cedeño",
            authorInitials = "MC",
            caption = "Segunda visita en el mes. Esta vez subimos en 4x4 y bajamos con " +
                "linterna. El viento en la cumbre es fuerte después de las 5 p.m.",
            imageUrl = "https://picsum.photos/seed/picacho-post-2/1200/1500",
            visitedDaysAgo = 3,
            vehicleUsed = VehicleType.FOUR_BY_FOUR,
            walkDistanceMeters = 2300,
            walkMinutes = 60,
            activityTag = "Fin de semana",
            baseLikeCount = 97,
        ),
    )

    val comments: List<SeedComment> = listOf(
        SeedComment("c-01", "post-picacho-amanecer", "Carla Méndez", "Subí en sedán y toqué fondo en dos piedras. Mejor SUV.", TerrainStatus.HEAVY_MUD, 4),
        SeedComment("c-02", "post-picacho-amanecer", "Iván Rodríguez", "Gracias por el dato del agua, hace falta.", null, 3),
        SeedComment("c-03", "post-ola-cumbre", "Rafael Beitia", "La quebrada estaba crecida el domingo, cruzamos con cuidado.", TerrainStatus.RIVER_HIGH, 8),
        SeedComment("c-04", "post-ola-cumbre", "Sofía Lasso", "Vía despejada hasta el primer portón, el lodo empieza después.", TerrainStatus.ROAD_CLEAR, 5),
        SeedComment("c-05", "post-azul-neblina", "Carla Méndez", "Ojo con el derrumbe después de la curva 4.", TerrainStatus.LANDSLIDE, 2),
    )

    val collections: List<SeedCollection> = listOf(
        SeedCollection("col-finde", "Para este finde", "☀️", 0, listOf("post-picacho-amanecer", "post-azul-neblina")),
        SeedCollection("col-cascadas", "Cascadas", "💧", 1, listOf("post-salto-pozas")),
        SeedCollection("col-4x4", "Rutas 4x4", "🧭", 2, listOf("post-ola-cumbre", "post-picacho-atardecer")),
    )

    val reviews: List<SeedReview> = listOf(
        SeedReview("rv-01", "cerro-picacho", "Valeria Quintero", 5, "Subida exigente pero corta. El mirador paga cada paso; llevar agua y gorra.", 6),
        SeedReview("rv-02", "cerro-picacho", "Iván Rodríguez", 4, "Con sedán se sufre en el último tramo. El estacionamiento es pequeño, llegar temprano.", 12),
        SeedReview("rv-03", "laguna-san-carlos", "Diego Aparicio", 5, "Amanecer perfecto para fotografiar aves. Llevar repelente.", 9),
        SeedReview("rv-04", "laguna-san-carlos", "Sofía Lasso", 4, "Fácil de llegar y muy tranquilo entre semana.", 21),
        SeedReview("rv-05", "los-picachos-de-ola", "Mariela Cedeño", 5, "La cumbre más impresionante que he hecho en Panamá. 4x4 obligatorio en invierno.", 15),
        SeedReview("rv-06", "los-picachos-de-ola", "Rafael Beitia", 4, "Ruta técnica y larga. Salir antes de las 7 a.m.", 27),
        SeedReview("rv-07", "cerro-azul", "Valeria Quintero", 5, "Bosque nuboso a menos de una hora de la ciudad. Acceso impecable en sedán.", 4),
        SeedReview("rv-08", "cerro-azul", "Carla Méndez", 4, "Sendero corto y bien marcado. La neblina llega rápido.", 19),
        SeedReview("rv-09", "cascada-el-salto", "Rafael Beitia", 5, "Cascada fría y poza profunda. Los escalones resbalan, ir con calzado adecuado.", 30),
        SeedReview("rv-10", "cascada-el-salto", "Sofía Lasso", 4, "Bonito paseo familiar, aunque el acceso en lastre castiga al carro bajo.", 44),
        SeedReview("rv-11", "la-yeguada", "Diego Aparicio", 5, "Pinar fresco y lago tranquilo. Perfecto para un picnic con niños.", 8),
        SeedReview("rv-12", "la-yeguada", "Carla Méndez", 4, "Acceso pavimentado y estacionamiento amplio. Llevar abrigo.", 33),
        SeedReview("rv-13", "rio-lagarto", "Anaís Bethancourt", 5, "Los saltos son una joya y el agua está helada. Ir temprano y con zapatos que agarren.", 5),
        SeedReview("rv-14", "rio-lagarto", "Omar Cedeño", 4, "El último tramo de lastre castiga al carro bajo. Con SUV se llega sin drama.", 14),
        SeedReview("rv-15", "bahia-portobelo", "Rafael Beitia", 5, "Amanecer sobre la bahía con garzas y veleros. El malecón está impecable.", 3),
        SeedReview("rv-16", "bahia-portobelo", "Sofía Lasso", 4, "Muy fácil de llegar y perfecto para caminar. Llevar repelente al atardecer.", 20),
        SeedReview("rv-17", "la-silampa", "Mariela Cedeño", 5, "Sabana abierta con vistas increíbles en Calobre y una poza helada que premia el tramo rocoso. Llevar bloqueador y agua extra.", 7),
        SeedReview("rv-18", "la-silampa", "Iván Rodríguez", 4, "Terreno rocoso exigente de 3,2 km de ida con parada clave en el refugio intermedio. Calzado con agarre y salir temprano.", 16),
        SeedReview("rv-19", "el-valle-de-anton", "Valeria Quintero", 5, "Bosque de altura fresco y miradores impecables sobre el cráter. Bajar antes de las 4 p. m. por la neblina.", 5),
        SeedReview("rv-20", "playa-venao", "Sofía Lasso", 5, "Acceso asfaltado hasta el estacionamiento y orilla amplia para caminar o remar temprano.", 4),
    )

    val guides: List<SeedGuide> = listOf(
        SeedGuide(
            id = "guide-picacho-rafael",
            destinationId = "cerro-picacho",
            name = "Rafael Beitia",
            headline = "Cumbre y fotografía de amanecer en la cordillera de Chame.",
            languages = listOf("SPANISH", "ENGLISH"),
            rateCents = 4500,
            whatsappNumber = "50761234501",
        ),
        SeedGuide(
            id = "guide-picacho-mariela",
            destinationId = "cerro-picacho",
            name = "Mariela Cedeño",
            headline = "Rutas 4x4, lectura de terreno y ascensión guiada al filo.",
            languages = listOf("SPANISH", "ENGLISH", "FRENCH"),
            rateCents = 6000,
            whatsappNumber = "50761234502",
        ),
        SeedGuide(
            id = "guide-laguna-sofia",
            destinationId = "laguna-san-carlos",
            name = "Sofía Lasso",
            headline = "Avistamiento de aves y fotografía de humedales al amanecer.",
            languages = listOf("SPANISH", "ENGLISH"),
            rateCents = 3500,
            whatsappNumber = "50761234503",
        ),
        SeedGuide(
            id = "guide-ola-ivan",
            destinationId = "los-picachos-de-ola",
            name = "Iván Rodríguez",
            headline = "Ascensión técnica, seguridad en quebradas y café de finca.",
            languages = listOf("SPANISH"),
            rateCents = 7000,
            whatsappNumber = "50761234504",
        ),
        SeedGuide(
            id = "guide-azul-valeria",
            destinationId = "cerro-azul",
            name = "Valeria Quintero",
            headline = "Senderos de bosque nuboso para familias y principiantes.",
            languages = listOf("SPANISH", "ENGLISH"),
            rateCents = 3000,
            whatsappNumber = "50761234505",
        ),
        SeedGuide(
            id = "guide-salto-carla",
            destinationId = "cascada-el-salto",
            name = "Carla Méndez",
            headline = "Cascadas de Boquete con primeros auxilios y ritmo pausado.",
            languages = listOf("SPANISH", "ENGLISH", "GERMAN"),
            rateCents = 5000,
            whatsappNumber = "50761234506",
        ),
        SeedGuide(
            id = "guide-yeguada-diego",
            destinationId = "la-yeguada",
            name = "Diego Aparicio",
            headline = "Paseos interpretativos por el pinar y el lago volcánico.",
            languages = listOf("SPANISH"),
            rateCents = 2500,
            whatsappNumber = "50761234507",
        ),
        SeedGuide(
            id = "guide-lagarto-omar",
            destinationId = "rio-lagarto",
            name = "Omar Cedeño",
            headline = "Saltos de Portobelo, navegación de pozas y fotografía de selva.",
            languages = listOf("SPANISH", "FRENCH"),
            rateCents = 5500,
            whatsappNumber = "50761234508",
        ),
        SeedGuide(
            id = "guide-portobelo-anais",
            destinationId = "bahia-portobelo",
            name = "Anaís Bethancourt",
            headline = "Manglares, historia del fuerte y aves del Caribe colonense.",
            languages = listOf("SPANISH", "ENGLISH"),
            rateCents = 4000,
            whatsappNumber = "50761234509",
        ),
        SeedGuide(
            id = "guide-silampa-mariela",
            destinationId = "la-silampa",
            name = "Mariela Cedeño",
            headline = "Rutas por sabana abierta, terreno rocoso y pozas en Calobre, Veraguas.",
            languages = listOf("SPANISH", "ENGLISH"),
            rateCents = 6500,
            whatsappNumber = "50761234510",
        ),
        SeedGuide(
            id = "guide-valle-valeria",
            destinationId = "el-valle-de-anton",
            name = "Valeria Quintero",
            headline = "Senderos de bosque nuboso y crestas volcánicas en El Valle de Antón.",
            languages = listOf("SPANISH", "ENGLISH"),
            rateCents = 4000,
            whatsappNumber = "50761234511",
        ),
        SeedGuide(
            id = "guide-venao-sofia",
            destinationId = "playa-venao",
            name = "Sofía Lasso",
            headline = "Rutas costeras, kayak al amanecer y lectura de mareas en Azuero.",
            languages = listOf("SPANISH", "ENGLISH"),
            rateCents = 4500,
            whatsappNumber = "50761234512",
        ),
    )
}

data class SeedDestination(
    val id: String,
    val name: String,
    val province: String,
    val ecosystem: Ecosystem,
    val summary: String,
    val description: String,
    val accessNotes: String,
    val parkingLatitude: Double,
    val parkingLongitude: Double,
    val attractionLatitude: Double,
    val attractionLongitude: Double,
    val heroImageUrl: String,
    val walkDistanceMeters: Int,
    val walkMinutes: Int,
    val elevationGainMeters: Int,
    val recommendedVehicle: VehicleType,
    val featuredOrder: Int,
    val movilSignal: SignalLevel = SignalLevel.MEDIUM,
    val tigoSignal: SignalLevel = SignalLevel.LOW,
    val environment: DestinationEnvironment = ecosystem.toDestinationEnvironment(),
    val leg2AccessKind: Leg2AccessKind = Leg2AccessKind.TRAIL_REFERENCE,
    val attribution: SeedAttribution = SeedAttribution(
        geoSource = "OpenStreetMap / Overpass",
        geoLicense = "ODbL 1.0",
        mediaSource = "Wikimedia Commons",
        mediaLicense = "CC BY-SA 4.0",
        verifiedDate = "2026-12-20",
        status = SeedVerificationStatus.VERIFIED,
        elevationEstimated = true,
    ),
)

data class SeedVehicleReport(
    val id: String,
    val destinationId: String,
    val vehicle: VehicleType,
    val verdict: AccessStatus,
    val authorName: String,
)

data class SeedPost(
    val id: String,
    val destinationId: String,
    val authorName: String,
    val authorInitials: String,
    val caption: String,
    val imageUrl: String,
    val visitedDaysAgo: Int,
    val vehicleUsed: VehicleType,
    val walkDistanceMeters: Int,
    val walkMinutes: Int,
    val activityTag: String?,
    val baseLikeCount: Int,
    val authorRole: String = SeedCatalog.CURATOR_ROLE,
)

data class SeedComment(
    val id: String,
    val postId: String,
    val authorName: String,
    val body: String,
    val terrainStatus: TerrainStatus?,
    val daysAgo: Int,
)

data class SeedCollection(
    val id: String,
    val name: String,
    val symbol: String,
    val sortOrder: Int,
    val postIds: List<String>,
)

data class SeedReview(
    val id: String,
    val destinationId: String,
    val authorName: String,
    val rating: Int,
    val body: String,
    val daysAgo: Int,
    val authorRole: String = SeedCatalog.CURATOR_ROLE,
)

data class SeedGuide(
    val id: String,
    val destinationId: String,
    val name: String,
    val headline: String,
    val languages: List<String>,
    val rateCents: Int,
    val whatsappNumber: String,
    val verified: Boolean = true,
)
