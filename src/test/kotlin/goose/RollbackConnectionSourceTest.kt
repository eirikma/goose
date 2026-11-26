package goose

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RollbackConnectionSourceTest {
    @Test
    fun `endringer fra en test er borte i neste test`() {
        withRollback { connections -> runBlocking { PostgresNoteStore(connections).add("skal rulles tilbake") } }

        withRollback { connections ->
            runBlocking { assertEquals(emptyList(), PostgresNoteStore(connections).all()) }
        }
    }

    @Test
    fun `feil i en transaksjon ruller bare tilbake den transaksjonen`() = withRollback { connections ->
        runBlocking {
            val store = PostgresNoteStore(connections)
            val kept = store.add("beholdes")
            assertFailsWith<IllegalStateException> {
                connections.transaction { c ->
                    c.prepareStatement("INSERT INTO notes(text) VALUES ('forkastes')").use { it.executeUpdate() }
                    error("feil midt i transaksjonen")
                }
            }
            assertEquals(listOf(kept), store.all())
        }
    }
}
