plugins {
  base
  id("conventions.kmp-library") apply false
  id("conventions.android-app") apply false
  alias(conventions.plugins.compose.multiplatform) apply false
  alias(conventions.plugins.kotlin.compose) apply false
}

tasks.wrapper {
  gradleVersion = conventions.versions.gradle.get()
}

tasks.check {
  dependsOn(gradle.includedBuild("build-logic").task(":check"))
}

tasks.register("fastCheck") {
  dependsOn(gradle.includedBuild("build-logic").task(":check"))
}
