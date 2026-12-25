import com.android.build.api.variant.HostTestBuilder

plugins {
  id("conventions.android-app")
  id("conventions.android-smoke")
  alias(conventions.plugins.kotlin.compose)
  id("tabs.serialization")
  id("tabs.checks")
}

android {
  namespace = "dev.marzahn.tabs.android"

  defaultConfig {
    applicationId = "dev.marzahn.tabs"
    testInstrumentationRunner = "dev.marzahn.tabs.android.TabsTestRunner"
    testInstrumentationRunnerArguments["clearPackageData"] = "true"
  }

  buildTypes {
    debug {
      applicationIdSuffix = ".debug"
    }
    release {
      vcsInfo.include = false
    }
  }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }

  sourceSets {
    listOf("test", "androidTest").forEach { testSet ->
      getByName(testSet).kotlin.directories.add("src/sharedTest/kotlin")
    }
  }

  testOptions {
    execution = "ANDROIDX_TEST_ORCHESTRATOR"
    unitTests.isIncludeAndroidResources = true
  }

  lint {
    disable += setOf("ChromeOsAbiSupport", "MissingApplicationIcon")
  }
}

androidComponents {
  beforeVariants(selector().withBuildType("release")) { variant ->
    variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = true
  }
}

dependencies {
  implementation(projects.sharedLogic)
  implementation(projects.sharedUI)
  implementation(conventions.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.concurrent.futures)
  implementation(conventions.jetbrains.navigation3.ui)
  implementation(conventions.koin.android)
  implementation(conventions.kotlinx.coroutines.core)
  implementation(libs.kotlinx.datetime)
  implementation(conventions.kotlinx.serialization.json)

  testImplementation(conventions.koin.test)
  testImplementation(conventions.kotlinx.coroutines.test)

  androidTestImplementation(libs.androidx.compose.test)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.espresso.core)
  androidTestImplementation(conventions.androidx.test.ext.junit)
  androidTestImplementation(conventions.androidx.test.runner)
  androidTestImplementation(conventions.androidx.test.uiautomator)
  androidTestImplementation(conventions.compose.components.resources)
  androidTestUtil(libs.androidx.test.orchestrator)
  androidTestUtil(libs.androidx.test.services)
}

detekt {
  baseline = file("detekt-baseline.xml")
}

val slowestDeviceTests = tasks.register("slowestDeviceTests") {
  val reports = layout.buildDirectory.dir("outputs/androidTest-results/connected").map { it.asFileTree.matching { include("**/TEST-*.xml") } }
  doLast {
    val testCase = Regex("""<testcase name="([^"]+)" classname="([^"]+)" time="([\d.]+)"""")
    reports.get().flatMap { testCase.findAll(it.readText()) }
      .sortedByDescending { it.groupValues[3].toDouble() }
      .take(10)
      .forEach { println("${it.groupValues[3]} s ${it.groupValues[2]}#${it.groupValues[1]}") }
  }
}

tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach { finalizedBy(slowestDeviceTests) }
