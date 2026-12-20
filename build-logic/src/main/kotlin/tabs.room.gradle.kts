plugins {
  id("org.jetbrains.kotlin.multiplatform")
  id("com.google.devtools.ksp")
  id("androidx.room")
}

room {
  schemaDirectory(layout.projectDirectory.dir("schemas").asFile.path)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(catalogLibrary("libs", "androidx-room-runtime"))
      api(catalogLibrary("libs", "androidx-sqlite-bundled"))
    }
  }
}

dependencies {
  val roomCompiler = catalogLibrary("libs", "androidx-room-compiler")
  add("kspAndroid", roomCompiler)
  add("kspJvm", roomCompiler)
}
