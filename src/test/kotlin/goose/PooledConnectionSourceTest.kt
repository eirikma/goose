package goose

import kotlinx.coroutines.runBlocking
import java.sql.Connection
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Disse testene må committe for å bevise at det skjer, så de rydder opp etter seg selv. */
class PooledConnectionSourceTest {
    private val dataSource = TestEnvironment.dataSource
    private val connections = PooledConnectionSource(dataSource)
    private val marker = "PooledConnectionSourceTest"

    @AfterTest
    fun removeCommittedNotes() {
        dataSource.connection.use { c ->
            c.prepareStatement("DELETE FROM notes WHERE text = ?").use { it.setString(1, marker); it.executeUpdate() }
        }
    }

    @Test
    fun `vellykket transaksjon blir committet`() = runBlocking {
        connections.transaction(::insertMarker)
        assertEquals(1, committedMarkerCount())
    }

    @Test
    fun `feil i transaksjonen ruller den tilbake`() = runBlocking {
        assertFailsWith<IllegalStateException> {
            connections.transaction { c ->
                insertMarker(c)
                error("feil midt i transaksjonen")
            }
        }
        assertEquals(0, committedMarkerCount())
    }

    private fun insertMarker(c: Connection) {
        c.prepareStatement("INSERT INTO notes(text) VALUES (?)").use { it.setString(1, marker); it.executeUpdate() }
    }

    private fun committedMarkerCount(): Int = dataSource.connection.use { c ->
        c.prepareStatement("SELECT count(*) FROM notes WHERE text = ?").use { ps ->
            ps.setString(1, marker)
            ps.executeQuery().use { rs -> rs.next(); rs.getInt(1) }
        }
    }
}
