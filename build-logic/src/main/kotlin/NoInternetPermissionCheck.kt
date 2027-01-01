import nointernet.INTERNET_PERMISSION
import nointernet.declaresInternetPermission
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register

@CacheableTask
abstract class VerifyNoInternetPermissionTask : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val mergedManifest: RegularFileProperty

  @get:Input
  abstract val modulePath: Property<String>

  @get:OutputFile
  abstract val reportFile: RegularFileProperty

  @TaskAction
  fun verify() {
    if (declaresInternetPermission(mergedManifest.get().asFile.readText())) {
      throw GradleException(
        "Merged manifest for ${modulePath.get()} declares forbidden permission $INTERNET_PERMISSION",
      )
    }
    val report = reportFile.get().asFile
    report.parentFile.mkdirs()
    report.writeText("ok\n")
  }
}

internal fun Project.registerNoInternetPermissionCheck(
  variantName: String,
  mergedManifestFile: Provider<RegularFile>,
) {
  val taskName = "verifyNoInternetPermission${variantName.replaceFirstChar(Char::uppercase)}"
  val verifyTask = tasks.register<VerifyNoInternetPermissionTask>(taskName) {
    mergedManifest.set(mergedManifestFile)
    modulePath.set(project.path)
    reportFile.set(layout.buildDirectory.file("reports/no-internet/$variantName.txt"))
  }
  tasks.named("check").configure {
    dependsOn(verifyTask)
  }
  tasks.named("fastCheck").configure {
    dependsOn(verifyTask)
  }
}
