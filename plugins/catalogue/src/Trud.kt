package catalogue

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.URI
import java.net.URISyntaxException
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val host = "isd.digital.nhs.uk"
private val keyPattern = Regex("[A-Za-z0-9_-]+")
private val labelPattern = Regex("[A-Za-z0-9._ +()-]+")
private val sha256Pattern = Regex("[A-Fa-f0-9]{64}")

private enum class FetchStep(val description: String) {
  AskForLatestRelease("asking TRUD for the latest release"),
  ReadAnswer("reading TRUD's answer"),
  DownloadArchive("downloading the archive"),
}

private class TrudRelease(val description: String, val archiveUrl: URI, val archiveSha256: String)

internal fun fetchLatest(key: String, archive: File): String =
  HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build().use { client ->
    fetchLatest(key, archive) { uri, file ->
      val request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(5)).build()
      val transfer = client.sendAsync(request, HttpResponse.BodyHandlers.ofFile(file.toPath(), CREATE, WRITE, TRUNCATE_EXISTING))
      try {
        transfer.get(5, TimeUnit.MINUTES).statusCode()
      } finally {
        if (!transfer.isDone) transfer.cancel(true)
      }
    }
  }

internal fun fetchLatest(environmentKey: String, archive: File, request: (URI, File) -> Int): String {
  val key = environmentKey.trim()
  check(key.matches(keyPattern)) {
    "Cannot fetch dm+d: TRUD_API_KEY holds characters that no TRUD key has. Copy the key again from the TRUD account page"
  }
  val release = askForLatestRelease(key, request)
  requestFile(FetchStep.DownloadArchive, release.archiveUrl, archive, request)
  if (!sha256(archive).equals(release.archiveSha256, ignoreCase = true)) {
    fail(FetchStep.DownloadArchive, "the archive does not match its archiveFileSha256")
  }
  return release.description
}

private fun askForLatestRelease(key: String, request: (URI, File) -> Int): TrudRelease {
  val latest = URI("https://$host/trud/api/v1/keys/$key/items/24/releases?latest")
  val answer = Files.createTempFile("trud", ".json").toFile()
  return try {
    requestFile(FetchStep.AskForLatestRelease, latest, answer, request)
    readRelease(answer, key)
  } finally {
    answer.delete()
  }
}

private fun readRelease(answer: File, key: String): TrudRelease {
  val content = parseObjectOrArray(answer.readText()) ?: fail(FetchStep.ReadAnswer, "it is not JSON")
  val releases = (content as? JsonObject)?.get("releases") as? JsonArray
  val latest = releases?.firstOrNull() as? JsonObject ?: fail(FetchStep.ReadAnswer, "releases is missing or empty")

  fun field(name: String): String =
    (latest[name] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: fail(FetchStep.ReadAnswer, "$name is missing or not text")

  fun label(name: String): String = field(name).also {
    if (!it.matches(labelPattern)) fail(FetchStep.ReadAnswer, "$name is empty or holds unexpected characters")
    if (it.contains(key)) fail(FetchStep.ReadAnswer, "$name holds the key")
  }

  val sha256 = field("archiveFileSha256")
  if (!sha256.matches(sha256Pattern)) fail(FetchStep.ReadAnswer, "archiveFileSha256 is not a SHA-256")
  return TrudRelease(
    description = listOf("archiveFileName", "name", "releaseDate").joinToString(" ", transform = ::label),
    archiveUrl = trudUrl(field("archiveFileUrl")) ?: fail(FetchStep.ReadAnswer, "archiveFileUrl is not an https address on $host"),
    archiveSha256 = sha256,
  )
}

private fun parseObjectOrArray(text: String): JsonElement? = try {
  Json.parseToJsonElement(text).takeIf { it is JsonObject || it is JsonArray }
} catch (_: SerializationException) {
  null
}

private fun trudUrl(address: String): URI? = try {
  URI(address).takeIf { it.scheme == "https" && it.host == host }
} catch (_: URISyntaxException) {
  null
}

private fun requestFile(step: FetchStep, uri: URI, destination: File, request: (URI, File) -> Int) {
  val status = try {
    request(uri, destination)
  } catch (failure: Exception) {
    fail(step, explainFault(if (failure is ExecutionException) failure.cause ?: failure else failure))
  }
  if (status != 200) fail(step, explainStatus(step, status))
}

private fun explainFault(fault: Throwable): String = when (fault) {
  is TimeoutException, is HttpTimeoutException -> "timeout"
  is FileSystemException -> "cannot write the file (${fault.javaClass.simpleName})"
  is IOException -> "network fault (${fault.javaClass.simpleName})"
  else -> fault.javaClass.simpleName
}

private fun explainStatus(step: FetchStep, status: Int): String = when {
  step == FetchStep.AskForLatestRelease && status in 400..401 ->
    "HTTP $status. TRUD refuses the key: it is wrong or out of date (a new account email or password replaces it), " +
      "or the account has no API access. Compare TRUD_API_KEY with the key on the TRUD account page"
  step == FetchStep.AskForLatestRelease && status == 404 ->
    "HTTP 404. The key's account is not subscribed to NHSBSA dm+d (item 24). Subscribe to it on TRUD"
  step == FetchStep.DownloadArchive && status == 404 -> "HTTP 404, which TRUD answers for every download error"
  else -> "HTTP $status"
}

private fun fail(step: FetchStep, reason: String): Nothing = error("Cannot fetch dm+d: ${step.description} failed: $reason")

private fun sha256(file: File): String {
  val digest = MessageDigest.getInstance("SHA-256")
  DigestInputStream(file.inputStream(), digest).use { it.transferTo(OutputStream.nullOutputStream()) }
  return digest.digest().joinToString("") { "%02x".format(it) }
}
