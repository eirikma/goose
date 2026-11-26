package goose

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection

/**
 * Én tilkobling som aldri committer: alt rulles tilbake når kilden lukkes. Hver transaksjon er
 * et savepoint, så en feil ruller bare tilbake sin egen del, som i produksjon.
 */
class RollbackConnectionSource(private val connection: Connection) : ConnectionSource, AutoCloseable {
    init {
        connection.autoCommit = false
    }

    override suspend fun <T> transaction(block: (Connection) -> T): T = withContext(Dispatchers.IO) {
        synchronized(connection) {
            val savepoint = connection.setSavepoint()
            try {
                block(connection).also { connection.releaseSavepoint(savepoint) }
            } catch (e: Throwable) {
                connection.rollback(savepoint)
                throw e
            }
        }
    }

    override fun close() = connection.use { it.rollback() }
}
