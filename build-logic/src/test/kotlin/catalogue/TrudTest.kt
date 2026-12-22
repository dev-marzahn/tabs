package catalogue

import java.io.File
import java.net.ConnectException
import java.net.http.HttpConnectTimeoutException
import java.nio.file.NoSuchFileException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeoutException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import org.junit.jupiter.api.io.TempDir

private const val key = "test-secret"
private const val latestUrl = "https://isd.digital.nhs.uk/trud/api/v1/keys/$key/items/24/releases?latest"
private const val archiveUrl = "https://isd.digital.nhs.uk/download/api/v1/keys/$key/content/items/24/example.zip"
private const val refusal = """{"message":"NOT FOUND: No releases found for API key $key, item 24."}"""
private val releaseFields = mapOf(
  "name" to "Release 5.0",
  "releaseDate" to "2026-01-01",
  "archiveFileName" to "example.zip",
  "archiveFileUrl" to archiveUrl,
  "archiveFileSha256" to "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD",
)

private fun answerWith(fields: Map<String, String>) =
  fields.entries.joinToString(",", """{"releases":[{""", "}]}") { (name, value) -> "\"$name\":\"$value\"" }

private fun respond(status: Int, body: String): (File) -> Int = { file ->
  file.writeText(body)
  status
}

private val latestRelease = respond(200, answerWith(releaseFields))

class TrudTest {
  @TempDir
  lateinit var directory: File

  private val archive get() = directory.resolve("download.zip")

  private fun fetch(
    environmentKey: String = key,
    latest: (File) -> Int = latestRelease,
    download: (File) -> Int = respond(200, "abc"),
  ) = fetchLatest(environmentKey, archive) { uri, file ->
    when (uri.toString()) {
      latestUrl -> latest(file)
      archiveUrl -> download(file)
      else -> error("Unexpected request")
    }
  }

  private fun assertFailure(vararg expected: String, fetch: () -> Unit) {
    val failure = assertFailsWith<IllegalStateException> { fetch() }
    expected.forEach { assertContains(failure.message.orEmpty(), it) }
    assertFalse(failure.stackTraceToString().contains(key), "The failure prints the key")
  }

  @Test
  fun aVerifiedArchiveIsReportedByItsRelease() {
    assertEquals("example.zip Release 5.0 2026-01-01", fetch())
    assertEquals("abc", archive.readText())
    assertFailure("downloading the archive failed", "does not match its archiveFileSha256") {
      fetch(download = respond(200, "bad"))
    }
  }

  @Test
  fun whiteSpaceAroundTheKeyIsIgnored() {
    assertEquals("example.zip Release 5.0 2026-01-01", fetch(environmentKey = " $key\r\n"))
  }

  @Test
  fun aKeyBrokenInTheMiddleIsRefusedWithoutPrintingIt() {
    assertFailure("TRUD_API_KEY holds characters") { fetch(environmentKey = "$key\n$key") }
  }

  @Test
  fun aRefusedRequestSaysWhatToFix() {
    val asking = "asking TRUD for the latest release failed"
    assertFailure(asking, "HTTP 400", "refuses the key") { fetch(latest = respond(400, refusal)) }
    assertFailure(asking, "HTTP 401", "refuses the key", "no API access") { fetch(latest = respond(401, refusal)) }
    assertFailure(asking, "HTTP 404", "not subscribed to NHSBSA dm+d") { fetch(latest = respond(404, refusal)) }
    assertFailure(asking, "HTTP 503") { fetch(latest = respond(503, refusal)) }
  }

  @Test
  fun aRefusedDownloadSaysItsStatus() {
    val downloading = "downloading the archive failed"
    assertFailure(downloading, "HTTP 404") { fetch(download = respond(404, refusal)) }
    assertFailure(downloading, "HTTP 206") { fetch(download = respond(206, "abc")) }
  }

  @Test
  fun aNetworkFaultOrTimeoutSaysWhichStepItStopped() {
    assertFailure("asking TRUD for the latest release failed", "network fault (ConnectException)") {
      fetch(latest = { throw ExecutionException(ConnectException(latestUrl)) })
    }
    assertFailure("asking TRUD for the latest release failed", "timeout") {
      fetch(latest = { throw ExecutionException(HttpConnectTimeoutException(latestUrl)) })
    }
    assertFailure("downloading the archive failed", "timeout") {
      fetch(download = { throw TimeoutException(archiveUrl) })
    }
  }

  @Test
  fun aFileThatCannotBeWrittenIsNotCalledANetworkFault() {
    assertFailure("downloading the archive failed", "cannot write the file (NoSuchFileException)") {
      fetch(download = { throw ExecutionException(NoSuchFileException(archiveUrl)) })
    }
  }

  @Test
  fun anUnusableAnswerNamesWhatIsWrong() {
    fun assertUnreadable(reason: String, answer: String) =
      assertFailure("reading TRUD's answer failed", reason) { fetch(latest = respond(200, answer)) }

    listOf("", "<html>$key</html>", """{"releases":[{"name":"$key""").forEach { assertUnreadable("not JSON", it) }
    listOf("[]", "{}", """{"releases":[]}""").forEach { assertUnreadable("releases is missing or empty", it) }
    releaseFields.keys.forEach { field ->
      assertUnreadable("$field is missing", answerWith(releaseFields - field))
      assertUnreadable(field, answerWith(releaseFields + (field to "<$key>")))
    }
    assertUnreadable("name holds the key", answerWith(releaseFields + ("name" to key)))
    assertUnreadable("archiveFileUrl", answerWith(releaseFields + ("archiveFileUrl" to "https://example.com/$key")))
  }
}
