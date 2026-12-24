rootProject.name = "build-logic"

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
    gradlePluginPortal()
  }
  versionCatalogs {
    create("conventions") {
      from("com.github.dev-marzahn.conventions:catalog:108.0.0")
    }
    create("libs") {
      from(files("../gradle/libs.versions.toml"))
    }
  }
}
