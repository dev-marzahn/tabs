plugins {
  id("tabs.kmp-library")
  id("tabs.room")
  id("tabs.serialization")
  id("tabs.detekt")
}

val fixture = tasks.register<Zip>("catalogueFixture") {
  from("src/catalogueFixture")
  archiveFileName.set("fixture.zip")
  destinationDirectory.set(layout.buildDirectory.dir("fixture"))
}

val generateCatalogue = tasks.register<catalogue.GenerateCatalogue>("generateCatalogue") {
  val localZip = providers.gradleProperty("dmdZip").orNull
  if (localZip != null) {
    archive.set(rootProject.file(localZip))
  } else if (!providers.environmentVariable("TRUD_API_KEY").map { it.isNotBlank() }.getOrElse(false)) {
    archive.set(fixture.flatMap { it.archiveFile })
  }
  destination.set(layout.buildDirectory.dir("generated/catalogue"))
}

kotlin {
  compilerOptions {
    freeCompilerArgs.add("-Xexpect-actual-classes")
  }

  android {
    namespace = "dev.marzahn.tabs.logic"
  }

  jvm {
    compilerOptions {
      jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
  }

  sourceSets {
    androidMain {
      kotlin.srcDir("src/jvmCommon/kotlin")
      resources.srcDir(generateCatalogue)
    }
    jvmMain {
      kotlin.srcDir("src/jvmCommon/kotlin")
      resources.srcDir(tasks.register<catalogue.GenerateCatalogue>("generateTestCatalogue") {
        archive.set(fixture.flatMap { it.archiveFile })
        destination.set(layout.buildDirectory.dir("generated/testCatalogue"))
      })
    }
    commonMain.dependencies {
      api(libs.koin.core)
      api(libs.kotlinx.coroutines.core)
      api(libs.kotlinx.datetime)
      api(libs.kotlinx.serialization.core)
    }
    jvmTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlin.test.junit5)
      implementation(libs.kotlinx.serialization.json)
      implementation(project.dependencies.platform(libs.junit.bom))
      runtimeOnly(libs.junit.platform.launcher)
    }
  }
}

dependencies {
  add("kspJvm", libs.androidx.room.compiler)
}

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
}
