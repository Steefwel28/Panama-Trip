package com.panamatrip.app.core.database.seed

import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.DestinationEnvironment
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.Leg2AccessKind
import com.panamatrip.app.domain.model.SeedAttribution
import com.panamatrip.app.domain.model.SeedVerificationStatus
import com.panamatrip.app.domain.model.VehicleType

/** Registro estructurado del fixture JSON offline `assets/seed/panama_catalog_seed.json`. */
data class SeedFixtureRecord(
    val id: String,
    val name: String,
    val province: String,
    val environment: DestinationEnvironment,
    val ecosystem: Ecosystem,
    val parking: GeoPoint,
    val recommendedVehicle: VehicleType,
    val roadSurface: String,
    val parkingNotes: String,
    val leg1MapStyle: String,
    val leg2AccessKind: Leg2AccessKind,
    val attraction: GeoPoint,
    val walkDistanceMeters: Int,
    val walkMinutes: Int,
    val elevationGainMeters: Int,
    val gpxAssets: List<String>,
    val leg2MapStyle: String,
    val logisticsNote: String,
    val attribution: SeedAttribution,
)

/**
 * Parser y validador puro Kotlin (sin dependencias Android ni `org.json`) del
 * fixture offline `assets/seed/panama_catalog_seed.json`.
 * Permite validar en JVM y Android que las fuentes sean abiertas, que Tramo 1
 * y Tramo 2 no mezclen geometrías y que no existan referencias a redes cerradas
 * ni a modelos comerciales prohibidos.
 */
object PanamaSeedFixture {

    const val ASSET_PATH = "seed/panama_catalog_seed.json"

    private val isoDateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val allowedGeoLicenses = listOf("ODbL")
    private val allowedMediaLicenses = listOf("CC BY-SA", "CC BY", "CC0")
    private val forbiddenTokens = listOf(
        "np300",
        "instagram",
        "facebook",
        "tiktok",
        "alltrails",
        "wikiloc",
    )

    fun parse(jsonText: String): List<SeedFixtureRecord> {
        val root = MiniJsonParser(jsonText).parseObject()
        val items = root["destinations"] as? List<*> ?: emptyList<Any>()
        return items.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val leg1 = obj["leg1_road_access"] as? Map<*, *> ?: return@mapNotNull null
            val leg2 = obj["leg2_trail_or_shore"] as? Map<*, *> ?: return@mapNotNull null
            val attr = obj["attribution"] as? Map<*, *> ?: return@mapNotNull null

            val envRaw = obj.str("environment")
            val environment = DestinationEnvironment.fromWire(envRaw)
                ?: error("Entorno inválido: $envRaw")
            val ecosystem = Ecosystem.valueOf(obj.str("ecosystem"))
            val vehicle = VehicleType.valueOf(leg1.str("recommended_vehicle"))
            val accessKind = Leg2AccessKind.fromWire(leg2.str("access_kind"))
                ?: error("access_kind inválido: ${leg2.str("access_kind")}")
            val status = SeedVerificationStatus.fromWire(attr.str("status"))
                ?: error("status inválido: ${attr.str("status")}")
            val gpxAssets = (leg2["gpx_assets"] as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()

            SeedFixtureRecord(
                id = obj.str("id"),
                name = obj.str("name"),
                province = obj.str("province"),
                environment = environment,
                ecosystem = ecosystem,
                parking = GeoPoint(leg1.dbl("parking_lat"), leg1.dbl("parking_lon")),
                recommendedVehicle = vehicle,
                roadSurface = leg1.str("road_surface"),
                parkingNotes = leg1.str("parking_notes"),
                leg1MapStyle = leg1.str("map_default_style"),
                leg2AccessKind = accessKind,
                attraction = GeoPoint(leg2.dbl("attraction_lat"), leg2.dbl("attraction_lon")),
                walkDistanceMeters = leg2.dbl("distance_meters").toInt(),
                walkMinutes = leg2.dbl("walk_minutes").toInt(),
                elevationGainMeters = leg2.dbl("elevation_gain_meters").toInt(),
                gpxAssets = gpxAssets,
                leg2MapStyle = leg2.str("map_default_style"),
                logisticsNote = leg2.str("logistics_note"),
                attribution = SeedAttribution(
                    geoSource = attr.str("geo_source"),
                    geoLicense = attr.str("geo_license"),
                    mediaSource = attr.str("media_source"),
                    mediaLicense = attr.str("media_license"),
                    verifiedDate = attr.str("verified_date"),
                    status = status,
                    elevationEstimated = leg2.bool("elevation_estimated"),
                ),
            )
        }
    }

