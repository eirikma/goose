package goose

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import javax.sql.DataSource

/** Kjører databasearbeid i én transaksjon. JDBC er blokkerende, så arbeidet kjøres på Dispatchers.IO. */
interface ConnectionSource {
    suspend fun <T> transaction(block: (Connection) -> T): T
}

/** Låner en tilkobling fra [dataSource] per transaksjon, committer ved suksess og ruller tilbake ved feil. */
class PooledConnectionSource(private val dataSource: DataSource) : ConnectionSource {
    override suspend fun <T> transaction(block: (Connection) -> T): T = withContext(Dispatchers.IO) {
        dataSource.connection.use { c ->
            c.autoCommit = false
            try {
                block(c).also { c.commit() }
            } catch (e: Throwable) {
                c.rollback()
                throw e
            }
        }
    }
}
