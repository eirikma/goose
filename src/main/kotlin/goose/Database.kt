package goose

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped

/** Databasen fra `docker compose up -d db`, brukt når DATABASE_URL ikke er satt. */
private const val LOCAL_DATABASE_URL = "postgres://goose:goose@localhost:5432/goose"

/** Én liten maskin med få samtidige brukere trenger ikke flere tilkoblinger. */
private const val MAX_POOL_SIZE = 3

fun databaseUrlFromEnvironment(): String = System.getenv("DATABASE_URL") ?: LOCAL_DATABASE_URL

/**
 * Kobler til Postgres med en tilkoblingspool, migrerer skjemaet og gir en [NoteStore].
 * Poolen lukkes når applikasjonen stopper.
 */
fun Application.postgresNoteStore(databaseUrl: String): NoteStore {
    val config = DatabaseConfig.fromUrl(databaseUrl)
    val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = config.jdbcUrl
            username = config.user
            password = config.password
            maximumPoolSize = MAX_POOL_SIZE
        }
    )
    monitor.subscribe(ApplicationStopped) { dataSource.close() }
    Migrations.apply(dataSource)
    return PostgresNoteStore(PooledConnectionSource(dataSource))
}
