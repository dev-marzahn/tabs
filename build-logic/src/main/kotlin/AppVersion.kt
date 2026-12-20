import org.gradle.api.Project

data class AppVersion(
  val name: String,
  val code: Int,
) {
  companion object {
    private val VERSION = Regex("""^(\d+)\.(\d+)\.(\d+)(?:\+(\d+)\.[0-9a-f]{7,40})?$""")
    private const val MAX_MAJOR = 20
    private const val MINOR_BASE = 100
    private const val PATCH_BASE = 100
    private const val COMMITS_BASE = 10_000

    fun parse(raw: String): AppVersion {
      val match = requireNotNull(VERSION.matchEntire(raw)) {
        "Invalid tabs.version '$raw': expected MAJOR.MINOR.PATCH or MAJOR.MINOR.PATCH+COMMITS.SHA"
      }
      val (major, minor, patch, commits) = match.destructured
      val majorInt = parseInRange(major, 0..MAX_MAJOR, raw, "major")
      val minorInt = parseInRange(minor, 0 until MINOR_BASE, raw, "minor")
      val patchInt = parseInRange(patch, 0 until PATCH_BASE, raw, "patch")
      val commitsSinceStable = parseInRange(commits.ifEmpty { "0" }, 0 until COMMITS_BASE, raw, "commits")
      val stableIndex = (majorInt * MINOR_BASE + minorInt) * PATCH_BASE + patchInt
      val code = stableIndex * COMMITS_BASE + commitsSinceStable + 1
      return AppVersion(name = raw, code = code)
    }

    private fun parseInRange(part: String, allowed: IntRange, raw: String, label: String): Int {
      val parsed = part.toIntOrNull()
      require(parsed != null && parsed in allowed) {
        "Invalid tabs.version '$raw': $label must be in ${allowed.first}..${allowed.last}"
      }
      return parsed
    }
  }
}

val Project.appVersion: AppVersion
  get() = AppVersion.parse(providers.gradleProperty("tabs.version").get())
