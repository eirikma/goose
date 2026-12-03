package goose

import java.sql.Connection
import javax.sql.DataSource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Liquibase committer selv, så disse testene kan ikke rulles tilbake. De bruker en egen
 * database i den delte containeren, som opprettes før og slettes etter hver test.
 */
class MigrationsTest {
    private val scratchDatabase = "goose_migrations_test"
    private val scratch: DataSource by lazy { TestEnvironment.dataSourceFor(scratchDatabase) }

    @BeforeTest
    fun createScratchDatabase() {
        dropScratchDatabase()
        admin("CREATE DATABASE $scratchDatabase")
    }

    @AfterTest
    fun dropScratchDatabase() = admin("DROP DATABASE IF EXISTS $scratchDatabase WITH (FORCE)")

    @Test
    fun `tom database får notes-tabellen`() {
        Migrations.apply(scratch)
        assertEquals(listOf("notes"), scratch.connection.use(::applicationTables))
    }

    @Test
    fun `ny kjøring på oppdatert database endrer ingenting`() {
        Migrations.apply(scratch)
        val afterFirstRun = scratch.connection.use(::appliedChangeSets)
        Migrations.apply(scratch)
        assertEquals(afterFirstRun, scratch.connection.use(::appliedChangeSets))
    }

    private fun admin(sql: String) {
        TestEnvironment.dataSource.connection.use { c -> c.createStatement().use { it.execute(sql) } }
    }

    private fun applicationTables(c: Connection): List<String> = c.createStatement().use { st ->
        st.executeQuery(
            """
            SELECT table_name FROM information_schema.tables
            WHERE table_schema = 'public' AND table_name NOT LIKE 'databasechangelog%'
            ORDER BY table_name
            """.trimIndent()
        ).use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } }
    }

    private fun appliedChangeSets(c: Connection): List<String> = c.createStatement().use { st ->
        st.executeQuery("SELECT id, md5sum, dateexecuted FROM databasechangelog ORDER BY orderexecuted")
            .use { rs -> buildList { while (rs.next()) add("${rs.getString(1)} ${rs.getString(2)} ${rs.getString(3)}") } }
    }
}
