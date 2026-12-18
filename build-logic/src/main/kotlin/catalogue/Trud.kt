package catalogue

import groovy.json.JsonSlurper
import java.io.File
import java.io.OutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.Duration
import java.util.concurrent.TimeUnit

private const val host = "isd.digital.nhs.uk"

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

internal fun fetchLatest(key: String, archive: File, request: (URI, File) -> Int): String {
  fun download(uri: URI, destination: File) {
    check(request(uri, destination) == 200)
  }

  val release = try {
    val latest = URI("https://$host/trud/api/v1/keys/$key/items/24/releases?latest")
    val metadata = Files.createTempFile("trud", ".json").toFile()
    val response = try {
      download(latest, metadata)
      metadata.inputStream().use { JsonSlurper().parse(it) as Map<*, *> }
    } finally {
      metadata.delete()
    }
    val item = (response["releases"] as List<*>).first() as Map<*, *>
    val url = URI(item["archiveFileUrl"] as String)
    require(url.scheme == "https" && url.host == host)
    val description = listOf("archiveFileName", "name", "releaseDate").joinToString(" ") { field ->
      (item[field] as String).also { require(it.matches(Regex("[A-Za-z0-9._ +()-]+")) && !it.contains(key)) }
    }
    download(url, archive)
    val digest = MessageDigest.getInstance("SHA-256")
    DigestInputStream(archive.inputStream(), digest).use { it.transferTo(OutputStream.nullOutputStream()) }
    val hash = digest.digest().joinToString("") { "%02x".format(it) }
    description to hash.equals(item["archiveFileSha256"] as String, ignoreCase = true)
  } catch (_: Exception) {
    error("Cannot fetch dm+d item 24; check TRUD subscription, key and connectivity")
  }
  check(release.second) { "TRUD archive SHA-256 mismatch" }
  return release.first
}
