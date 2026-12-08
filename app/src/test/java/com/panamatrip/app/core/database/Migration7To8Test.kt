package com.panamatrip.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

/**
 * Prueba JVM de la migración v7 → v8 contra una base de datos SQLite real:
 * monta el esquema tal como lo declara `7.json`, ejecuta las sentencias de
 * `MIGRATION_7_8` y verifica que la columna `activity` de `tracks` nace con
 * el DEFAULT exacto que espera Room. Regresión del patrón v6→v7: un DEFAULT
 * que no coincida con el schema JSON revienta la validación post-migración.
 */
class Migration7To8Test {

    @Test
    fun `migrar de v7 a v8 agrega activity con default caminata`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            // 1. Esquema v7 exacto, leído del JSON exportado por Room.
            val v7Schema = schemaJson(version = 7)
            val v7Statements = tableStatements(v7Schema)
            assertTrue("7.json debe declarar todas las tablas v7", v7Statements.size >= 15)
            v7Statements.forEach { (tableName, createSql) ->
                connection.execV8(createSql.replace(TABLE_PLACEHOLDER_8, tableName))
            }
            indexStatements(v7Schema).forEach(connection::execV8)

            // 2. Datos reales que no se pueden perder: historial cerrado y huérfanos.
            seedV7UserData(connection)

            // 3. La migración, con las mismas sentencias que corre Room.
            PanamaTripDatabase.MIGRATION_7_8_STATEMENTS.forEach(connection::execV8)

            // 4. `activity` nace con DEFAULT 'CAMINATA', tal como lo exige 8.json.
            val activityRow = connection
                .queryV8("PRAGMA table_info(`tracks`)")
                .first { it.getString("name") == "activity" }
            assertEquals("TEXT", activityRow.getString("type"))
            assertEquals("'CAMINATA'", activityRow.getString("dflt_value"))

            // 5. Los tracks existentes se leen sin excepción y nacen como caminata.
            val tracks = connection.queryV8(
                "SELECT id, distanceMeters, status, activity FROM tracks " +
                    "WHERE status = 'COMPLETED' ORDER BY startedAt ASC",
            )
            assertEquals(2, tracks.size)
            tracks.forEach { assertEquals("CAMINATA", it.getString("activity")) }
            val resumable = connection.queryV8(
                "SELECT id, activity FROM tracks WHERE status = 'IN_PROGRESS'",
            )
            assertEquals(1, resumable.size)
            assertEquals("CAMINATA", resumable.single().getString("activity"))

            // 6. La columna se reemplaza sin default explícito en el INSERT.
            connection.execV8(
                "INSERT INTO tracks (id, destinationId, destinationName, startedAt, finishedAt, " +
                    "distanceMeters, activeDurationMillis, averageSpeedKmh, elevationGainMeters, " +
                    "pointCount, status, validWalkingDistanceMeters, stepCount, evidenceAvailable) " +
                    "VALUES ('track-4', NULL, NULL, 1700000000000, 0, 0, 0, 0.0, 0, 0, " +
                    "'IN_PROGRESS', 0, 0, 0)",
            )
            assertEquals(
                "CAMINATA",
                connection.queryV8("SELECT activity FROM tracks WHERE id = 'track-4'")
                    .single()
                    .getString("activity"),
            )
        }
    }

    @Test
    fun `el default declarado coincide con el schema 8 que genera room`() {
        val v8Schema = schemaJson(version = 8)
        val createSql = tableStatements(v8Schema)
            .first { (tableName, _) -> tableName == "tracks" }
            .second
        val expected = "ALTER TABLE `tracks` ADD COLUMN `activity` TEXT NOT NULL DEFAULT 'CAMINATA'"
        // Room valida la columna reconstruida exacta: el ALTER y el CREATE deben concordar.
        val alterColumn = expected.substringAfterLast("ADD COLUMN ")
        assertTrue("El schema 8.json debe declarar $alterColumn", createSql.contains(alterColumn))
    }

    // --- Utilidades -------------------------------------------------------

    private fun seedV7UserData(connection: Connection) {
        listOf(
            "track-1" to "COMPLETED",
            "track-2" to "COMPLETED",
            "track-3" to "IN_PROGRESS",
        ).forEach { (id, status) ->
            connection.execV8(
                "INSERT INTO tracks (id, destinationId, destinationName, startedAt, finishedAt, " +
                    "distanceMeters, activeDurationMillis, averageSpeedKmh, elevationGainMeters, " +
                    "pointCount, status, validWalkingDistanceMeters, stepCount, evidenceAvailable) " +
                    "VALUES ('$id', 'volcan', 'Volcán Barú', 1690000000000, 1690003600000, 5000, " +
                    "3600000, 5.0, 300, 60, '$status', 5000, 6000, 1)",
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
        TABLE_STATEMENT_REGEX_8.findAll(schema)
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
        val entityMatches = TABLE_STATEMENT_REGEX_8.findAll(schema).toList()
        return buildList {
            entityMatches.forEachIndexed { position, match ->
                val tableName = match.groupValues[1]
                val bodyEnd = entityMatches.getOrNull(position + 1)?.range?.first ?: schema.length
                val entityBody = schema.substring(match.range.last + 1, bodyEnd)
                INDEX_PAIR_REGEX_8.findAll(entityBody).forEach { indexMatch ->
                    add(unescape(indexMatch.groupValues[2]).replace(TABLE_PLACEHOLDER_8, tableName))
                }
            }
        }
    }

    private fun unescape(raw: String): String = raw
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
}

// --- SQLite helpers a nivel de archivo (sufijo propio: no chocar con 6→7) ---

private fun Connection.execV8(sql: String) {
    createStatement().use { statement -> statement.execute(sql) }
}

private fun Connection.queryV8(sql: String): List<SnapshotRow8> {
    createStatement().use { statement ->
        val results = statement.executeQuery(sql)
        val rows = mutableListOf<SnapshotRow8>()
        while (results.next()) {
            rows += SnapshotRow8(results)
        }
        return rows
    }
}

/**
 * Copia inmediata de la fila: el cursor original muere al cerrar el
 * statement, así que el snapshot guarda texto puro por etiqueta. Los NULL de
 * SQL se guardan como null para no confundirlos con cadenas vacías.
 */
private class SnapshotRow8(source: ResultSet) {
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

private val TABLE_STATEMENT_REGEX_8 =
    Regex("\"tableName\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private val INDEX_PAIR_REGEX_8 =
    Regex("\"name\"\\s*:\\s*\"(index_[^\"]+)\"[\\s\\S]*?\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private const val TABLE_PLACEHOLDER_8 = "\${TABLE_NAME}"
