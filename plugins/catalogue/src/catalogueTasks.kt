package catalogue

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.COPY_ATTRIBUTES
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.moveTo
import kotlin.io.path.name
import kotlin.io.path.outputStream
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction

@TaskAction
fun packFixture(@Input fixtureFolder: Path, @Output releaseFolder: Path) {
  releaseFolder.empty()
  ZipOutputStream(releaseFolder.resolve("fixture.zip").outputStream()).use { zip ->
    fixtureFolder.listDirectoryEntries().forEach { file ->
      zip.putNextEntry(ZipEntry(file.name))
      Files.copy(file, zip)
    }
  }
}

@TaskAction(ExecutionAvoidance.Disabled)
fun chooseRelease(@Input fixtureReleaseFolder: Path, @Output releaseFolder: Path) {
  val localZip = environmentVariable("DMD_ZIP")?.let(::Path)
  val trudKey = environmentVariable("TRUD_API_KEY")
  localZip?.requireZipOutside(releaseFolder)
  releaseFolder.empty()
  when {
    localZip != null -> copyUnchanged(localZip, releaseFolder)
    trudKey != null -> download(trudKey, releaseFolder)
    else -> copyUnchanged(archiveIn(fixtureReleaseFolder), releaseFolder)
  }
}

@TaskAction
fun writeCatalogue(@Input releaseFolder: Path, @Output resourceFolder: Path) {
  val archive = archiveIn(releaseFolder)
  val output = resourceFolder.resolve("catalogue.tsv").toFile()
  generateCatalogue(archive.toFile(), output).describe(archive.name, output).forEach(::println)
}

private fun environmentVariable(name: String) = System.getenv(name)?.takeIf(String::isNotBlank)

private fun archiveIn(releaseFolder: Path) = releaseFolder.listDirectoryEntries().single()

private fun Path.requireZipOutside(releaseFolder: Path) {
  require(isRegularFile()) { "There is no dm+d ZIP at $this" }
  require(!releaseFolder.exists() || !toRealPath().startsWith(releaseFolder.toRealPath())) {
    "Each build empties the folder of the dm+d ZIP at $this. Copy the ZIP to another folder and set DMD_ZIP to the copy."
  }
}

private fun copyUnchanged(archive: Path, releaseFolder: Path) {
  archive.copyTo(releaseFolder.resolve(archive.name), COPY_ATTRIBUTES)
}

private fun download(trudKey: String, releaseFolder: Path) {
  val download = releaseFolder.resolve("download")
  val release = fetchLatest(trudKey, download.toFile())
  download.moveTo(releaseFolder.resolve(release))
}

@OptIn(ExperimentalPathApi::class)
private fun Path.empty() {
  deleteRecursively()
  createDirectories()
}
