import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

val lintConfigFile = isolated.rootProject.projectDirectory.file("config/lint.xml").asFile

val detektOfCommonCodeRepeatedForTheJvm = "detektMainJvm"
val detektOfUnitTests = setOf("detektTestJvm", "detektDebugUnitTest")
val detektTasksLeftToTheNightly = detektOfUnitTests + detektOfCommonCodeRepeatedForTheJvm

pluginManager.withPlugin("dev.detekt") {
  dependencies.add("detektPlugins", catalogLibrary("conventions", "compose-rules-detekt"))
}

tasks.withType<Test>().configureEach {
  failOnTestsJUnitWouldSkip()
}

tasks.named { it == "fastCheck" }.configureEach {
  setDependsOn(
    dependsOn.map { dependency ->
      if (dependency is TaskCollection<*>) dependency.named { it !in detektTasksLeftToTheNightly } else dependency
    },
  )
}

gradle.taskGraph.whenReady {
  allTasks.filter { it.project == project && it.name == "fastCheck" }.forEach { fastCheck ->
    val stillRun = allDependenciesOf(fastCheck).filter { it.name in detektTasksLeftToTheNightly }
    check(stillRun.isEmpty()) {
      "${fastCheck.path} still runs ${stillRun.joinToString { it.path }}, which tabs.checks leaves to detektNightly. " +
        "Apply tabs.checks after the conventions plugin, and check how conventions.detekt adds detekt to fastCheck."
    }
  }
}

tasks.register("detektNightly") {
  group = LifecycleBasePlugin.VERIFICATION_GROUP
  description = "Runs the typed detekt that fastCheck leaves out."
  dependsOn("detektNonDebug", tasks.named { it in detektTasksLeftToTheNightly })
}

pluginManager.withPlugin("com.android.application") {
  extensions.configure<ApplicationExtension> {
    lint.lintConfig = lintConfigFile
  }
  extensions.configure<ApplicationAndroidComponentsExtension> {
    onVariants { variant ->
      registerNoInternetPermissionCheck(variant.name, variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
    }
  }
}

pluginManager.withPlugin("com.android.kotlin.multiplatform.library") {
  extensions.getByType<KotlinMultiplatformExtension>().targets
    .withType<KotlinMultiplatformAndroidLibraryTarget>()
    .configureEach {
      lint {
        lintConfig = lintConfigFile
      }
    }
  extensions.configure<KotlinMultiplatformAndroidComponentsExtension> {
    onVariants { variant ->
      registerNoInternetPermissionCheck(variant.name, variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
    }
  }
}
