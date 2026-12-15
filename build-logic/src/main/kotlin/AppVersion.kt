import org.gradle.api.Project

data class AppVersion(
  val name: String,
  val code: Int,
) {
  companion object {
    private val SEMVER = Regex("""^(\d+)\.(\d+)\.(\d+)$""")

    fun parse(raw: String): AppVersion {
      val match = requireNotNull(SEMVER.matchEntire(raw)) {
        "Invalid tabs.version '$raw': expected MAJOR.MINOR.PATCH"
      }
      val (major, minor, patch) = match.destructured
      val minorInt = minor.toInt()
      val patchInt = patch.toInt()
      require(minorInt in 0..99 && patchInt in 0..99) {
        "Invalid tabs.version '$raw': minor and patch must be in 0..99"
      }
      return AppVersion(
        name = raw,
        code = (major.toInt() * 100 + minorInt) * 100 + patchInt,
      )
    }
  }
}

val Project.appVersion: AppVersion
  get() = AppVersion.parse(providers.gradleProperty("tabs.version").get())
