package dev.marzahn.tabs.logic.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class RoomSchemaFile(
  val database: RoomSchemaDatabase,
)

@Serializable
private data class RoomSchemaDatabase(
  val entities: List<RoomSchemaEntity>,
  val setupQueries: List<String> = emptyList(),
)

@Serializable
private data class RoomSchemaEntity(
  val tableName: String,
  val createSql: String,
  val indices: List<RoomSchemaIndex> = emptyList(),
)

@Serializable
private data class RoomSchemaIndex(
  val createSql: String,
)

private val json = Json { ignoreUnknownKeys = true }

internal fun createDatabaseOfVersion(version: Int, file: File, store: SQLiteConnection.() -> Unit) {
  val schemaStatements = parseSchemaSqlStatements(locateSchemaFile(version).readText())
  BundledSQLiteDriver().open(file.absolutePath).use { connection ->
    schemaStatements.forEach(connection::execSQL)
    connection.execSQL("PRAGMA user_version = $version")
    connection.store()
  }
}

private fun locateSchemaFile(version: Int): File {
  val relative = "schemas/dev.marzahn.tabs.logic.database.TabsDatabase/$version.json"
  val candidates = listOf(File(relative), File("sharedLogic/$relative"))
  return requireNotNull(candidates.firstOrNull { it.isFile }) {
    "Exported schema $version not found"
  }
}

private fun parseSchemaSqlStatements(schemaJson: String): List<String> {
  val parsed = json.decodeFromString<RoomSchemaFile>(schemaJson)
  return buildList {
    for (entity in parsed.database.entities) {
      add(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
      for (index in entity.indices) {
        add(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
      }
    }
    addAll(parsed.database.setupQueries)
  }
}
