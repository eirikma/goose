package goose

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * JDBC-innstillingene for databasen, utledet fra en `DATABASE_URL` på formen
 * `postgres://bruker:passord@vert:port/database?parametre` (slik `fly mpg attach` setter den).
 */
data class DatabaseConfig(val jdbcUrl: String, val user: String, val password: String) {

    override fun toString(): String = "DatabaseConfig(jdbcUrl=$jdbcUrl, user=$user, password=***)"

    companion object {
        private val schemes = setOf("postgres", "postgresql")
        private const val DEFAULT_PORT = 5432

        fun fromUrl(url: String): DatabaseConfig {
            val uri = URI(url)
            require(uri.scheme in schemes) { "DATABASE_URL må starte med postgres:// eller postgresql://, var: ${uri.scheme}://" }
            val userInfo = requireNotNull(uri.rawUserInfo) { "DATABASE_URL mangler bruker og passord" }
            val (user, password) = userInfo.split(":", limit = 2)
                .map(::decode)
                .also { require(it.size == 2) { "DATABASE_URL mangler passord for bruker ${it.first()}" } }
            val port = uri.port.takeIf { it != -1 } ?: DEFAULT_PORT
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()
            return DatabaseConfig("jdbc:postgresql://${uri.host}:$port${uri.rawPath}$query", user, password)
        }

        /** URLDecoder følger skjema-koding der `+` er mellomrom. I en URL er `+` bare `+`. */
        private fun decode(part: String): String = URLDecoder.decode(part.replace("+", "%2B"), StandardCharsets.UTF_8)
    }
}
