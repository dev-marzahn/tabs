import com.android.build.api.dsl.Lint
import org.gradle.api.Project
import java.io.File

const val ANDROID_TEST_RUNNER = "androidx.test.runner.AndroidJUnitRunner"

internal data class AndroidSdk(
  val compile: Int,
  val min: Int,
  val target: Int,
)

internal val Project.androidSdk: AndroidSdk
  get() = AndroidSdk(
    compile = catalog.sdkLevel("android-compileSdk"),
    min = catalog.sdkLevel("android-minSdk"),
    target = catalog.sdkLevel("android-targetSdk"),
  )

internal val Project.lintConfigFile: File
  get() = isolated.rootProject.projectDirectory.file("config/lint.xml").asFile

internal fun Lint.failOnWarnings(configFile: File) {
  warningsAsErrors = true
  abortOnError = true
  lintConfig = configFile
}
