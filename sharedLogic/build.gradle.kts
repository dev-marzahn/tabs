plugins {
  id("tabs.kmp-library")
  id("tabs.room")
  id("tabs.serialization")
  id("tabs.detekt")
}

kotlin {
  android {
    namespace = "dev.marzahn.tabs.logic"
  }

  sourceSets {
    commonMain.dependencies {
      api(libs.koin.core)
      api(libs.kotlinx.coroutines.core)
      api(libs.kotlinx.datetime)
      api(libs.kotlinx.serialization.core)
    }
  }
}
