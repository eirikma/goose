package goose

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PostgresNoteStoreTest {
    @Test
    fun `nye notater listes i den rekkefølgen de ble lagt til`() = withRollback { connections ->
        runBlocking {
            val store = PostgresNoteStore(connections)
            val first = store.add("første")
            val second = store.add("andre")
            assertEquals(listOf(Note(first.id, "første"), Note(second.id, "andre")), store.all())
        }
    }

    @Test
    fun `fjernet notat er borte fra listen`() = withRollback { connections ->
        runBlocking {
            val store = PostgresNoteStore(connections)
            val removed = store.add("fjernes")
            val kept = store.add("beholdes")
            store.remove(removed.id)
            assertEquals(listOf(kept), store.all())
        }
    }

    @Test
    fun `id fra et slettet notat gjenbrukes ikke`() = withRollback { connections ->
        runBlocking {
            val store = PostgresNoteStore(connections)
            val removed = store.add("fjernes")
            store.remove(removed.id)
            val next = store.add("neste")
            assertTrue(next.id > removed.id, "ny id ${next.id} skulle vært større enn slettet id ${removed.id}")
        }
    }
}
