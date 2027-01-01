import org.gradle.kotlin.dsl.register
import org.gradle.testfixtures.ProjectBuilder
import org.junit.platform.engine.discovery.DiscoverySelectors.selectClass
import org.junit.platform.launcher.core.DiscoveryIssueException
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder
import org.junit.platform.launcher.core.LauncherFactory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import org.gradle.api.tasks.testing.Test as TestTask

class SkippedTestsTest {
  @Test
  fun aTestThatReturnsAValueFailsTheRun() {
    val testTask = ProjectBuilder.builder().build().tasks.register<TestTask>("sampleTest").get()
    testTask.failOnTestsJUnitWouldSkip()

    val request = LauncherDiscoveryRequestBuilder.request()
      .selectors(selectClass(ValueReturningSample::class.java))
      .enableImplicitConfigurationParameters(false)
      .configurationParameters(testTask.systemProperties.mapValues { (_, value) -> value.toString() })
      .build()

    val failure = assertFailsWith<DiscoveryIssueException> { LauncherFactory.create().discover(request) }
    assertContains(failure.message.orEmpty(), "must not return a value")
  }
}
