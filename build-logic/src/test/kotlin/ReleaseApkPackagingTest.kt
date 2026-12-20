import org.gradle.testfixtures.ProjectBuilder
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseApkPackagingTest {
  @Test
  fun unsignedBuildFinalizesPackageReleaseWithWarningAndDependsOnLint() {
    val project = ProjectBuilder.builder().withName("app").build()
    val lintRelease = project.tasks.register("lintRelease")
    val packageRelease = project.tasks.register("packageRelease")

    project.wireReleaseApkPackaging(signed = false)

    val packageTask = packageRelease.get()
    val warnTask = project.tasks.named("warnUnsignedReleaseApk").get()
    assertTrue(packageTask.taskDependencies.getDependencies(packageTask).contains(lintRelease.get()))
    assertTrue(packageTask.finalizedBy.getDependencies(packageTask).contains(warnTask))
    assertTrue(warnTask.actions.isNotEmpty())
  }

  @Test
  fun signedBuildDependsOnLintWithoutUnsignedWarning() {
    val project = ProjectBuilder.builder().withName("app").build()
    val lintRelease = project.tasks.register("lintRelease")
    val packageRelease = project.tasks.register("packageRelease")

    project.wireReleaseApkPackaging(signed = true)

    val packageTask = packageRelease.get()
    assertTrue(packageTask.taskDependencies.getDependencies(packageTask).contains(lintRelease.get()))
    assertNull(project.tasks.findByName("warnUnsignedReleaseApk"))
    assertTrue(packageTask.finalizedBy.getDependencies(packageTask).isEmpty())
  }
}
