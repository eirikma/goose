package goose

data class Note(val id: Long, val text: String)

/** Lagring av notater. */
interface NoteStore {
    suspend fun all(): List<Note>
    suspend fun add(text: String): Note
    suspend fun remove(id: Long)
}
