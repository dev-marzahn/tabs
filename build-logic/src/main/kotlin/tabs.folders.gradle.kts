plugins {
  id("org.jetbrains.kotlin.multiplatform")
}

fun readFolders(sourceSet: String, kotlinFolder: String, resourcesFolder: String) {
  kotlin.sourceSets.named(sourceSet) {
    kotlin.setSrcDirs(listOf(kotlinFolder))
    resources.setSrcDirs(listOf(resourcesFolder))
  }
}

readFolders("commonMain", "src", "resources")
readFolders("jvmMain", "src@jvm", "resources@jvm")
readFolders("androidMain", "src@android", "resources@android")
readFolders("commonTest", "test", "testResources")
readFolders("jvmTest", "test@jvm", "testResources@jvm")
