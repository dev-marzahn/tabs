import org.gradle.api.Project

internal fun Project.wireReleaseApkPackaging(signed: Boolean) {
  val warnUnsignedReleaseApk = if (!signed) {
    val unsignedNotice = "Release APK is unsigned: set ${ReleaseKey.VARIABLES.joinToString()} to sign it."
    tasks.register("warnUnsignedReleaseApk") {
      outputs.upToDateWhen { false }
      doLast { logger.warn(unsignedNotice) }
    }
  } else {
    null
  }

  tasks.named { it == "packageRelease" }.configureEach {
    dependsOn("lintRelease")
    if (warnUnsignedReleaseApk != null) {
      finalizedBy(warnUnsignedReleaseApk)
    }
  }
}
