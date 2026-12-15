plugins {
  id("tabs.kmp-library")
  id("tabs.compose")
  id("tabs.koin")
  id("tabs.serialization")
  id("tabs.detekt")
}

compose.resources {
  packageOfResClass = "dev.marzahn.tabs.ui.resources"
  publicResClass = true
}

kotlin {
  android {
    namespace = "dev.marzahn.tabs.ui"
    androidResources {
      enable = true
    }
  }

  sourceSets {
    commonMain.dependencies {
      api(projects.sharedLogic)
      implementation(libs.compose.runtime)
      implementation(libs.compose.foundation)
      implementation(libs.compose.ui)
      implementation(libs.compose.components.resources)
      implementation(libs.compose.material3)
      implementation(libs.jetbrains.navigation3.ui)
      implementation(libs.jetbrains.lifecycle.viewmodel.compose)
      implementation(libs.jetbrains.lifecycle.runtime.compose)
      implementation(libs.jetbrains.lifecycle.viewmodel.savedstate)
      implementation(libs.jetbrains.lifecycle.viewmodel.navigation3)
      implementation(libs.koin.compose)
      implementation(libs.koin.compose.viewmodel)
      implementation(libs.koin.compose.navigation3)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
      implementation(libs.kotlinx.serialization.json)
    }
  }
}
