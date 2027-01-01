package nointernet

import java.io.File
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.isRegularFile
import kotlin.io.path.pathString
import kotlin.io.path.readText
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction

private const val RUNTIME_OF_THE_OUTER_CLI = "KOTLIN_CLI_RUNTIME"

@TaskAction(ExecutionAvoidance.Disabled)
fun verifyNoInternetPermission(
  @Input(inferTaskDependency = false) projectFolder: Path,
  app: String,
  variants: List<String>,
  @Output manifestBuildFolder: Path,
) {
  val manifestTasks = variants.associateWith { "prepareAndroid${it.replaceFirstChar(Char::uppercase)}" }
  mergeManifestsAnew(projectFolder, manifestTasks.values.map { ":$app:$it" }, manifestBuildFolder)

  val mergedManifests = manifestTasks.mapValues { (_, task) ->
    manifestBuildFolder.resolve("tasks/_${app}_$task/AndroidManifest.xml")
  }
  val missing = mergedManifests.filterValues { !it.isRegularFile() }
  check(missing.isEmpty()) { "$app has no merged manifest for ${missing.keys.joinToString()} at ${missing.values}" }

  val offending = mergedManifests.filterValues { declaresInternetPermission(it.readText()) }.keys
  check(offending.isEmpty()) {
    "The merged manifest of $app for ${offending.joinToString()} declares the forbidden permission $INTERNET_PERMISSION"
  }
}

@OptIn(ExperimentalPathApi::class)
private fun mergeManifestsAnew(projectFolder: Path, manifestTasks: List<String>, buildFolder: Path) {
  buildFolder.deleteRecursively()
  val cli = projectFolder.resolve(if (File.separatorChar == '\\') "kotlin.bat" else "kotlin").pathString
  val process = ProcessBuilder(listOf(cli, "task", "--build-dir=$buildFolder") + manifestTasks)
    .directory(projectFolder.toFile())
    .redirectErrorStream(true)
    .apply { environment().remove(RUNTIME_OF_THE_OUTER_CLI) }
    .start()
  process.outputStream.close()
  val output = process.inputStream.reader().readText()
  check(process.waitFor() == 0) { "Merging the manifests failed:\n$output" }
}
