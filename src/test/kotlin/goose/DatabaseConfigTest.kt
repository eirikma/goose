package goose

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class DatabaseConfigTest {
    @Test
    fun `postgres-url blir jdbc-url med bruker og passord`() {
        assertEquals(
            DatabaseConfig("jdbc:postgresql://db.example:6543/goose", "goose", "hemmelig"),
            DatabaseConfig.fromUrl("postgres://goose:hemmelig@db.example:6543/goose"),
        )
    }

    @Test
    fun `postgresql-skjema godtas og port 5432 brukes når port mangler`() {
        assertEquals(
            DatabaseConfig("jdbc:postgresql://db.example:5432/goose", "goose", "hemmelig"),
            DatabaseConfig.fromUrl("postgresql://goose:hemmelig@db.example/goose"),
        )
    }

    @Test
    fun `parametre som sslmode beholdes`() {
        assertEquals(
            "jdbc:postgresql://db.example:5432/goose?sslmode=require",
            DatabaseConfig.fromUrl("postgres://goose:hemmelig@db.example/goose?sslmode=require").jdbcUrl,
        )
    }

    @Test
    fun `url-kodet passord dekodes`() {
        assertEquals("p@ss:ord/", DatabaseConfig.fromUrl("postgres://goose:p%40ss%3Aord%2F@db.example/goose").password)
    }

    @Test
    fun `pluss i passordet beholdes som pluss`() {
        assertEquals("a+b", DatabaseConfig.fromUrl("postgres://goose:a+b@db.example/goose").password)
    }

    @Test
    fun `url uten bruker og passord avvises`() {
        assertFailsWith<IllegalArgumentException> { DatabaseConfig.fromUrl("postgres://db.example/goose") }
    }

    @Test
    fun `url med annet skjema avvises`() {
        assertFailsWith<IllegalArgumentException> { DatabaseConfig.fromUrl("mysql://goose:hemmelig@db.example/goose") }
    }

    @Test
    fun `toString viser ikke passordet`() {
        assertFalse("hemmelig" in DatabaseConfig("jdbc:postgresql://db.example:5432/goose", "goose", "hemmelig").toString())
    }
}
