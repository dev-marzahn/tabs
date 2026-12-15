plugins {
  id("tabs.kmp-library")
  id("tabs.room")
  id("tabs.serialization")
  id("tabs.detekt")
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
