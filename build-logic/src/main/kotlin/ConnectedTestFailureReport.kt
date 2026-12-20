import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.kotlin.dsl.register
import org.w3c.dom.Element
import org.xml.sax.ErrorHandler
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import java.io.File
import java.io.IOException
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class ConnectedTestFailure(
  val className: String,
  val testName: String,
  val category: String,
  val location: String? = null,
)

data class ConnectedTestSkipped(
  val className: String,
  val testName: String,
)

data class ConnectedTestFailureScan(
  val failures: List<ConnectedTestFailure>,
  val skipped: List<ConnectedTestSkipped> = emptyList(),
  val unreadableFiles: List<String> = emptyList(),
)

object ConnectedTestFailureReport {
  private val FAILURE_TAGS = setOf("failure", "error")
  private const val SKIPPED_TAG = "skipped"
  private val QUALIFIED_CLASS_NAME = Regex("""^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)*\.[A-Z][A-Za-z0-9_$]*$""")
  private val THROWABLE_NAME =
    Regex("""^([a-z][a-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_$]*)*\.)?[A-Z][A-Za-z0-9_$]*(Error|Exception|Failure|Throwable)$""")
  private val STACK_FRAME = Regex("""^\s*at\s+([A-Za-z0-9_$.<>]+)\(([A-Za-z0-9_$.]+:\d+)\)\s*$""")

  private val SILENT_ERROR_HANDLER = object : ErrorHandler {
    override fun warning(exception: SAXParseException) = Unit

    override fun error(exception: SAXParseException) {
      throw exception
    }

    override fun fatalError(exception: SAXParseException) {
      throw exception
    }
  }

  fun scan(resultsDir: File): ConnectedTestFailureScan {
    if (!resultsDir.isDirectory) return ConnectedTestFailureScan(emptyList())
    val failures = mutableListOf<ConnectedTestFailure>()
    val skipped = mutableListOf<ConnectedTestSkipped>()
    val unreadableFiles = mutableListOf<String>()
    val reportFiles = resultsDir
      .walkTopDown()
      .filter { it.isFile && it.extension == "xml" && it.name.startsWith("TEST-") }
      .sortedBy { it.path }
    for (file in reportFiles) {
      val relativePath = file.relativeTo(resultsDir).invariantSeparatorsPath
      try {
        val report = parseXml(file.readText())
        failures.addAll(report.failures)
        skipped.addAll(report.skipped)
      } catch (exception: Exception) {
        if (exception !is IOException && exception !is SAXException) throw exception
        unreadableFiles.add(relativePath)
      }
    }
    return ConnectedTestFailureScan(
      failures = failures,
      skipped = skipped,
      unreadableFiles = unreadableFiles,
    )
  }

  fun parseXml(xml: String): ConnectedTestFailureScan {
    val factory = DocumentBuilderFactory.newInstance().apply {
      setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
      setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    val builder = factory.newDocumentBuilder().apply {
      setErrorHandler(SILENT_ERROR_HANDLER)
    }
    val document = builder.parse(InputSource(StringReader(xml)))
    val elements = document.getElementsByTagName("*")
    val failures = mutableListOf<ConnectedTestFailure>()
    val skipped = mutableListOf<ConnectedTestSkipped>()
    for (index in 0 until elements.length) {
      val element = elements.item(index) as? Element ?: continue
      val parent = element.parentNode as? Element ?: continue
      when (element.tagName) {
        in FAILURE_TAGS -> {
          val (className, testName) = identify(parent) ?: continue
          failures.add(
            ConnectedTestFailure(
              className = className,
              testName = testName,
              category = element.failureCategory(),
              location = element.failureLocation(className),
            ),
          )
        }
        SKIPPED_TAG -> {
          val (className, testName) = identify(parent) ?: continue
          skipped.add(ConnectedTestSkipped(className = className, testName = testName))
        }
      }
    }
    return ConnectedTestFailureScan(
      failures = failures,
      skipped = skipped,
    )
  }

  private fun identify(parent: Element): Pair<String, String>? =
    when (parent.tagName) {
      "testsuite" -> parent.getAttribute("name").trim().ifEmpty { "<unknown>" } to "<suite>"
      "testcase" -> {
        val suiteName = (parent.parentNode as? Element)
          ?.takeIf { it.tagName == "testsuite" }
          ?.getAttribute("name")
          .orEmpty()
          .trim()
        val className = parent.getAttribute("classname").trim().ifEmpty { suiteName }.ifEmpty { "<unknown>" }
        val testName = parent.getAttribute("name").trim().ifEmpty { "<unknown>" }
        className to testName
      }
      else -> null
    }

  fun formatReport(failures: List<ConnectedTestFailure>): String =
    buildString {
      appendLine("Failed device tests (${failures.size}):")
      for (failure in failures) {
        val summary = if (failure.location != null) {
          "${failure.category} at ${failure.location}"
        } else {
          failure.category
        }
        appendLine("- ${failure.className}#${failure.testName}: $summary")
      }
    }.trimEnd()

  fun formatSkippedReport(skipped: List<ConnectedTestSkipped>): String =
    buildString {
      appendLine("Skipped device tests (${skipped.size}):")
      for (test in skipped) {
        appendLine("- ${test.className}#${test.testName}")
      }
    }.trimEnd()

  private fun Element.failureCategory(): String {
    val type = getAttribute("type").trim()
    if (QUALIFIED_CLASS_NAME.matches(type) || THROWABLE_NAME.matches(type)) return type
    val firstLine = textContent.orEmpty().lineSequence().map(String::trim).firstOrNull(String::isNotEmpty)
    val leadingToken = firstLine?.substringBefore(':')?.trim().orEmpty()
    if (THROWABLE_NAME.matches(leadingToken)) return leadingToken
    return tagName
  }

  private fun Element.failureLocation(className: String): String? {
    var firstLocation: String? = null
    for (line in textContent.orEmpty().lineSequence()) {
      val match = STACK_FRAME.matchEntire(line) ?: continue
      val target = match.groupValues[1]
      val sourceLocation = match.groupValues[2]
      if (target.startsWith("$className.") || target == className) {
        return sourceLocation
      }
      if (firstLocation == null) {
        firstLocation = sourceLocation
      }
    }
    return firstLocation
  }
}

@UntrackedTask(because = "Prints failed and skipped device tests to the console")
abstract class PrintConnectedTestFailuresTask : DefaultTask() {
  @get:Internal
  abstract val resultsDir: DirectoryProperty

  @TaskAction
  fun printFailures() {
    val scan = ConnectedTestFailureReport.scan(resultsDir.get().asFile)
    for (reportPath in scan.unreadableFiles) {
      logger.warn("Skipped unreadable device test report: $reportPath")
    }
    if (scan.skipped.isNotEmpty()) {
      logger.lifecycle(ConnectedTestFailureReport.formatSkippedReport(scan.skipped))
    }
    if (scan.failures.isNotEmpty()) {
      logger.error(ConnectedTestFailureReport.formatReport(scan.failures))
    }
  }
}

internal fun Project.registerConnectedTestFailureReport(variantName: String) {
  val capitalizedVariant = variantName.replaceFirstChar(Char::uppercase)
  val connectedTaskName = "connected${capitalizedVariant}AndroidTest"
  val reportTask = tasks.register<PrintConnectedTestFailuresTask>(
    "printConnected${capitalizedVariant}AndroidTestFailures",
  ) {
    resultsDir.set(layout.buildDirectory.dir("outputs/androidTest-results/connected/$variantName"))
  }
  tasks.matching { it.name == connectedTaskName }.configureEach {
    finalizedBy(reportTask)
  }
}
