rootProject.name = "tabs"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
  includeBuild("build-logic")
  repositories {
    exclusiveContent {
      forRepository {
        maven(
          if (providers.gradleProperty("conventionsRepo").orNull == "jitpack") {
            "https://jitpack.io"
          } else {
            "https://dev-marzahn.github.io/conventions/maven"
          },
        )
      }
      filter { includeGroup("com.github.dev-marzahn.conventions") }
    }
    google {
      mavenContent {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
  resolutionStrategy {
    eachPlugin {
      if (requested.id.namespace == "conventions") {
        useModule("com.github.dev-marzahn.conventions:plugins:107.0.0")
      }
    }
  }
}

dependencyResolutionManagement {
  repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
  repositories {
    exclusiveContent {
      forRepository {
        maven(
          if (providers.gradleProperty("conventionsRepo").orNull == "jitpack") {
            "https://jitpack.io"
          } else {
            "https://dev-marzahn.github.io/conventions/maven"
          },
        )
      }
      filter { includeGroup("com.github.dev-marzahn.conventions") }
    }
    google {
      mavenContent {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google")
      }
    }
    mavenCentral()
  }
  versionCatalogs {
    create("conventions") {
      from("com.github.dev-marzahn.conventions:catalog:107.0.0")
      library("koin-test", "io.insert-koin", "koin-test").versionRef("koin")
      library("kotlinx-serialization-core", "org.jetbrains.kotlinx", "kotlinx-serialization-core")
        .versionRef("kotlinx-serialization")
      library("jetbrains-lifecycle-viewmodel-savedstate", "org.jetbrains.androidx.lifecycle", "lifecycle-viewmodel-savedstate")
        .versionRef("jetbrains-lifecycle")
    }
  }
}

include(":sharedLogic")
include(":sharedUI")
include(":androidApp")
include(":smoke-test")
