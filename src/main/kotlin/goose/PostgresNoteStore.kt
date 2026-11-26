package goose

/** Notater lagret i Postgres. Hver operasjon er én transaksjon fra [connections]. */
class PostgresNoteStore(private val connections: ConnectionSource) : NoteStore {

    override suspend fun all(): List<Note> = connections.transaction { c ->
        c.prepareStatement("SELECT id, text FROM notes ORDER BY id").use { ps ->
            ps.executeQuery().use { rs ->
                buildList { while (rs.next()) add(Note(rs.getLong(1), rs.getString(2))) }
            }
        }
    }

    override suspend fun add(text: String): Note = connections.transaction { c ->
        c.prepareStatement("INSERT INTO notes(text) VALUES (?) RETURNING id").use { ps ->
            ps.setString(1, text)
            ps.executeQuery().use { rs -> rs.next(); Note(rs.getLong(1), text) }
        }
    }

    override suspend fun remove(id: Long) {
        connections.transaction { c ->
            c.prepareStatement("DELETE FROM notes WHERE id = ?").use { ps ->
                ps.setLong(1, id)
                ps.executeUpdate()
            }
        }
    }
}
