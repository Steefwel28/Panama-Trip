package com.panamatrip.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

/**
 * Prueba JVM de la migración v6 → v7 contra una base de datos SQLite real:
 * monta el esquema tal como lo declara `6.json`, ejecuta las sentencias de
 * `MIGRATION_6_7` y verifica que las consultas de Explore, Mi Ruta y Perfil
 * corran sin excepciones. Regresión del hotfix v0.5.1: el `ALTER TABLE` sin
 * `DEFAULT NULL` reventaba la validación de Room al actualizar desde v6.
 */
class Migration6To7Test {

    @Test
    fun `migrar de v6 a v7 deja consultar explore ruta y perfil sin excepciones`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            // 1. Esquema v6 exacto, leído del JSON exportado por Room (tablas + índices).
            val v6Schema = schemaJson(version = 6)
            val v6Statements = tableStatements(v6Schema)
            assertTrue("6.json debe declarar todas las tablas v6", v6Statements.size >= 13)
            v6Statements.forEach { (tableName, createSql) ->
                connection.exec(createSql.replace(TABLE_PLACEHOLDER, tableName))
            }
            indexStatements(v6Schema).forEach(connection::exec)

            // 2. Datos de un usuario real con historial (lo que no se puede perder).
            seedV6UserData(connection)

            // 3. La migración, con las mismas sentencias que corre Room.
            PanamaTripDatabase.MIGRATION_6_7_STATEMENTS.forEach(connection::exec)

            // 4. `comment` nace con DEFAULT NULL, tal como lo exige el schema 7.json.
            val commentRow = connection
                .query("PRAGMA table_info(`vehicle_reports`)")
                .first { it.getString("name") == "comment" }
            assertEquals("NULL", commentRow.getString("dflt_value"))

            // 5. Consultas en vivo de las tres pantallas afectadas.
            // Explore: feed de destinos orden editorial.
            val destinations = connection.query(
                "SELECT id, province, movilSignal, tigoSignal FROM destinations ORDER BY featuredOrder ASC",
            )
            assertTrue(destinations.isNotEmpty())

            // Mi Ruta: planes guardados recientes por destino.
            val plans = connection.query(
                "SELECT destinationId, fuelType, totalCents FROM route_plans " +
                    "WHERE destinationId = 'volcan' ORDER BY createdAt DESC LIMIT 5",
            )
            assertEquals(1, plans.size)

            // Perfil: historial COMPLETED + vitrina xN.
            val tracks = connection.query(
                "SELECT id, distanceMeters, status FROM tracks " +
                    "WHERE status = 'COMPLETED' ORDER BY startedAt DESC",
            )
            assertEquals(2, tracks.size)
            connection.exec(
                "INSERT INTO badge_achievements (badgeId, count, lastEarnedEpochMillis, isNew) " +
                    "VALUES ('PA-CHI', 2, 1700000000000, 1)",
            )
            val badges = connection.query(
                "SELECT badgeId, count, lastEarnedEpochMillis, isNew FROM badge_achievements",
            )
            assertEquals(1, badges.size)
            assertEquals(2, badges.single().getInt("count"))

            // Reporte en sitio: comentario opcional persiste junto al voto de señal.
            connection.exec(
                "INSERT INTO vehicle_reports (id, destinationId, vehicleType, verdict, authorName, createdAt, comment) " +
                    "VALUES ('r1', 'volcan', 'SUV', 'CLEAR', 'Lázaro', 1700000000000, 'Pasó parejo')",
            )
            val reports = connection.query(
                "SELECT verdict, comment FROM vehicle_reports WHERE destinationId = 'volcan' ORDER BY createdAt DESC",
            )
            assertEquals("Pasó parejo", reports.single().getString("comment"))

