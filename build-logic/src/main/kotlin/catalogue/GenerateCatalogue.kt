package catalogue

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "A weekly release must not enter a shared build cache")
abstract class GenerateCatalogue : DefaultTask() {
  @get:InputFile @get:Optional abstract val archive: RegularFileProperty
  @get:OutputDirectory abstract val destination: DirectoryProperty

  init {
    outputs.upToDateWhen { archive.isPresent }
  }

  @TaskAction
  fun generate() {
    val source = archive.orNull?.asFile ?: temporaryDir.resolve("release.zip")
    val release = if (archive.isPresent) source.name else fetchLatest(checkNotNull(System.getenv("TRUD_API_KEY")), source)
    val output = destination.file("catalogue.tsv").get().asFile
    val report = generateCatalogue(source, output)
    logger.lifecycle("Catalogue: ${report.size} entries, ${output.length()} bytes, dm+d $release")
    report.lines().forEach { logger.lifecycle("  $it") }
  }
}
