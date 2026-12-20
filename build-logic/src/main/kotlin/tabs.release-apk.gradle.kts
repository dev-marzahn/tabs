plugins {
  id("com.android.application")
}

val releaseVersion = appVersion
val releaseKey = ReleaseKey.fromEnvironment { providers.environmentVariable(it).orNull }

android {
  defaultConfig {
    versionCode = releaseVersion.code
    versionName = releaseVersion.name
  }

  if (releaseKey != null) {
    val release = signingConfigs.create("release") {
      storeFile = releaseKey.storeFile
      storePassword = releaseKey.storePassword
      keyAlias = releaseKey.alias
      keyPassword = releaseKey.keyPassword
    }
    buildTypes.named("release") {
      signingConfig = release
    }
  }
}

wireReleaseApkPackaging(signed = releaseKey != null)
