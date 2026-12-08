package com.panamatrip.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

/**
 * Prueba JVM de la migración v8 → v9 contra una base de datos SQLite real:
 * monta el esquema tal como lo declara `8.json`, ejecuta las sentencias de
 * `MIGRATION_8_9` y verifica que la tabla `comment_likes` nace con la PK
 * compuesta correcta y que los comentarios persistidos con el chip viejo
 * `LOW_HANGING_BRANCHES` ("ramas bajas") se leen como `LANDSLIDE` ("derrumbe").
 */
class Migration8To9Test {

    @Test
    fun `migrar de v8 a v9 crea comment_likes y renombra el chip de via`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            // 1. Esquema v8 exacto, leído del JSON exportado por Room.
            val v8Schema = schemaJson(version = 8)
            val v8Statements = tableStatements(v8Schema)
            assertTrue("8.json debe declarar todas las tablas v8", v8Statements.size >= 15)
            v8Statements.forEach { (tableName, createSql) ->
                connection.execV9(createSql.replace(TABLE_PLACEHOLDER_9, tableName))
            }
            indexStatements(v8Schema).forEach(connection::execV9)

            // 2. Comentarios reales con el chip viejo y con uno que no cambia.
            seedV8Comments(connection)

            // 3. La migración, con las mismas sentencias que corre Room.
            PanamaTripDatabase.MIGRATION_8_9_STATEMENTS.forEach(connection::execV9)

            // 4. `comment_likes` existe con PK compuesta exacta.
            val tableCount = connection.queryV9(
                "SELECT COUNT(*) AS total FROM sqlite_master " +
                    "WHERE type = 'table' AND name = 'comment_likes'",
            ).single().getInt("total")
            assertEquals(1, tableCount)

            val columns = connection.queryV9("PRAGMA table_info(`comment_likes`)")
            assertEquals(3, columns.size)
            val byName = columns.associateBy { it.getString("name") }
            assertEquals("TEXT", byName.getValue("commentId").getString("type"))
            assertEquals("TEXT", byName.getValue("authorName").getString("type"))
            assertEquals("INTEGER", byName.getValue("createdAt").getString("type"))
            val pkColumns = columns.filter { it.getInt("pk") > 0 }.map { it.getString("name") }
            assertEquals(setOf("commentId", "authorName"), pkColumns.toSet())
            assertEquals(2, pkColumns.size)

            // 5. Un like por autor por comentario: repetir autor revienta la PK.
            connection.execV9(
                "INSERT INTO comment_likes (commentId, authorName, createdAt) " +
                    "VALUES ('c-1', 'Lázaro', 1700000000000)",
            )
            connection.execV9(
                "INSERT INTO comment_likes (commentId, authorName, createdAt) " +
                    "VALUES ('c-1', 'Carla', 1700000000001)",
            )
            val likes = connection.queryV9("SELECT commentId, authorName FROM comment_likes")
            assertEquals(2, likes.size)

            var duplicateRejected = false
            try {
                connection.execV9(
                    "INSERT INTO comment_likes (commentId, authorName, createdAt) " +
                        "VALUES ('c-1', 'Lázaro', 1700000000002)",
                )
            } catch (expected: java.sql.SQLException) {
                duplicateRejected = true
            }
            assertTrue("La PK compuesta debe rechazar el like duplicado", duplicateRejected)

            // 6. El chip viejo desaparece y nace como derrumbe; el que no cambia sigue.
            val renamed = connection.queryV9(
                "SELECT id, terrainStatus FROM comments ORDER BY id ASC",
            )
            assertEquals(2, renamed.size)
            assertEquals(
                "LANDSLIDE",
                renamed.first { it.getString("id") == "c-viejo" }.getString("terrainStatus"),
            )
            assertEquals(
                "ROAD_CLEAR",
                renamed.first { it.getString("id") == "c-ok" }.getString("terrainStatus"),
            )
        }
    }

    // --- Utilidades -------------------------------------------------------

    private fun seedV8Comments(connection: Connection) {
        listOf(
            "c-viejo" to "LOW_HANGING_BRANCHES",
            "c-ok" to "ROAD_CLEAR",
        ).forEach { (id, terrain) ->
            connection.execV9(
                "INSERT INTO comments (id, postId, authorName, body, terrainStatus, createdAt) " +
                    "VALUES ('$id', 'post-x', 'Carla Méndez', 'texto', '$terrain', 1690000000000)",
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
        TABLE_STATEMENT_REGEX_9.findAll(schema)
            .map { match ->
                val tableName = match.groupValues[1]
                val createSql = unescape(match.groupValues[2])
                tableName to createSql
            }
            .distinctBy { it.first }
            .toList()

    /** Índices por entidad, igual que en la prueba 7→8. */
    private fun indexStatements(schema: String): List<String> {
        val entityMatches = TABLE_STATEMENT_REGEX_9.findAll(schema).toList()
        return buildList {
            entityMatches.forEachIndexed { position, match ->
                val tableName = match.groupValues[1]
                val bodyEnd = entityMatches.getOrNull(position + 1)?.range?.first ?: schema.length
                val entityBody = schema.substring(match.range.last + 1, bodyEnd)
                INDEX_PAIR_REGEX_9.findAll(entityBody).forEach { indexMatch ->
                    add(unescape(indexMatch.groupValues[2]).replace(TABLE_PLACEHOLDER_9, tableName))
                }
            }
        }
    }

    private fun unescape(raw: String): String = raw
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
}

// --- SQLite helpers a nivel de archivo (sufijo propio: no chocar con 7→8) ---

private fun Connection.execV9(sql: String) {
    createStatement().use { statement -> statement.execute(sql) }
}

private fun Connection.queryV9(sql: String): List<SnapshotRow9> {
    createStatement().use { statement ->
        val results = statement.executeQuery(sql)
        val rows = mutableListOf<SnapshotRow9>()
        while (results.next()) {
            rows += SnapshotRow9(results)
        }
        return rows
    }
}

/** Copia inmediata de la fila: el cursor muere al cerrar el statement. */
private class SnapshotRow9(source: ResultSet) {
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

private val TABLE_STATEMENT_REGEX_9 =
    Regex("\"tableName\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private val INDEX_PAIR_REGEX_9 =
    Regex("\"name\"\\s*:\\s*\"(index_[^\"]+)\"[\\s\\S]*?\"createSql\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
private const val TABLE_PLACEHOLDER_9 = "\${TABLE_NAME}"
