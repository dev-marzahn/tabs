plugins {
  base
  id("conventions.kmp-library") apply false
  id("conventions.android-app") apply false
  id("conventions.android-smoke") apply false
  id("conventions.android-smoke-test") apply false
  id("conventions.affected-check")
  alias(conventions.plugins.compose.multiplatform) apply false
  alias(conventions.plugins.kotlin.compose) apply false
}

tasks.wrapper {
  gradleVersion = conventions.versions.gradle.get()
}

val fastCheck = tasks.register("fastCheck")

listOf(tasks.check, tasks.affectedCheck, fastCheck).forEach { check ->
  check {
    dependsOn(gradle.includedBuild("build-logic").task(":check"))
  }
}

tasks.indexSources {
  sourcesOfAllModules.from(fileTree("androidApp/test") { include("**/*.kt") })
}
