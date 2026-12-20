import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConnectedTestFailureReportTest {
  @Test
  fun parsesFailedAndErroredTestCasesFromJunitXml() {
    val xml = """
      <?xml version='1.0' encoding='UTF-8' ?>
      <testsuite name="dev.marzahn.tabs.android.home.EmptyTodayInstrumentedTest" tests="3" failures="1" errors="1">
        <testcase name="passes" classname="dev.marzahn.tabs.android.home.EmptyTodayInstrumentedTest" time="0.2" />
        <testcase name="failsAssertion" classname="dev.marzahn.tabs.android.home.EmptyTodayInstrumentedTest" time="0.4">
          <failure>java.lang.AssertionError: expected true
      	at dev.marzahn.tabs.android.home.EmptyTodayInstrumentedTest.failsAssertion(EmptyTodayInstrumentedTest.kt:42)</failure>
        </testcase>
        <testcase name="throwsError" classname="dev.marzahn.tabs.android.home.EmptyTodayInstrumentedTest" time="0.1">
          <error message="Instrumentation crash" type="java.lang.RuntimeException" />
        </testcase>
      </testsuite>
    """.trimIndent()

    val failures = ConnectedTestFailureReport.parseXml(xml).failures

    assertEquals(2, failures.size)
    assertEquals("dev.marzahn.tabs.android.home.EmptyTodayInstrumentedTest", failures[0].className)
    assertEquals("failsAssertion", failures[0].testName)
    assertEquals("java.lang.AssertionError", failures[0].category)
    assertEquals("EmptyTodayInstrumentedTest.kt:42", failures[0].location)
    assertEquals("throwsError", failures[1].testName)
    assertEquals("java.lang.RuntimeException", failures[1].category)
    assertNull(failures[1].location)
  }

  @Test
  fun omitsFailureElementTextAndMessageAttributesFromReport() {
    val xml = """
      <?xml version='1.0' encoding='UTF-8' ?>
      <testsuite name="dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest" tests="4" failures="3" errors="1">
        <testcase name="answeringDoseFromReminderLogsIntake" classname="dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest">
          <failure>java.lang.AssertionError: Failed: assertExists.
      Reason: Could not find node with Text contains 'Examplin 10 mg'
      	at androidx.compose.ui.test.SemanticsNodeInteraction.assertExists(SemanticsNodeInteraction.kt:125)
      	at dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest.answeringDoseFromReminderLogsIntake(DoseAnswerEndToEndInstrumentedTest.kt:91)</failure>
        </testcase>
        <testcase name="failsWithMessageAttribute" classname="dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest">
          <error message="Missing Examplin 20 mg intake" type="java.lang.IllegalStateException" />
        </testcase>
        <testcase name="failsWithoutExceptionType" classname="dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest">
          <failure message="Examplin 5 mg">Examplin: 5 mg missing</failure>
        </testcase>
        <testcase name="failsWithDottedUserText" classname="dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest">
          <failure>examplin.mg: 10 mg missing</failure>
        </testcase>
      </testsuite>
    """.trimIndent()

    val report = ConnectedTestFailureReport.formatReport(ConnectedTestFailureReport.parseXml(xml).failures)

    assertFalse(report.contains("Examplin", ignoreCase = true))
    assertFalse(report.contains("10 mg"))
    assertFalse(report.contains("20 mg"))
    assertFalse(report.contains("5 mg"))
    assertFalse(report.contains("assertExists"))
    assertTrue(
      report.contains(
        "- dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest#answeringDoseFromReminderLogsIntake: " +
          "java.lang.AssertionError at DoseAnswerEndToEndInstrumentedTest.kt:91",
      ),
    )
    assertTrue(
      report.contains(
        "- dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest#failsWithMessageAttribute: " +
          "java.lang.IllegalStateException",
      ),
    )
    assertTrue(
      report.contains(
        "- dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest#failsWithoutExceptionType: failure",
      ),
    )
    assertTrue(
      report.contains(
        "- dev.marzahn.tabs.android.reminders.DoseAnswerEndToEndInstrumentedTest#failsWithDottedUserText: failure",
      ),
    )
  }

  @Test
  fun findsFailuresInNestedResultDirectoriesAndIgnoresNonTestFiles() {
    val root = Files.createTempDirectory("connected-results").toFile()
    try {
      val nested = root.resolve("flavors/debug").apply { mkdirs() }
      nested.resolve("TEST-emulator-5554-_androidApp-.xml").writeText(
        """
          <testsuite name="dev.marzahn.tabs.SampleTest" tests="1" failures="1">
            <testcase name="broken" classname="dev.marzahn.tabs.SampleTest">
              <failure>AssertionError: boom</failure>
            </testcase>
          </testsuite>
        """.trimIndent(),
      )
      nested.resolve("other.xml").writeText(
        """
          <testsuite name="Ignored" tests="1" failures="1">
            <testcase name="ignored" classname="Ignored"><failure>ignored</failure></testcase>
          </testsuite>
        """.trimIndent(),
      )

      val scan = ConnectedTestFailureReport.scan(root)

      assertEquals(1, scan.failures.size)
      assertEquals("dev.marzahn.tabs.SampleTest", scan.failures.single().className)
      assertEquals("broken", scan.failures.single().testName)
      assertEquals("AssertionError", scan.failures.single().category)
      assertEquals(emptyList(), scan.unreadableFiles)
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun continuesPastTruncatedReportAndReturnsValidFailures() {
    val root = Files.createTempDirectory("connected-truncated").toFile()
    try {
      root.resolve("TEST-a-truncated.xml").writeText("<testsuite name=\"Broken\"><testcase name=\"Examplin 10 mg\"")
      root.resolve("TEST-b-valid.xml").writeText(
        """
          <testsuite name="dev.marzahn.tabs.ValidTest" tests="1" failures="1">
            <testcase name="stillReported" classname="dev.marzahn.tabs.ValidTest">
              <failure type="java.lang.AssertionError">java.lang.AssertionError: secret detail
          	at dev.marzahn.tabs.ValidTest.stillReported(ValidTest.kt:18)</failure>
            </testcase>
          </testsuite>
        """.trimIndent(),
      )

      val scan = ConnectedTestFailureReport.scan(root)

      assertEquals(1, scan.failures.size)
      assertEquals("dev.marzahn.tabs.ValidTest", scan.failures.single().className)
      assertEquals("stillReported", scan.failures.single().testName)
      assertEquals("java.lang.AssertionError", scan.failures.single().category)
      assertEquals("ValidTest.kt:18", scan.failures.single().location)
      assertEquals(listOf("TEST-a-truncated.xml"), scan.unreadableFiles)
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun returnsEmptyResultWhenResultsDirectoryDoesNotExist() {
    val missing = Files.createTempDirectory("connected-missing").toFile().apply { delete() }

    assertEquals(ConnectedTestFailureScan(emptyList()), ConnectedTestFailureReport.scan(missing))
  }

  @Test
  fun formatsReportWithClassNameTestNameCategoryAndLocation() {
    val report = ConnectedTestFailureReport.formatReport(
      listOf(
        ConnectedTestFailure(
          className = "dev.marzahn.tabs.SampleTest",
          testName = "broken",
          category = "java.lang.AssertionError",
          location = "SampleTest.kt:10",
        ),
        ConnectedTestFailure(
          className = "dev.marzahn.tabs.SampleTest",
          testName = "crashed",
          category = "java.lang.RuntimeException",
        ),
      ),
    )

    assertEquals(
      """
        Failed device tests (2):
        - dev.marzahn.tabs.SampleTest#broken: java.lang.AssertionError at SampleTest.kt:10
        - dev.marzahn.tabs.SampleTest#crashed: java.lang.RuntimeException
      """.trimIndent(),
      report,
    )
  }

  @Test
  fun reportsSuiteErrorAlongsideFailedTestCaseWithoutDoubleCounting() {
    val xml = """
      <?xml version='1.0' encoding='UTF-8' ?>
      <testsuite name="dev.marzahn.tabs.SuiteAndCaseTest" tests="1" failures="1" errors="1">
        <error type="java.lang.RuntimeException" message="Suite setup crashed" />
        <testcase name="caseFailure" classname="dev.marzahn.tabs.SuiteAndCaseTest">
          <failure type="java.lang.AssertionError">java.lang.AssertionError: case failed
      	at dev.marzahn.tabs.SuiteAndCaseTest.caseFailure(SuiteAndCaseTest.kt:27)</failure>
        </testcase>
      </testsuite>
    """.trimIndent()

    val failures = ConnectedTestFailureReport.parseXml(xml).failures

    assertEquals(2, failures.size)
    assertEquals("dev.marzahn.tabs.SuiteAndCaseTest", failures[0].className)
    assertEquals("<suite>", failures[0].testName)
    assertEquals("java.lang.RuntimeException", failures[0].category)
    assertEquals("dev.marzahn.tabs.SuiteAndCaseTest", failures[1].className)
    assertEquals("caseFailure", failures[1].testName)
    assertEquals("java.lang.AssertionError", failures[1].category)
    assertEquals("SuiteAndCaseTest.kt:27", failures[1].location)
  }

  @Test
  fun parsesSkippedTestCasesAndOmitsSkipMessagesFromReport() {
    val xml = """
      <?xml version='1.0' encoding='UTF-8' ?>
      <testsuite name="dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest" tests="3" failures="0" skipped="2">
        <testcase name="asNeededMedicationNeverSetsAlarm" classname="dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest" time="0.2" />
        <testcase name="editedTimeFiresAndRemovedAndArchivedTimesDoNotWithCmdAlarm" classname="dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest" time="0.001">
          <skipped />
        </testcase>
        <testcase name="skippedWithReason" classname="dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest" time="0.001">
          <skipped message="Examplin 10 mg skipped" type="org.junit.AssumptionViolatedException">got: false, Examplin 10 mg</skipped>
        </testcase>
      </testsuite>
    """.trimIndent()

    val skipped = ConnectedTestFailureReport.parseXml(xml).skipped
    val report = ConnectedTestFailureReport.formatSkippedReport(skipped)

    assertEquals(
      listOf(
        ConnectedTestSkipped(
          className = "dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest",
          testName = "editedTimeFiresAndRemovedAndArchivedTimesDoNotWithCmdAlarm",
        ),
        ConnectedTestSkipped(
          className = "dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest",
          testName = "skippedWithReason",
        ),
      ),
      skipped,
    )
    assertFalse(report.contains("Examplin", ignoreCase = true))
    assertFalse(report.contains("10 mg"))
    assertFalse(report.contains("AssumptionViolatedException"))
    assertEquals(
      """
        Skipped device tests (2):
        - dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest#editedTimeFiresAndRemovedAndArchivedTimesDoNotWithCmdAlarm
        - dev.marzahn.tabs.android.reminders.ReminderLifecycleAlarmInstrumentedTest#skippedWithReason
      """.trimIndent(),
      report,
    )
  }

  @Test
  fun scansSkippedTestsAlongsideFailuresInResultsDirectory() {
    val root = Files.createTempDirectory("connected-skipped").toFile()
    try {
      root.resolve("TEST-emulator-5554-_androidApp-.xml").writeText(
        """
          <testsuite name="dev.marzahn.tabs.MixedTest" tests="2" failures="1" skipped="1">
            <testcase name="broken" classname="dev.marzahn.tabs.MixedTest">
              <failure>AssertionError: boom</failure>
            </testcase>
            <testcase name="apiGuarded" classname="dev.marzahn.tabs.MixedTest">
              <skipped message="Requires API 31+" />
            </testcase>
          </testsuite>
        """.trimIndent(),
      )

      val scan = ConnectedTestFailureReport.scan(root)

      assertEquals(1, scan.failures.size)
      assertEquals(
        listOf(ConnectedTestSkipped(className = "dev.marzahn.tabs.MixedTest", testName = "apiGuarded")),
        scan.skipped,
      )
    } finally {
      root.deleteRecursively()
    }
  }
}
