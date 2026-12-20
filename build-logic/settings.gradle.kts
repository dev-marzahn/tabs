rootProject.name = "build-logic"

dependencyResolutionManagement {
  repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
  repositories {
    exclusiveContent {
      forRepository { maven("https://jitpack.io") }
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
  versionCatalogs {
    create("conventions") {
      from("com.github.dev-marzahn.conventions:catalog:a3857edf07")
    }
    create("libs") {
      from(files("../gradle/libs.versions.toml"))
    }
  }
}
