import org.gradle.api.NamedDomainObjectProvider
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinCommonCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions

internal fun KotlinCommonCompilerOptions.failOnWarnings() {
  allWarningsAsErrors.set(true)
}

internal fun KotlinJvmCompilerOptions.targetJvmLevel() {
  jvmTarget.set(JvmLevel.kotlin)
}

internal fun Project.runTestsOnJUnitPlatform(
  implementation: NamedDomainObjectProvider<Configuration>,
  runtimeOnly: NamedDomainObjectProvider<Configuration>,
) {
  dependencies {
    implementation.name(catalog.library("kotlin-test-junit5"))
    implementation.name(platform(catalog.library("junit-bom")))
    runtimeOnly.name(catalog.library("junit-platform-launcher"))
  }
  tasks.withType<Test>().configureEach {
    useJUnitPlatform()
  }
}
