plugins {
  id("com.android.application")
}

val releaseVersion = appVersion

android {
  defaultConfig {
    versionCode = releaseVersion.code
    versionName = releaseVersion.name
  }
}

androidComponents {
  onVariants(selector().withBuildType("release")) {
    if (android.buildTypes.getByName("release").signingConfig == null) {
      warnAboutUnsignedReleaseApk()
    }
  }
}
