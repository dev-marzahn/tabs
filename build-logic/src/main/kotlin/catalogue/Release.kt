package catalogue

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants.END_ELEMENT
import javax.xml.stream.XMLStreamConstants.START_ELEMENT

typealias Row = Map<String, String>

private val coreFile = Regex("f_(lookup|vmp|amp|vmpp|ampp)\\d*_(.+)\\.xml", RegexOption.IGNORE_CASE)

internal class Release(private val directory: File) {
  private val files = mutableMapOf<String, File>()
  private val suffixes = mutableSetOf<String>()

  fun read(archive: File) {
    archive.inputStream().buffered().use { extract(it, 0) }
    require(files.size == 5 && suffixes.size == 1) { "Expected one complete weekly dm+d XML set" }
  }

  private fun extract(source: InputStream, depth: Int) {
    require(depth <= 4) { "Too many nested dm+d archives" }
    ZipInputStream(source).use { zip ->
      while (true) {
        val entry = zip.nextEntry ?: break
        val name = entry.name.substringAfterLast('/')
        if (name.endsWith(".zip", ignoreCase = true)) {
          val nested = File.createTempFile("weekly", ".zip", directory)
          nested.outputStream().use { zip.copyTo(it) }
          nested.inputStream().buffered().use { extract(it, depth + 1) }
          continue
        }
        val match = coreFile.matchEntire(name) ?: continue
        val key = match.groupValues[1].lowercase()
        require(key !in files) { "Duplicate dm+d $key file" }
        suffixes += match.groupValues[2]
        val file = directory.resolve("$key.xml")
        file.outputStream().use { zip.copyTo(it) }
        files[key] = file
      }
    }
  }

  fun rows(file: String, vararg paths: String, accept: (String, Row) -> Unit) {
    val factory = XMLInputFactory.newFactory().apply {
      setProperty(XMLInputFactory.SUPPORT_DTD, false)
      setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
    }
    files.getValue(file).inputStream().buffered().use { stream ->
      val xml = factory.createXMLStreamReader(stream)
      val stack = mutableListOf<String>()
      while (xml.hasNext()) {
        when (xml.next()) {
          START_ELEMENT -> {
            val path = "${stack.lastOrNull()}/${xml.localName}"
            if (path in paths) {
              val fields = mutableMapOf<String, String>()
              while (xml.nextTag() == START_ELEMENT) {
                val key = xml.localName
                fields[key] = xml.elementText.trim()
              }
              if (fields["INVALID"]?.toIntOrNull() != 1) accept(path, fields)
            } else {
              stack += xml.localName
            }
          }
          END_ELEMENT -> stack.removeLast()
        }
      }
      xml.close()
    }
  }
}
