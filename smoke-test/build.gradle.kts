plugins {
  id("conventions.android-smoke-test")
  id("tabs.checks")
}

android {
  namespace = "dev.marzahn.tabs.walk"
  targetProjectPath = ":androidApp"
}

dependencies {
  implementation(conventions.androidx.test.ext.junit)
  implementation(conventions.androidx.test.runner)
  implementation(conventions.androidx.test.uiautomator)
}
