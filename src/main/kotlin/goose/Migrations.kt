package goose

import liquibase.Scope
import liquibase.command.CommandScope
import liquibase.command.core.UpdateCommandStep
import liquibase.command.core.helpers.DbUrlConnectionArgumentsCommandStep
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import javax.sql.DataSource

/** Bringer databaseskjemaet à jour med Liquibase-changeloggen i `db/changelog`. */
object Migrations {
    private const val MASTER_CHANGELOG = "db/changelog/db-changelog-master.xml"

    fun apply(dataSource: DataSource) {
        dataSource.connection.use { c ->
            val database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(JdbcConnection(c))
            Scope.child(scopeValues()) {
                CommandScope(*UpdateCommandStep.COMMAND_NAME)
                    .addArgumentValue(DbUrlConnectionArgumentsCommandStep.DATABASE_ARG, database)
                    .addArgumentValue(UpdateCommandStep.CHANGELOG_FILE_ARG, MASTER_CHANGELOG)
                    .execute()
            }
        }
    }

    /** Ingen bruksstatistikk skal sendes til Liquibase sine servere. */
    private fun scopeValues(): Map<String, Any> = mapOf(
        Scope.Attr.resourceAccessor.name to ClassLoaderResourceAccessor(Migrations::class.java.classLoader),
        "liquibase.analytics.enabled" to false,
    )
}
