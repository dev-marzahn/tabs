import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReleaseApkPluginTest {
  @TempDir
  lateinit var projectDir: File

  @Test
  fun configuresSignedReleaseWhenConventionsAlreadyCreatedReleaseSigningConfig() {
    val output = runReportReleaseApk(System.getenv() + signedEnvironment())

    assertTrue(output.contains("HAS_WARN=false"), output)
    assertTrue(output.contains("SIGNING_CONFIG=release"), output)
    assertTrue(output.contains("VERSION_NAME=1.2.3"), output)
  }

  @Test
  fun registersUnsignedWarningWhenReleaseBuildHasNoSigningConfig() {
    val output = runReportReleaseApk(System.getenv() - signedEnvironment().keys)

    assertTrue(output.contains("HAS_WARN=true"), output)
    assertFalse(output.contains("HAS_WARN=false"), output)
  }

  private fun signedEnvironment(): Map<String, String> = mapOf(
    "ANDROID_KEYSTORE_FILE" to File(projectDir, "release.jks").absolutePath,
    "ANDROID_KEYSTORE_PASSWORD" to "store-pass",
    "ANDROID_KEY_ALIAS" to "tabs",
    "ANDROID_KEY_PASSWORD" to "key-pass",
  )

  private fun runReportReleaseApk(environment: Map<String, String>): String {
    File(projectDir, "settings.gradle.kts").writeText("""rootProject.name = "sample"""")
    val repoLocalProperties = File("../local.properties")
    if (repoLocalProperties.isFile) {
      repoLocalProperties.copyTo(File(projectDir, "local.properties"), overwrite = true)
    }
    File(projectDir, "build.gradle.kts").writeText(
      """
      plugins {
        id("com.android.application")
      }

      android {
        namespace = "dev.marzahn.tabs.test"
        compileSdk = 35
        val keystoreFile = System.getenv("ANDROID_KEYSTORE_FILE")
        if (keystoreFile != null) {
          val release = signingConfigs.create("release") {
            storeFile = file(keystoreFile)
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
          }
          buildTypes.named("release") {
            signingConfig = release
          }
        }
      }

      apply(plugin = "tabs.release-apk")

      tasks.register("reportReleaseApk") {
        val hasWarnTask = provider { tasks.findByName("warnUnsignedReleaseApk") != null }
        val signingName = provider { android.buildTypes.getByName("release").signingConfig?.name }
        val versionName = provider { android.defaultConfig.versionName }
        doLast {
          println("HAS_WARN=${'$'}{hasWarnTask.get()}")
          println("SIGNING_CONFIG=${'$'}{signingName.orNull}")
          println("VERSION_NAME=${'$'}{versionName.get()}")
        }
      }
      """.trimIndent(),
    )

    return GradleRunner.create()
      .withProjectDir(projectDir)
      .withPluginClasspath()
      .withEnvironment(environment)
      .withArguments("reportReleaseApk", "-Ptabs.version=1.2.3")
      .build()
      .output
  }
}