    /** Devuelve lista vacía si el fixture cumple todas las reglas; de lo contrario, los hallazgos. */
    fun validate(rawJson: String, records: List<SeedFixtureRecord> = parse(rawJson)): List<String> {
        val errors = mutableListOf<String>()
        val lowered = rawJson.lowercase()
        forbiddenTokens.forEach { token ->
            if (lowered.contains(token)) {
                errors += "Contiene token prohibido: $token"
            }
        }
        if (records.isEmpty()) {
            errors += "El fixture no tiene destinos"
            return errors
        }
        val duplicateIds = records.groupBy { it.id }.filterValues { it.size > 1 }.keys
        if (duplicateIds.isNotEmpty()) {
            errors += "IDs duplicados: $duplicateIds"
        }

        records.forEach { rec ->
            if (!GeoCalculator.isPlausiblePanamaPoint(rec.parking)) {
                errors += "${rec.id}: parking fuera de Panamá"
            }
            if (!GeoCalculator.isPlausiblePanamaPoint(rec.attraction)) {
                errors += "${rec.id}: atractivo fuera de Panamá"
            }
            if (rec.parking == rec.attraction) {
                errors += "${rec.id}: Tramo 1 y Tramo 2 comparten la misma coordenada"
            }
            if (rec.leg1MapStyle != "street") {
                errors += "${rec.id}: Tramo 1 debe usar estilo street"
            }
            if (rec.leg2MapStyle != "relief") {
                errors += "${rec.id}: Tramo 2 debe usar estilo relief"
            }
            if (rec.gpxAssets.any { !it.endsWith(".gpx", ignoreCase = true) }) {
                errors += "${rec.id}: gpx_assets contiene ruta no-GPX"
            }
            if (rec.gpxAssets.isEmpty() && !rec.attribution.elevationEstimated) {
                errors += "${rec.id}: sin GPX/DEM validado debe marcar elevation_estimated = true"
            }
            if (!rec.attribution.geoSource.contains("OpenStreetMap", ignoreCase = true)) {
                errors += "${rec.id}: geo_source debe atribuir OpenStreetMap/Overpass"
            }
            if (allowedGeoLicenses.none { rec.attribution.geoLicense.contains(it, ignoreCase = true) }) {
                errors += "${rec.id}: geo_license no permitida (${rec.attribution.geoLicense})"
            }
            if (!rec.attribution.mediaSource.contains("Wikimedia Commons", ignoreCase = true)) {
                errors += "${rec.id}: media_source debe atribuir Wikimedia Commons"
            }
            if (allowedMediaLicenses.none { rec.attribution.mediaLicense.startsWith(it, ignoreCase = true) }) {
                errors += "${rec.id}: media_license no permitida (${rec.attribution.mediaLicense})"
            }
            if (!isoDateRegex.matches(rec.attribution.verifiedDate)) {
                errors += "${rec.id}: verified_date inválida (${rec.attribution.verifiedDate})"
            }
            if (rec.logisticsNote.isBlank()) {
                errors += "${rec.id}: falta nota logística por entorno"
            }
        }
        return errors
    }

    private fun Map<*, *>.str(key: String): String =
        (this[key] as? String)?.trim() ?: error("Falta campo string '$key'")

    private fun Map<*, *>.dbl(key: String): Double =
        (this[key] as? Number)?.toDouble() ?: error("Falta campo numérico '$key'")

    private fun Map<*, *>.bool(key: String): Boolean =
        this[key] as? Boolean ?: error("Falta campo booleano '$key'")

    /** Mini parser JSON RFC 8259 en Kotlin puro para JVM y Android sin dependencias extra. */
    private class MiniJsonParser(private val input: String) {
        private var pos = 0

        fun parseObject(): Map<String, Any?> {
            skipWhitespace()
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Carácter inesperado en objeto JSON en posición $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list += parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Carácter inesperado en arreglo JSON en posición $pos")
                }
            }
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            return when (peek()) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    expectWord("true")
                    true
                }
                'f' -> {
                    expectWord("false")
                    false
                }
                'n' -> {
                    expectWord("null")
                    null
                }
                else -> parseNumber()
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val esc = input[pos++]
                        when (esc) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = input.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("String JSON sin cerrar")
        }

        private fun parseNumber(): Double {
            val start = pos
            if (peek() == '-') pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
            if (pos < input.length && input[pos] == '.') {
                pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            return input.substring(start, pos).toDouble()
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(): Char =
            if (pos < input.length) input[pos] else error("Fin inesperado de JSON")

        private fun expect(expected: Char) {
            val actual = peek()
            if (actual != expected) error("Se esperaba '$expected' y apareció '$actual' en $pos")
            pos++
        }

        private fun expectWord(word: String) {
            if (!input.startsWith(word, pos)) error("Se esperaba '$word' en $pos")
            pos += word.length
        }
    }
}
