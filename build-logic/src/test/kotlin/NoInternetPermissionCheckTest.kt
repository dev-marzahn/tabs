import org.gradle.testfixtures.ProjectBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class NoInternetPermissionCheckTest {
  @Test
  fun registersVariantTaskAndWiresCheckDependencies() {
    val project = ProjectBuilder.builder().withName("sample").build()
    val checkTask = project.tasks.register("check")
    val fastCheckTask = project.tasks.register("fastCheck")
    val manifestFile = project.layout.buildDirectory.file("merged/AndroidManifest.xml")

    project.registerNoInternetPermissionCheck(
      variantName = "debug",
      mergedManifestFile = manifestFile,
    )

    val task = project.tasks.named("verifyNoInternetPermissionDebug", VerifyNoInternetPermissionTask::class.java).get()
    assertEquals(project.path, task.modulePath.get())
    assertEquals(manifestFile.get().asFile, task.mergedManifest.get().asFile)
    assertTrue(task.reportFile.get().asFile.path.endsWith("reports/no-internet/debug.txt"))
    assertTrue(checkTask.get().taskDependencies.getDependencies(checkTask.get()).contains(task))
    assertTrue(fastCheckTask.get().taskDependencies.getDependencies(fastCheckTask.get()).contains(task))
  }

  @Test
  fun failsWhenFastCheckTaskIsMissing() {
    val project = ProjectBuilder.builder().withName("sample").build()
    project.tasks.register("check")
    val manifestFile = project.layout.buildDirectory.file("merged/AndroidManifest.xml")

    assertFailsWith<org.gradle.api.UnknownTaskException> {
      project.registerNoInternetPermissionCheck(
        variantName = "debug",
        mergedManifestFile = manifestFile,
      )
    }
  }
}
