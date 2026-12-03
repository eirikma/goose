package goose

import org.postgresql.ds.PGSimpleDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import javax.sql.DataSource

/**
 * Delt testmiljø for hele testkjøringen: én gjenbrukbar Postgres-container som migreres med
 * Liquibase én gang. Tester får hver sin transaksjon via [withRollback], så de etterlater
 * ingen endringer.
 *
 * Containeren stoppes ikke etter testene. Mistenker du at den er forurenset, fjern den og kjør
 * testene på nytt:
 * `docker rm -f $(docker ps -q --filter label=org.testcontainers.hash --filter ancestor=postgres:17-alpine)`
 */
object TestEnvironment {
    private const val POSTGRES_PORT = 5432

    private val container: PostgreSQLContainer by lazy {
        PostgreSQLContainer("postgres:17-alpine").withReuse(true).apply { start() }
    }

    /** Hoveddatabasen i containeren, ferdig migrert. */
    val dataSource: DataSource by lazy { dataSourceFor(container.databaseName).also(Migrations::apply) }

    /** Hoveddatabasen som `DATABASE_URL`, slik produksjon får den. */
    val databaseUrl: String
        get() = "postgres://${container.username}:${container.password}@${container.host}:" +
            "${container.getMappedPort(POSTGRES_PORT)}/${container.databaseName}"

    /** En tilkoblingskilde til en annen database i samme container, for tester som ikke kan rulles tilbake. */
    fun dataSourceFor(database: String): DataSource = PGSimpleDataSource().apply {
        serverNames = arrayOf(container.host)
        portNumbers = intArrayOf(container.getMappedPort(POSTGRES_PORT))
        databaseName = database
        user = container.username
        password = container.password
    }

    fun rollbackTransaction(): RollbackConnectionSource = RollbackConnectionSource(dataSource.connection)
}

/** Kjører [test] mot den delte databasen og ruller tilbake alt den gjorde. */
fun <T> withRollback(test: (ConnectionSource) -> T): T = TestEnvironment.rollbackTransaction().use(test)
