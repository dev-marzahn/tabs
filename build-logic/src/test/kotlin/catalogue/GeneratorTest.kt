package catalogue

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class GeneratorTest {
  @Test
  fun onlyEligibleNamesAndTheirSurvivingPackSizesLeaveTheArchive() = withDirectory { dir ->
    val weekly = ByteArrayOutputStream()
    ZipOutputStream(weekly).use { zip ->
      File("../sharedLogic/src/catalogueFixture").listFiles()!!.forEach { file ->
        zip.putNextEntry(ZipEntry("xml/${file.name}"))
        file.inputStream().use { it.copyTo(zip) }
      }
    }
    val archive = dir.resolve("release.zip")
    ZipOutputStream(archive.outputStream()).use { zip ->
      zip.putNextEntry(ZipEntry("weekly.zip"))
      weekly.writeTo(zip)
    }
    val output = dir.resolve("catalogue.tsv")
    generateCatalogue(archive, output)
    assertEquals(
      listOf(
        "Arlune 5mg / Zorala 7mg capsules\t\tCapsule",
        "Lunava modified-release tablets\t50mg\tTablet\t28 tablet\t56 tablet",
        "Lunava oral solution\t250mg/5ml\tLiquid\t125 ml",
        "Moonvale modified-release tablets\t50mg\tTablet\t28 tablet",
      ),
      output.readLines(),
    )
  }

  private data class Medicine(
    val name: String,
    val label: String,
    val handling: String,
    val dose: String = handling,
    val route: String = "Oral",
    val packUnit: String = handling,
  )

  private fun generateEntry(medicine: Medicine) = generateEntries(listOf(medicine)).single()

  private fun generateEntries(medicines: List<Medicine>) = withDirectory { directory ->
    val archive = directory.resolve("release.zip")
    ZipOutputStream(archive.outputStream()).use { zip ->
      fun xml(table: String, row: Medicine.(Int) -> String) {
        zip.putNextEntry(ZipEntry("f_${table}2_week.xml"))
        zip.write("<ROOT>".toByteArray())
        medicines.forEachIndexed { index, medicine -> zip.write(medicine.row(index + 1).toByteArray()) }
        zip.write("</ROOT>".toByteArray())
      }
      xml("lookup") { id -> """
        <UNIT_OF_MEASURE>
          <INFO><CD>${id}1</CD><DESC>$handling</DESC></INFO>
          <INFO><CD>${id}2</CD><DESC>$dose</DESC></INFO>
          <INFO><CD>${id}3</CD><DESC>$packUnit</DESC></INFO>
        </UNIT_OF_MEASURE>
        <FORM><INFO><CD>${id}4</CD><DESC>$label</DESC></INFO></FORM>
        <ROUTE><INFO><CD>${id}5</CD><DESC>$route</DESC></INFO></ROUTE>
      """ }
      xml("vmp") { id -> """
        <VMPS><VMP><VPID>$id</VPID><NM>$name</NM><PRES_STATCD>1</PRES_STATCD>
          <UNIT_DOSE_UOMCD>${id}1</UNIT_DOSE_UOMCD><UDFS_UOMCD>${id}2</UDFS_UOMCD></VMP></VMPS>
        <DRUG_FORM><DFORM><VPID>$id</VPID><FORMCD>${id}4</FORMCD></DFORM></DRUG_FORM>
        <DRUG_ROUTE><DROUTE><VPID>$id</VPID><ROUTECD>${id}5</ROUTECD></DROUTE></DRUG_ROUTE>
      """ }
      xml("amp") { id -> """<AMPS><AMP><APID>${id}7</APID><VPID>$id</VPID><NM>$name</NM>
        <LIC_AUTHCD>1</LIC_AUTHCD><AVAIL_RESTRICTCD>1</AVAIL_RESTRICTCD></AMP></AMPS>""" }
      xml("vmpp") { id -> """<VMPPS><VMPP><VPPID>${id}8</VPPID><VPID>$id</VPID>
        <QTYVAL>10</QTYVAL><QTY_UOMCD>${id}3</QTY_UOMCD></VMPP></VMPPS>""" }
      xml("ampp") { id -> "<AMPPS><AMPP><APID>${id}7</APID><VPPID>${id}8</VPPID></AMPP></AMPPS>" }
    }
    val output = directory.resolve("catalogue.tsv")
    generateCatalogue(archive, output)
    output.readLines().map { it.split('\t') }
  }

  @Test
  fun tubeWeightStaysInTheName() {
    val name = "Example cream 30g tube"
    assertEquals(listOf(name, "", "Cream", "10 g"), generateEntry(Medicine(name, "Cream", "g")))
  }

  @Test
  fun packUnitsKeepTheirSiPrefixes() {
    val entry = generateEntry(Medicine("Example", "Solution for injection", "vial", packUnit = "MBq"))
    assertEquals("10 MBq", entry[3])
  }

  @Test
  fun handlingUnitsAndRoutesDistinguishSimilarPresentations() {
    val cases = mutableMapOf<Medicine, String>()
    fun expect(expected: String, label: String, handling: String, dose: String = handling, route: String = "Oral") {
      val name = "$label ($handling, $dose, $route)"
      cases[Medicine(name, label, handling, dose, route)] = expected
    }
    expect("Sachet", "Oral solution", "sachet", "ml")
    expect("Drops", "Eye drops", "ml", route = "Ocular")
    expect("Patch", "Transdermal patch", "patch", route = "Transdermal")
    expect("Cream", "Cream", "g", route = "Cutaneous")
    expect("Injection", "Solution for injection", "vial", "ml", "Intravenous")
    expect("Other", "Solution for infusion", "vial", "ml", "Intravenous")
    expect("Inhaler", "Pressurised inhalation", "actuation", route = "Inhalation")
    expect("Inhaler", "Inhalation powder", "inhaler", "dose", "Inhalation")
    expect("Other", "Inhalation powder", "capsule", route = "Inhalation")
    expect("Capsule", "Capsule", "Capsule")
    expect("Other", "Capsule", "capsule", route = "Inhalation")
    expect("Other", "Spray", "ml", route = "Nasal")
    expect("Other", "Inhalation powder", "capsule", "dose", "Inhalation")
    expect("Tablet", "Muco-adhesive buccal tablet", "tablet", route = "Buccal")
    expect("Tablet", "Modified-release muco-adhesive buccal tablet", "tablet", route = "Buccal")
    expect("Sachet", "Modified-release granules", "sachet")

    val entries = generateEntries(cases.keys.toList())
    assertEquals(cases.mapKeys { it.key.name }, entries.associate { it[0] to it[2] })
  }

  @Test
  fun releaseDurationStaysInTheNameAlongsideASeparateStrength() {
    val medicine = Medicine("Example 50mg 12-hour modified-release tablets", "12-hour modified-release tablet", "tablet")
    val entry = generateEntry(medicine)
    assertEquals(listOf("Example 12-hour modified-release tablets", "50mg", "Tablet", "10 tablet"), entry)
  }

  @Test
  fun fetchVerifiesArchiveBeforeReportingTheReleaseAndRedactsFailures() = withDirectory { dir ->
    val archive = dir.resolve("download.zip")
    val key = "test-secret"
    val latest = "/trud/api/v1/keys/$key/items/24/releases?latest"
    val download = "https://isd.digital.nhs.uk/download/$key"
    val metadata = """{"releases":[{"name":"Release 5.0","releaseDate":"2026-01-01",
      "archiveFileName":"example.zip","archiveFileUrl":"$download",
      "archiveFileSha256":"BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"}]}"""
    fun fetch(bytes: String, status: Int = 200) = fetchLatest(key, archive) { uri, file ->
      when (uri.toString()) {
        "https://isd.digital.nhs.uk$latest" -> {
          file.writeText(metadata)
          200
        }
        download -> {
          file.writeText(bytes)
          status
        }
        else -> error("Unexpected request")
      }
    }
    assertEquals("example.zip Release 5.0 2026-01-01", fetch("abc"))
    assertEquals("abc", archive.readText())
    assertEquals("TRUD archive SHA-256 mismatch", assertFailsWith<IllegalStateException> { fetch("bad") }.message)
    val failure = assertFailsWith<IllegalStateException> {
      fetchLatest(key, archive) { uri, _ -> throw IOException(uri.toString()) }
    }
    assertFalse(failure.stackTraceToString().contains(key))
    val partial = assertFailsWith<IllegalStateException> { fetch("abc", status = 206) }
    assertEquals(failure.message, partial.message)
    val timeout = assertFailsWith<IllegalStateException> {
      fetchLatest(key, archive) { uri, file ->
        if (uri.toString() == download) {
          file.writeText("a")
          throw java.util.concurrent.TimeoutException(download)
        }
        file.writeText(metadata)
        200
      }
    }
    assertEquals(failure.message, timeout.message)
    assertFalse(timeout.stackTraceToString().contains(key))
  }

  private fun <T> withDirectory(test: (File) -> T): T {
    val directory = Files.createTempDirectory("catalogue-test").toFile()
    return try {
      test(directory)
    } finally {
      directory.deleteRecursively()
    }
  }
}
