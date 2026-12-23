package com.panamatrip.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * Prueba JVM de la migración v9 → v10 contra una base de datos SQLite real:
 * monta el esquema tal como lo declara `9.json`, ejecuta las sentencias de
 * `MIGRATION_9_10` y verifica que las rutas de referencia nacen con los
 * DEFAULT exactos que KSP exporta en `10.json`, la FK CASCADE de sus puntos
 * y la semántica de la promoción REFERENCE → GPS_VERIFIED.
 */
class Migration9To10Test {

    @Test
    fun `migrar de v9 a v10 crea reference_routes con defaults y fk cascade`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            // 1. Esquema v9 exacto, leído del JSON exportado por Room.
            val v9Schema = schemaJson(version = 9)
            val v9Statements = tableStatements(v9Schema)
            assertTrue("9.json debe declarar todas las tablas v9", v9Statements.size >= 16)
            v9Statements.forEach { (tableName, createSql) ->
                connection.execV10(createSql.replace(TABLE_PLACEHOLDER_10, tableName))
            }
            indexStatements(v9Schema).forEach(connection::execV10)

            // 2. La migración, con las mismas sentencias que corre Room.
            PanamaTripDatabase.MIGRATION_9_10_STATEMENTS.forEach(connection::execV10)

            // 3. `reference_routes` existe con sus seis columnas y PK autogenerada.
            val routes = connection.queryV10("PRAGMA table_info(`reference_routes`)")
            assertEquals(6, routes.size)
            val byName = routes.associateBy { it.getString("name") }
            assertEquals("INTEGER", byName.getValue("id").getString("type"))
            assertEquals("TEXT", byName.getValue("destinationId").getString("type"))
            assertEquals("TEXT", byName.getValue("name").getString("type"))
            assertEquals("TEXT", byName.getValue("status").getString("type"))
            assertEquals("REAL", byName.getValue("distanceMeters").getString("type"))
            assertEquals("INTEGER", byName.getValue("createdAt").getString("type"))
            assertEquals("id", routes.single { it.getInt("pk") > 0 }.getString("name"))

            // 4. DEFAULT idénticos a los que KSP exporta en 10.json.
            assertEquals(
                "El DEFAULT de status debe copiar 10.json tal cual",
                "'REFERENCE'",
                byName.getValue("status").getString("dflt_value"),
            )
            assertEquals(
                "El DEFAULT de distanceMeters debe copiar 10.json tal cual",
                "0.0",
                byName.getValue("distanceMeters").getString("dflt_value"),
            )

            // 5. Los puntos cuelgan de la ruta con FK CASCADE.
            val points = connection.queryV10("PRAGMA table_info(`reference_route_points`)")
            assertEquals(5, points.size)
            val foreignKeys = connection.queryV10(
                "PRAGMA foreign_key_list(`reference_route_points`)",
            )
            val fk = foreignKeys.single()
            assertEquals("reference_routes", fk.getString("table"))
            assertEquals("routeId", fk.getString("from"))
            assertEquals("id", fk.getString("to"))
            assertEquals("CASCADE", fk.getString("on_delete"))

            // 6. Alta de ruta + puntos sin declarar status/distancia: usa los DEFAULT.
            connection.execV10(
                "INSERT INTO reference_routes (destinationId, name, createdAt) " +
                    "VALUES ('la-silampa', 'Filo principal', 1700000000000)",
            )
            val routeId = connection.queryV10("SELECT id FROM reference_routes").single().getInt("id")
            connection.execV10(
                "INSERT INTO reference_route_points (routeId, sequence, lat, lon) " +
                    "VALUES ($routeId, 0, 8.47206, -80.90034)",
            )
            connection.execV10(
                "INSERT INTO reference_route_points (routeId, sequence, lat, lon) " +
                    "VALUES ($routeId, 1, 8.46459, -80.92072)",
            )
            val seeded = connection.queryV10(
                "SELECT status, distanceMeters FROM reference_routes WHERE id = $routeId",
            ).single()
            assertEquals("REFERENCE", seeded.getString("status"))
            assertEquals(0.0, seeded.getInt("distanceMeters").toDouble(), 0.0)

