import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseApkPluginTest {
  @TempDir
  lateinit var projectDir: File

  @Test
  fun configuresSignedReleaseWhenConventionsAlreadyCreatedReleaseSigningConfig() {
    val project = androidAppProject()
    val android = project.extensions.getByType(ApplicationExtension::class.java)
    val releaseSigning = android.signingConfigs.create("release") {
      storeFile = File(projectDir, "release.jks")
      storePassword = "store-pass"
      keyAlias = "tabs"
      keyPassword = "key-pass"
    }
    android.buildTypes.getByName("release").signingConfig = releaseSigning

    val packageRelease = project.applyReleaseApkAndEvaluate()

    assertNull(project.tasks.findByName("warnUnsignedReleaseApk"))
    assertDependsOnLint(packageRelease)
    assertEquals(releaseSigning, android.buildTypes.getByName("release").signingConfig)
    assertEquals("1.2.3", android.defaultConfig.versionName)
  }

  @Test
  fun registersUnsignedWarningWhenReleaseBuildHasNoSigningConfig() {
    val project = androidAppProject()

    val packageRelease = project.applyReleaseApkAndEvaluate()

    val warnUnsigned = project.tasks.getByName("warnUnsignedReleaseApk")
    assertContains(packageRelease.finalizedBy.getDependencies(packageRelease), warnUnsigned)
    assertTrue(warnUnsigned.actions.isNotEmpty())
    assertDependsOnLint(packageRelease)
  }

  private fun androidAppProject(): Project {
    File(projectDir, "gradle.properties").writeText("tabs.version=1.2.3")
    val repoLocalProperties = File("../local.properties")
    if (repoLocalProperties.isFile) {
      repoLocalProperties.copyTo(File(projectDir, "local.properties"))
    }
    val project = ProjectBuilder.builder().withProjectDir(projectDir).build()
    project.pluginManager.apply("com.android.application")
    project.extensions.getByType(ApplicationExtension::class.java).apply {
      namespace = "dev.marzahn.tabs.test"
      compileSdk = 35
    }
    return project
  }

  private fun Project.applyReleaseApkAndEvaluate(): Task {
    pluginManager.apply("tabs.release-apk")
    return getTasksByName("packageRelease", false).single()
  }

  private fun assertDependsOnLint(packageRelease: Task) {
    val lintRelease = packageRelease.project.tasks.getByName("lintRelease")
    assertContains(packageRelease.taskDependencies.getDependencies(packageRelease), lintRelease)
  }
}
