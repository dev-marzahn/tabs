import org.gradle.api.Project

private const val UNSIGNED_RELEASE_APK_NOTICE =
  "Release APK is unsigned: set ANDROID_KEYSTORE_FILE, ANDROID_KEYSTORE_PASSWORD, " +
    "ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD to sign it."

internal fun Project.wireReleaseApkPackaging(signed: Boolean) {
  val warnUnsignedReleaseApk = if (!signed) {
    tasks.register("warnUnsignedReleaseApk") {
      outputs.upToDateWhen { false }
      doLast { logger.warn(UNSIGNED_RELEASE_APK_NOTICE) }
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
