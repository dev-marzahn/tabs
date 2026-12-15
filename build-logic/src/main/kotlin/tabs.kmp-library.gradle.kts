import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension

plugins {
  id("org.jetbrains.kotlin.multiplatform")
  id("com.android.kotlin.multiplatform.library")
  id("com.android.lint")
}

private val sdk = androidSdk

lint {
  failOnWarnings(lintConfigFile)
}

kotlin {
  android {
    compileSdk = sdk.compile
    minSdk = sdk.min
    withHostTest {}
    compilerOptions {
      targetJvmLevel()
    }
  }

  compilerOptions {
    failOnWarnings()
  }
}

extensions.configure<KotlinMultiplatformAndroidComponentsExtension> {
  onVariants { variant ->
    registerNoInternetPermissionCheck(
      variantName = variant.name,
      mergedManifestFile = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST),
    )
  }
}

private val androidHostTest = kotlin.sourceSets.named("androidHostTest").get()
runTestsOnJUnitPlatform(
  configurations.named(androidHostTest.implementationConfigurationName),
  configurations.named(androidHostTest.runtimeOnlyConfigurationName),
)
