plugins {
  `kotlin-dsl`
}

require(JavaVersion.current().isCompatibleWith(JavaVersion.VERSION_21)) {
  "Building Tabs requires JDK 21 or newer for the Catalogue downloader."
}

fun pluginArtifact(plugin: Provider<PluginDependency>) =
  plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version.requiredVersion}" }

dependencies {
  implementation(pluginArtifact(conventions.plugins.kotlin.multiplatform))
  implementation(pluginArtifact(conventions.plugins.kotlin.serialization))
  implementation(pluginArtifact(conventions.plugins.android.application))
  implementation(pluginArtifact(conventions.plugins.koin.compiler))
  implementation(pluginArtifact(libs.plugins.ksp))
  implementation(pluginArtifact(libs.plugins.room))

  testImplementation(conventions.kotlin.test)
  testImplementation(platform(conventions.junit.bom))
  testRuntimeOnly(conventions.junit.platform.launcher)
}

normalization {
  runtimeClasspath {
    properties("plugin-under-test-metadata.properties") {
      ignoreProperty("implementation-classpath")
    }
  }
}

tasks.test {
  inputs.dir("../sharedLogic/src/catalogueFixture").withPathSensitivity(PathSensitivity.RELATIVE)
  inputs.file("../local.properties").optional().withPathSensitivity(PathSensitivity.RELATIVE)
  inputs.property("androidHome", providers.environmentVariable("ANDROID_HOME")).optional(true)
  inputs.property("androidSdkRoot", providers.environmentVariable("ANDROID_SDK_ROOT")).optional(true)
  useJUnitPlatform()
}
