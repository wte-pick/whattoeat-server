package com.rubp.whattoeat.server.deploy

import com.rubp.whattoeat.server.core.text.normalizeName
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.core.io.FileSystemResource
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import javax.sql.DataSource

private fun listSqlScripts(vendor: String): List<Path> {
    val dir = Path.of("deploy", "sql", "default-data", vendor)
    assertTrue(Files.isDirectory(dir)) { "Default data SQL directory does not exist: $dir" }
    return Files.list(dir).use { stream ->
        stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".sql") }
            .sorted(compareBy { it.fileName.toString() })
            .toList()
    }
}

class DefaultDataSqlParityTest {

    @Test
    fun mysqlAndPostgresDefaultDataScripts_shouldHaveMatchingNonEmptyFiles() {
        val mysqlScripts = listSqlScripts("mysql")
        val postgresScripts = listSqlScripts("postgresql")

        assertTrue(mysqlScripts.isNotEmpty()) { "No MySQL default data scripts found" }
        assertEquals(
            mysqlScripts.map { it.fileName.toString() },
            postgresScripts.map { it.fileName.toString() }
        )

        (mysqlScripts + postgresScripts).forEach { script ->
            val content = Files.readString(script, StandardCharsets.UTF_8)
            assertTrue(content.isNotBlank()) { "Default data script is blank: $script" }
        }
    }
}

@RepositoryIntegrationTest
abstract class DefaultDataSqlIntegrationTest(private val vendor: String) {

    @Autowired
    private lateinit var dataSource: DataSource

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    private val schemaExpr: String = when (vendor) {
        "mysql" -> "DATABASE()"
        "postgresql" -> "current_schema()"
        else -> error("Unsupported vendor: $vendor")
    }

    @Test
    fun defaultDataScripts_shouldExecuteIdempotentlyWithoutErrors() {
        val scripts = listSqlScripts(vendor)
        assertTrue(scripts.isNotEmpty()) { "No $vendor default data scripts found" }

        val tables = listBusinessTables()
        assertTrue(tables.isNotEmpty()) { "No business tables found in $vendor schema" }
        val normalizedNameTables = listTablesWithNormalizedName()

        val beforeCounts = readRowCounts(tables)

        executeScripts(scripts)
        val firstRunCounts = readRowCounts(tables)
        tables.forEach { table ->
            val before = beforeCounts.getValue(table)
            val after = firstRunCounts.getValue(table)
            assertTrue(after >= before) {
                "Expected table '$table' row count not to decrease for $vendor (before=$before, after=$after)"
            }
        }
        assertTrue(tables.any { firstRunCounts.getValue(it) > beforeCounts.getValue(it) }) {
            "Expected default data scripts to insert at least one row for $vendor"
        }
        verifyNormalizedNames(normalizedNameTables)

        executeScripts(scripts)
        val secondRunCounts = readRowCounts(tables)
        assertEquals(firstRunCounts, secondRunCounts)
    }

    private fun listBusinessTables(): List<String> =
        jdbcClient.sql(
            """
            SELECT table_name
            FROM information_schema.tables
            WHERE table_schema = $schemaExpr
              AND table_type = 'BASE TABLE'
              AND table_name <> 'flyway_schema_history'
            ORDER BY table_name
            """.trimIndent()
        ).query { rs, _ -> rs.getString(1) }.list()

    private fun listTablesWithNormalizedName(): List<String> =
        jdbcClient.sql(
            """
            SELECT c.table_name
            FROM information_schema.columns c
            JOIN information_schema.tables t
              ON t.table_schema = c.table_schema
              AND t.table_name = c.table_name
            WHERE c.table_schema = $schemaExpr
              AND t.table_type = 'BASE TABLE'
              AND c.column_name IN ('name', 'normalized_name')
              AND c.table_name <> 'flyway_schema_history'
            GROUP BY c.table_name
            HAVING COUNT(DISTINCT c.column_name) = 2
            ORDER BY c.table_name
            """.trimIndent()
        ).query { rs, _ -> rs.getString(1) }.list()

    private fun readRowCounts(tables: List<String>): Map<String, Long> =
        tables.associateWith { table ->
            requireTableIdentifier(table)
            jdbcClient.sql("SELECT COUNT(*) FROM $table")
                .query { rs, _ -> rs.getLong(1) }
                .single()
        }

    private fun verifyNormalizedNames(tables: List<String>) {
        tables.forEach { table ->
            requireTableIdentifier(table)
            val rows = jdbcClient.sql("SELECT name, normalized_name FROM $table")
                .query { rs, _ -> rs.getString("name") to rs.getString("normalized_name") }
                .list()
            rows.forEach { (name, normalizedName) ->
                assertEquals(name.normalizeName(), normalizedName) {
                    "normalized_name mismatch in table '$table' for name '$name'"
                }
            }
        }
    }

    private fun requireTableIdentifier(table: String) {
        require(TABLE_NAME_PATTERN.matches(table)) { "Unexpected table name: $table" }
    }

    private fun executeScripts(scripts: List<Path>) {
        val populator = ResourceDatabasePopulator().apply {
            setSqlScriptEncoding(StandardCharsets.UTF_8.name())
            scripts.forEach { addScript(FileSystemResource(it)) }
        }
        populator.execute(dataSource)
    }

    private companion object {
        private val TABLE_NAME_PATTERN = Regex("^[a-z_][a-z0-9_]*$")
    }
}

@Import(MySqlContainerConfig::class)
class MySqlDefaultDataSqlIntegrationTest : DefaultDataSqlIntegrationTest("mysql")

@Import(PostgresContainerConfig::class)
class PostgresDefaultDataSqlIntegrationTest : DefaultDataSqlIntegrationTest("postgresql")
