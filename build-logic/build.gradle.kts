plugins {
  `kotlin-dsl`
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
  testImplementation(conventions.junit.platform.launcher)
}

kotlin.sourceSets {
  main { kotlin.srcDir("../plugins/catalogue/src/shared") }
}

normalization {
  runtimeClasspath {
    properties("plugin-under-test-metadata.properties") {
      ignoreProperty("implementation-classpath")
    }
  }
}

tasks.test {
  useJUnitPlatform()
  systemProperty("junit.platform.discovery.issue.severity.critical", "warning")
  exclude("ValueReturningSample.class")
}
