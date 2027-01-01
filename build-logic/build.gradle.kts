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
  implementation(conventions.kotlinx.serialization.json)

  testImplementation(conventions.kotlin.test)
  testImplementation(platform(conventions.junit.bom))
  testImplementation(conventions.junit.platform.launcher)
}

kotlin.sourceSets {
  main { kotlin.srcDirs("../plugins/catalogue/src/shared", "../plugins/no-internet/src/shared") }
  test { kotlin.srcDirs("../plugins/catalogue/test", "../plugins/no-internet/test") }
}

normalization {
  runtimeClasspath {
    properties("plugin-under-test-metadata.properties") {
      ignoreProperty("implementation-classpath")
    }
  }
}

tasks.test {
  inputs.dir("../sharedLogic/catalogueFixture").withPathSensitivity(PathSensitivity.RELATIVE)
  useJUnitPlatform()
  systemProperty("junit.platform.discovery.issue.severity.critical", "warning")
  exclude("ValueReturningSample.class")
}
