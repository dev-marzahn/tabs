import org.gradle.api.tasks.testing.Test

internal fun Test.failOnTestsJUnitWouldSkip() {
  systemProperty("junit.platform.discovery.issue.severity.critical", "warning")
}
