package catalogue

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
abstract class GenerateCatalogue : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val archive: RegularFileProperty

  @get:OutputDirectory
  abstract val destination: DirectoryProperty

  @TaskAction
  fun generate() {
    generateCatalogue(archive.get().asFile, destination.file("catalogue.tsv").get().asFile)
  }
}
