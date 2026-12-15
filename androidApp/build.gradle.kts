plugins {
  id("tabs.android-app")
  id("tabs.detekt")
}

android {
  namespace = "dev.marzahn.tabs.android"

  defaultConfig {
    applicationId = "dev.marzahn.tabs"
    versionCode = appVersion.code
    versionName = appVersion.name
  }

  buildTypes {
    debug {
      applicationIdSuffix = ".debug"
    }
  }

  lint {
    disable += setOf("ChromeOsAbiSupport", "MissingApplicationIcon")
  }
}

dependencies {
  implementation(projects.sharedUI)
  implementation(libs.androidx.activity.compose)
  implementation(libs.koin.android)

  testImplementation(libs.koin.test)
}
