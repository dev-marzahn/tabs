plugins {
  id("tabs.android-app")
  id("tabs.serialization")
  id("tabs.detekt")
}

android {
  namespace = "dev.marzahn.tabs.android"

  defaultConfig {
    applicationId = "dev.marzahn.tabs"
    testInstrumentationRunner = "dev.marzahn.tabs.android.TabsTestRunner"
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
  implementation(projects.sharedLogic)
  implementation(projects.sharedUI)
  implementation(libs.androidx.activity.compose)
  implementation(libs.jetbrains.navigation3.ui)
  implementation(libs.koin.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.datetime)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(libs.koin.test)

  androidTestImplementation(libs.androidx.compose.test)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.compose.components.resources)
}