            // 7. Borrar la ruta arrastra sus puntos (FK activada para la prueba).
            connection.execV10("PRAGMA foreign_keys = ON")
            connection.execV10("DELETE FROM reference_routes WHERE id = $routeId")
            val orphanPoints = connection.queryV10(
                "SELECT COUNT(*) AS total FROM reference_route_points",
            ).single().getInt("total")
            assertEquals("La FK CASCADE debe borrar los puntos con la ruta", 0, orphanPoints)
        }
    }

    @Test
    fun `la promocion solo confirma rutas reference del mismo destino`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            PanamaTripDatabase.MIGRATION_9_10_STATEMENTS.forEach(connection::execV10)

            connection.execV10(
                "INSERT INTO reference_routes (destinationId, name, status, distanceMeters, createdAt) " +
                    "VALUES ('la-silampa', 'Aproximada', 'REFERENCE', 0.0, 1700000000000)",
            )
            connection.execV10(
                "INSERT INTO reference_routes (destinationId, name, status, distanceMeters, createdAt) " +
                    "VALUES ('la-silampa', 'Ya verificada', 'GPS_VERIFIED', 100.0, 1700000000001)",
            )
            connection.execV10(
                "INSERT INTO reference_routes (destinationId, name, status, distanceMeters, createdAt) " +
                    "VALUES ('cerro-picacho', 'De otro destino', 'REFERENCE', 50.0, 1700000000002)",
            )

            // La misma sentencia que corre el DAO al guardar un track terminado.
            connection.execV10(
                "UPDATE reference_routes SET status = 'GPS_VERIFIED' " +
                    "WHERE destinationId = 'la-silampa' AND status = 'REFERENCE'",
            )

            val rows = connection.queryV10(
                "SELECT destinationId, name, status FROM reference_routes ORDER BY name",
            )
            assertEquals(3, rows.size)
            assertEquals(
                "GPS_VERIFIED",
                rows.first { it.getString("name") == "Aproximada" }.getString("status"),
            )
            assertEquals(
                "GPS_VERIFIED",
                rows.first { it.getString("name") == "Ya verificada" }.getString("status"),
            )
            assertEquals(
                "REFERENCE",
                rows.first { it.getString("name") == "De otro destino" }.getString("status"),
            )
        }
    }

    // --- Utilidades -------------------------------------------------------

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
        TABLE_STATEMENT_REGEX_10.findAll(schema)
            .map { match ->
                val tableName = match.groupValues[1]
                val createSql = unescape(match.groupValues[2])
                tableName to createSql
            }
            .distinctBy { it.first }
            .toList()

    /** Índices por entidad, igual que en las pruebas 7→8 y 8→9. */
    private fun indexStatements(schema: String): List<String> {
        val entityMatches = TABLE_STATEMENT_REGEX_10.findAll(schema).toList()
        return buildList {
            entityMatches.forEachIndexed { position, match ->
                val tableName = match.groupValues[1]
                val bodyEnd = entityMatches.getOrNull(position + 1)?.range?.first ?: schema.length
                val entityBody = schema.substring(match.range.last + 1, bodyEnd)
                INDEX_PAIR_REGEX_10.findAll(entityBody).forEach { indexMatch ->
                    add(unescape(indexMatch.groupValues[2]).replace(TABLE_PLACEHOLDER_10, tableName))
                }
            }
        }
    }

    private fun unescape(raw: String): String = raw
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
}

// --- SQLite helpers a nivel de archivo (sufijo propio: no chocar con 8→9) ---

private fun Connection.execV10(sql: String) {
    createStatement().use { statement -> statement.execute(sql) }
}

private fun Connection.queryV10(sql: String): List<SnapshotRow10> {
    createStatement().use { statement ->
        val results = statement.executeQuery(sql)
        val rows = mutableListOf<SnapshotRow10>()
        while (results.next()) {
            rows += SnapshotRow10(results)
        }
        return rows
    }
}

/** Copia inmediata de la fila: el cursor muere al cerrar el statement. */
private class SnapshotRow10(source: java.sql.ResultSet) {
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

private val TABLE_STATEMENT_REGEX_10 =
    Regex("\"tableName\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private val INDEX_PAIR_REGEX_10 =
    Regex("\"name\"\\s*:\\s*\"(index_[^\"]+)\"[\\s\\S]*?\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private const val TABLE_PLACEHOLDER_10 = "\${TABLE_NAME}"
