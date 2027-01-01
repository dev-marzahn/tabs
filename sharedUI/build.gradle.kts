plugins {
  id("conventions.kmp-library")
  id("tabs.folders")
  alias(conventions.plugins.compose.multiplatform)
  alias(conventions.plugins.kotlin.compose)
  id("tabs.koin")
  id("tabs.serialization")
  id("tabs.checks")
}

compose.resources {
  packageOfResClass = "dev.marzahn.tabs.ui.resources"
  publicResClass = true
  customDirectory("commonMain", provider { layout.projectDirectory.dir("composeResources") })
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
      implementation(conventions.compose.runtime)
      implementation(conventions.compose.foundation)
      implementation(conventions.compose.ui)
      implementation(conventions.compose.components.resources)
      implementation(conventions.compose.material3)
      implementation(conventions.jetbrains.navigation3.ui)
      implementation(conventions.jetbrains.lifecycle.viewmodel.compose)
      implementation(conventions.jetbrains.lifecycle.runtime.compose)
      implementation(conventions.jetbrains.lifecycle.viewmodel.savedstate)
      implementation(conventions.jetbrains.lifecycle.viewmodel.navigation3)
      implementation(conventions.koin.compose)
      implementation(conventions.koin.compose.viewmodel)
      implementation(conventions.koin.compose.navigation3)
    }
    commonTest.dependencies {
      implementation(conventions.kotlin.test)
      implementation(conventions.kotlinx.coroutines.test)
      implementation(conventions.kotlinx.serialization.json)
    }
    jvmTest.dependencies {
      implementation(conventions.compose.ui.test)
    }
  }
}

tasks.withType<Test>().configureEach {
  maxParallelForks = 4
}

detekt {
  baseline = file("detekt-baseline.xml")
}
