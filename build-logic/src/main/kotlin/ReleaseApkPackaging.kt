import org.gradle.api.Project

private const val UNSIGNED_RELEASE_APK_NOTICE =
  "Release APK is unsigned: set ANDROID_KEYSTORE_FILE, ANDROID_KEYSTORE_PASSWORD, " +
    "ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD to sign it."

internal fun Project.warnAboutUnsignedReleaseApk() {
  val warnUnsignedReleaseApk = tasks.register("warnUnsignedReleaseApk") {
    outputs.upToDateWhen { false }
    doLast { logger.warn(UNSIGNED_RELEASE_APK_NOTICE) }
  }

  tasks.named { it == "packageRelease" }.configureEach {
    finalizedBy(warnUnsignedReleaseApk)
  }
}
