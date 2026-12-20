import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

val lintConfigFile = isolated.rootProject.projectDirectory.file("config/lint.xml").asFile

pluginManager.withPlugin("dev.detekt") {
  dependencies.add("detektPlugins", catalogLibrary("conventions", "compose-rules-detekt"))
}

pluginManager.withPlugin("com.android.application") {
  extensions.configure<ApplicationExtension> {
    lint.lintConfig = lintConfigFile
  }
  extensions.configure<ApplicationAndroidComponentsExtension> {
    onVariants { variant ->
      registerNoInternetPermissionCheck(variant.name, variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
      if (variant.androidTest != null) {
        registerConnectedTestFailureReport(variant.name)
      }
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
