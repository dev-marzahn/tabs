pluginManager.withPlugin("dev.detekt") {
  dependencies.add("detektPlugins", catalogLibrary("conventions", "compose-rules-detekt"))
}

tasks.withType<Test>().configureEach {
  failOnTestsJUnitWouldSkip()
}
