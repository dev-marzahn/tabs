plugins {
  id("conventions.android-smoke-test")
  id("tabs.checks")
}

android {
  namespace = "dev.marzahn.tabs.walk"
  targetProjectPath = ":androidApp"
  sourceSets.named("main") {
    kotlin.directories.clear()
    kotlin.directories.add("src")
  }
}

dependencies {
  implementation(conventions.androidx.test.ext.junit)
  implementation(conventions.androidx.test.runner)
  implementation(conventions.androidx.test.uiautomator)
}
