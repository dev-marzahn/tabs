plugins {
  id("conventions.kmp-library")
  id("tabs.folders")
  id("tabs.room")
  id("tabs.serialization")
  id("tabs.checks")
}

val fixture = tasks.register<Zip>("catalogueFixture") {
  from("catalogueFixture")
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

  sourceSets {
    androidMain {
      resources.srcDir(generateCatalogue)
    }
    jvmMain {
      resources.srcDir(tasks.register<catalogue.GenerateCatalogue>("generateTestCatalogue") {
        archive.set(fixture.flatMap { it.archiveFile })
        destination.set(layout.buildDirectory.dir("generated/testCatalogue"))
      })
    }
    commonMain.dependencies {
      api(conventions.koin.core)
      api(conventions.kotlinx.coroutines.core)
      api(libs.kotlinx.datetime)
      api(conventions.kotlinx.serialization.core)
    }
    jvmTest.dependencies {
      implementation(conventions.kotlinx.serialization.json)
    }
  }
}

detekt {
  baseline = file("detekt-baseline.xml")
}
