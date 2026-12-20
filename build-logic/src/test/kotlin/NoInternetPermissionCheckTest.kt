import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class NoInternetPermissionCheckTest {
  @Test
  fun allowsManifestWithoutInternetPermission() {
    val manifest = """
      <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.marzahn.tabs">
        <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
        <application android:label="Tabs" />
      </manifest>
    """.trimIndent()

    NoInternetPermissionCheck.verifyManifest(manifest, ":androidApp")
  }

  @Test
  fun rejectsManifestWithInternetPermission() {
    val manifest = """
      <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.marzahn.tabs">
        <uses-permission android:name="android.permission.INTERNET" />
        <application android:label="Tabs" />
      </manifest>
    """.trimIndent()

    val error = assertFailsWith<GradleException> {
      NoInternetPermissionCheck.verifyManifest(manifest, ":androidApp")
    }
    assertTrue(error.message.orEmpty().contains("android.permission.INTERNET"))
    assertTrue(error.message.orEmpty().contains(":androidApp"))
  }

  @Test
  fun rejectsManifestWithSdk23InternetPermission() {
    val manifest = """
      <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.marzahn.tabs">
        <uses-permission-sdk-23 android:name="android.permission.INTERNET" />
        <application android:label="Tabs" />
      </manifest>
    """.trimIndent()

    assertFailsWith<GradleException> {
      NoInternetPermissionCheck.verifyManifest(manifest, ":sharedUI")
    }
  }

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