            // 6. Todo lo que declara 7.json existe tras migrar: sin tabla fantasma.
            val sqliteObjects = connection
                .query("SELECT name FROM sqlite_master WHERE type IN ('table','index')")
                .map { it.getString("name") }
                .toSet()
            val schemaV7 = schemaJson(version = 7)
            tableStatements(schemaV7).forEach { (tableName, _) ->
                assertTrue("La tabla `$tableName` debe existir tras migrar", tableName in sqliteObjects)
            }
            INDEX_NAME_REGEX.findAll(schemaV7).forEach { match ->
                val indexName = match.groupValues[1]
                assertTrue("El índice `$indexName` debe existir tras migrar", indexName in sqliteObjects)
            }
        }
    }

    @Test
    fun `las tablas nuevas usan if not exists y no revientan al reintentarse`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            tableStatements(schemaJson(version = 6)).forEach { (tableName, createSql) ->
                connection.exec(createSql.replace(TABLE_PLACEHOLDER, tableName))
            }
            // Segunda pasada tras re-crear las tablas nuevas: IF NOT EXISTS no falla.
            PanamaTripDatabase.MIGRATION_6_7_STATEMENTS.take(2).forEach(connection::exec)
            PanamaTripDatabase.MIGRATION_6_7_STATEMENTS.take(2).forEach(connection::exec)
            assertTrue(connection.query("SELECT COUNT(*) AS total FROM badge_achievements").isNotEmpty())
        }
    }

    // --- Utilidades -------------------------------------------------------

    private fun seedV6UserData(connection: Connection) {
        connection.exec(
            "INSERT INTO destinations (id, name, province, ecosystem, summary, description, accessNotes, " +
                "parkingLatitude, parkingLongitude, attractionLatitude, attractionLongitude, heroImageUrl, " +
                "walkDistanceMeters, walkMinutes, elevationGainMeters, recommendedVehicle, featuredOrder, " +
                "movilSignal, tigoSignal) VALUES " +
                "('volcan', 'Volcán Barú', 'Chiriquí', 'MOUNTAIN', 's', 'd', '4x4', 8.75, -82.2, 8.75, -82.2, '', " +
                "1000, 60, 500, 'FOUR_BY_FOUR', 0, 'MEDIUM', 'MEDIUM')",
        )
        connection.exec(
            "INSERT INTO route_plans (id, destinationId, destinationName, fuelType, vehicleType, " +
                "mountainSurcharge, departureMinuteOfDay, distanceMeters, driveMinutes, roundTripKilometers, " +
                "fuelLiters, fuelCostCents, tollCostCents, cashOnlyCents, totalCents, createdAt) VALUES " +
                "('plan-1', 'volcan', 'Volcán Barú', 'GASOLINE_95', 'SUV', 1, 360, 400000, 300, 800.0, " +
                "60.0, 25000, 400, 500, 25900, 1700000000000)",
        )
        listOf(
            "track-1" to "COMPLETED",
            "track-2" to "COMPLETED",
            "track-3" to "IN_PROGRESS",
        ).forEach { (id, status) ->
            connection.exec(
                "INSERT INTO tracks (id, destinationId, destinationName, startedAt, finishedAt, distanceMeters, " +
                    "activeDurationMillis, averageSpeedKmh, elevationGainMeters, pointCount, status, " +
                    "validWalkingDistanceMeters, stepCount, evidenceAvailable) VALUES " +
                    "('$id', 'volcan', 'Volcán Barú', 1690000000000, 1690003600000, 5000, 3600000, 5.0, " +
                    "300, 60, '$status', 5000, 6000, 1)",
            )
        }
    }

    /** Lee el JSON exportado por Room desde `app/schemas/`. */
    private fun schemaJson(version: Int): String {
        val relative = "schemas/com.panamatrip.app.core.database.PanamaTripDatabase/$version.json"
        val fromModule = File(relative)
        val file = if (fromModule.exists()) fromModule else File("app/$relative")
        check(file.exists()) { "No se encontró el schema $version.json en ${file.absolutePath}" }
        return file.readText()
    }

    /** Extrae pares (tabla, CREATE TABLE) del JSON de Room. */
    private fun tableStatements(schema: String): List<Pair<String, String>> =
        TABLE_STATEMENT_REGEX.findAll(schema)
            .map { match ->
                val tableName = match.groupValues[1]
                val createSql = unescape(match.groupValues[2])
                tableName to createSql
            }
            .distinctBy { it.first }
            .toList()

    /**
     * Índices por entidad: cada `CREATE INDEX` de Room vive dentro del objeto
     * de su tabla, con el placeholder `${TABLE_NAME}` apuntando a esa tabla.
     */
    private fun indexStatements(schema: String): List<String> {
        val entityMatches = TABLE_STATEMENT_REGEX.findAll(schema).toList()
        return buildList {
            entityMatches.forEachIndexed { position, match ->
                val tableName = match.groupValues[1]
                val bodyEnd = entityMatches.getOrNull(position + 1)?.range?.first ?: schema.length
                val entityBody = schema.substring(match.range.last + 1, bodyEnd)
                INDEX_PAIR_REGEX.findAll(entityBody).forEach { indexMatch ->
                    add(unescape(indexMatch.groupValues[2]).replace(TABLE_PLACEHOLDER, tableName))
                }
            }
        }
    }

    private fun unescape(raw: String): String = raw
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
}

// --- SQLite helpers a nivel de archivo -------------------------------------

private fun Connection.exec(sql: String) {
    createStatement().use { statement -> statement.execute(sql) }
}

private fun Connection.query(sql: String): List<SnapshotRow> {
    createStatement().use { statement ->
        val results = statement.executeQuery(sql)
        val rows = mutableListOf<SnapshotRow>()
        while (results.next()) {
            rows += SnapshotRow(results)
        }
        return rows
    }
}

/**
 * Copia inmediata de la fila: el cursor original muere al cerrar el
 * statement, así que el snapshot guarda texto puro por etiqueta. Los NULL de
 * SQL se guardan como null para no confundirlos con cadenas vacías.
 */
private class SnapshotRow(source: ResultSet) {
    private val values: Map<String, String?> = buildMap {
        repeat(source.metaData.columnCount) { index ->
            val column = index + 1
            put(source.metaData.getColumnLabel(column).lowercase(), source.getObject(column)?.toString())
        }
    }

    fun getString(label: String): String =
        checkNotNull(values[label.lowercase()]) { "Columna desconocida o NULL: $label" }

    fun getInt(label: String): Int = values[label.lowercase()]?.toIntOrNull() ?: 0
}

private val TABLE_STATEMENT_REGEX =
    Regex("\"tableName\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private val INDEX_PAIR_REGEX =
    Regex("\"name\"\\s*:\\s*\"(index_[^\"]+)\"[\\s\\S]*?\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private val INDEX_NAME_REGEX = Regex("\"name\"\\s*:\\s*\"(index_[^\"]+)\"")
private const val TABLE_PLACEHOLDER = "\${TABLE_NAME}"
