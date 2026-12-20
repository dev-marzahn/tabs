import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType

internal fun Project.catalogLibrary(catalog: String, alias: String): Provider<MinimalExternalModuleDependency> =
  extensions.getByType<VersionCatalogsExtension>().named(catalog).findLibrary(alias).get()
