package catalogue

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

private val fixtureFolder = generateSequence(File("").absoluteFile, File::getParentFile)
  .map { it.resolve("sharedLogic/catalogueFixture") }
  .first(File::isDirectory)

class GeneratorTest {
  @Test
  fun onlyEligibleNamesAndTheirSurvivingPackSizesLeaveTheArchive() = withDirectory { dir ->
    val weekly = ByteArrayOutputStream()
    ZipOutputStream(weekly).use { zip ->
      fixtureFolder.listFiles()!!.forEach { file ->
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
    val report = generateCatalogue(archive, output)
    assertEquals(
      listOf(
        "With a separate strength: 3",
        "With pack sizes: 3",
        "Forms: Capsule 2, Tablet 2, Liquid 1",
        "dm+d forms (units) listed as Other: ",
        "Generics: 4 kept, 1 invalid, 1 not available",
        "Products: 6 kept, 1 invalid, 2 of a dropped generic, 1 with availability restriction 2, 1 with licensing authority 2",
        "Packs: 5 kept, 1 discontinued, 1 invalid, 1 of a dropped generic pack, 5 of a dropped product, 1 of another generic",
        "Products with a pack: 5 kept, 1 without a surviving pack",
      ),
      report.lines(),
    )
    assertEquals(
      listOf(
        "Arlune 5mg / Zorala 7mg capsules\t\tCapsule",
        "Lunava modified-release tablets\t50mg\tTablet\t28 tablet\t56 tablet",
        "Lunava oral solution\t250mg/5ml\tLiquid\t125 ml",
        "Moonvale modified-release tablets\t50mg\tTablet\t28 tablet",
        "Restricted generic\t\tCapsule",
      ),
      output.readLines(),
    )
  }

  private data class Medicine(
    val name: String,
    val label: String,
    val handling: String?,
    val dose: String? = handling,
    val routes: List<String> = listOf("Oral"),
    val packUnit: String = handling ?: "ml",
    val prescribingStatus: Int? = 1,
  )

  private fun generateEntry(medicine: Medicine) = generateEntries(listOf(medicine)).single()

  private fun generateEntries(medicines: List<Medicine>) = withDirectory { directory ->
    val output = directory.resolve("catalogue.tsv")
    generate(medicines, output)
    output.readLines().map { it.split('\t') }
  }

  private fun generate(medicines: List<Medicine>, output: File): CatalogueReport {
    val archive = output.resolveSibling("release.zip")
    ZipOutputStream(archive.outputStream()).use { zip ->
      fun xml(table: String, row: Medicine.(Int) -> String) {
        zip.putNextEntry(ZipEntry("f_${table}2_week.xml"))
        zip.write("<ROOT>".toByteArray())
        medicines.forEachIndexed { index, medicine -> zip.write(medicine.row(index + 1).toByteArray()) }
        zip.write("</ROOT>".toByteArray())
      }
      xml("lookup") { id -> """
        <UNIT_OF_MEASURE>
          ${handling?.let { "<INFO><CD>${id}1</CD><DESC>$it</DESC></INFO>" }.orEmpty()}
          ${dose?.let { "<INFO><CD>${id}2</CD><DESC>$it</DESC></INFO>" }.orEmpty()}
          <INFO><CD>${id}3</CD><DESC>$packUnit</DESC></INFO>
        </UNIT_OF_MEASURE>
        <FORM><INFO><CD>${id}4</CD><DESC>$label</DESC></INFO></FORM>
        <ROUTE>${routes.joinToString("") { "<INFO><CD>$id$it</CD><DESC>$it</DESC></INFO>" }}</ROUTE>
      """ }
      xml("vmp") { id -> """
        <VMPS><VMP><VPID>$id</VPID><NM>$name</NM>
          ${prescribingStatus?.let { "<PRES_STATCD>$it</PRES_STATCD>" }.orEmpty()}
          ${handling?.let { "<UNIT_DOSE_UOMCD>${id}1</UNIT_DOSE_UOMCD>" }.orEmpty()}
          ${dose?.let { "<UDFS_UOMCD>${id}2</UDFS_UOMCD>" }.orEmpty()}</VMP></VMPS>
        <DRUG_FORM><DFORM><VPID>$id</VPID><FORMCD>${id}4</FORMCD></DFORM></DRUG_FORM>
        <DRUG_ROUTE>
          ${routes.joinToString("") { "<DROUTE><VPID>$id</VPID><ROUTECD>$id$it</ROUTECD></DROUTE>" }}
        </DRUG_ROUTE>
      """ }
      xml("amp") { id -> """<AMPS><AMP><APID>${id}7</APID><VPID>$id</VPID><NM>$name</NM>
        <LIC_AUTHCD>1</LIC_AUTHCD><AVAIL_RESTRICTCD>1</AVAIL_RESTRICTCD></AMP></AMPS>""" }
      xml("vmpp") { id -> """<VMPPS><VMPP><VPPID>${id}8</VPPID><VPID>$id</VPID>
        <QTYVAL>10</QTYVAL><QTY_UOMCD>${id}3</QTY_UOMCD></VMPP></VMPPS>""" }
      xml("ampp") { id -> "<AMPPS><AMPP><APID>${id}7</APID><VPPID>${id}8</VPPID></AMPP></AMPPS>" }
    }
    return generateCatalogue(archive, output)
  }

  @Test
  fun aGenericIsListedWhateverItsPrescribingStatus() {
    val names = mapOf(1 to "Alpha", 2 to "Beta", 4 to "Gamma", 9 to "Iota", null to "Kappa")
    val entries = generateEntries(
      names.map { (status, name) -> Medicine("$name 50mg tablets", "Tablet", "tablet", prescribingStatus = status) },
    )
    assertEquals(names.values.map { listOf("$it tablets", "50mg", "Tablet", "10 tablet") }, entries)
  }

  @Test
  fun packWeightsStayInTheName() {
    val names = listOf("Example cream 30g tube", "Example granules 7g sachets", "Example poultice 100g pouches")
    val entries = generateEntries(names.map { Medicine(it, "Cream", null) })
    assertEquals(names.map { it to "" }, entries.map { it[0] to it[1] })
  }

  @Test
  fun aLiteralStrengthIsSeparatedInEveryForm() {
    val strengths = mapOf(
      "Alpha 500mg powder for solution for injection vials" to "500mg",
      "Beta 1,000unit powder for solution for injection vials" to "1,000unit",
      "Gamma 21mg/24hours transdermal patches" to "21mg/24hours",
      "Iota 30million units/0.5ml solution for injection vials" to "30million units/0.5ml",
      "Kappa 18million unit powder for solution for injection vials" to "18million unit",
      "Lambda 150mmol/1.5litre infusion bags" to "150mmol/1.5litre",
      "Mu 2800ppm toothpaste" to "2800ppm",
      "Nu 2mg/application foam enema" to "2mg/application",
      "Theta 1.5g suppositories" to "1.5g",
      "Xi 500micrograms/actuation transdermal gel" to "500micrograms/actuation",
    )
    val entries = generateEntries(strengths.keys.map { Medicine(it, "Unlisted form", null) })
    assertEquals(strengths.map { (name, strength) -> name.replace("$strength ", "") to strength }, entries.map { it[0] to it[1] })
  }

  @Test
  fun theReportCountsTheRecordedFormsListedAsOther() = withDirectory { directory ->
    val medicines = listOf(
      Medicine("Alpha", "Ointment", null),
      Medicine("Beta", "Ointment", null),
      Medicine("Gamma", "Oral solution", "unit dose", "ml"),
    )
    assertEquals(
      "dm+d forms (units) listed as Other: Ointment (no unit) 2, Oral solution (unit dose) 1",
      generate(medicines, directory.resolve("catalogue.tsv")).lines().single { "listed as Other" in it },
    )
  }

  @Test
  fun packUnitsKeepTheirSiPrefixes() {
    val entry = generateEntry(Medicine("Example", "Solution for injection", "vial", packUnit = "MBq"))
    assertEquals("10 MBq", entry[3])
  }

  @Test
  fun handlingUnitsAndRoutesDistinguishSimilarPresentations() {
    val cases = mutableMapOf<Medicine, String>()
    fun expect(
      expected: String,
      label: String,
      handling: String?,
      dose: String? = handling,
      route: String = "Oral",
      otherRoutes: List<String> = emptyList(),
    ) {
      val routes = listOf(route) + otherRoutes
      val name = "$label ($handling, $dose, $routes)"
      cases[Medicine(name, label, handling, dose, routes)] = expected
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
    expect("Tablet", "Oral tablet", "tablet")
    expect("Capsule", "Oral capsule", "capsule")
    expect("Capsule", "Gastro-resistant capsule", "capsule", otherRoutes = listOf("Gastroenteral"))
    expect("Other", "Vaginal capsule", "capsule", route = "Vaginal")
    expect("Cream", "Cutaneous cream", null, route = "Cutaneous")
    expect("Cream", "Nasal cream", null, route = "Nasal")
    expect("Cream", "Rectal cream", null, route = "Rectal")
    expect("Cream", "Transdermal cream", null, route = "Transdermal")
    expect("Cream", "Vaginal cream", null, route = "Vaginal")
    expect("Liquid", "Oral solution", null)
    expect("Liquid", "Oral suspension", null)
    expect("Liquid", "Oral liquid", null)
    expect("Liquid", "Oral solution", "spoonful", "ml")
    expect("Liquid", "Oral suspension", "spoonful", "ml")
    expect("Liquid", "Oral liquid", "spoonful", "ml")
    expect("Other", "Oral solution", "unit dose", "ml")
    expect("Drops", "Modified-release drops", null, route = "Ocular")
    expect("Injection", "Prolonged-release solution for injection", "vial", "ml", "Subcutaneous")
    expect("Injection", "Prolonged-release suspension for injection", "vial", "ml", "Intramuscular")
    expect("Sachet", "Oral granules", "sachet")
    expect("Sachet", "Oral powder", "sachet")
    expect("Sachet", "Gastro-resistant granules", "sachet")
    expect("Sachet", "Effervescent granules", "sachet")
    expect("Sachet", "Effervescent powder", "sachet")

    val entries = generateEntries(cases.keys.toList())
    assertEquals(cases.mapKeys { it.key.name }, entries.associate { it[0] to it[2] })
  }

  @Test
  fun releaseDurationStaysInTheNameAlongsideASeparateStrength() {
    val medicine = Medicine("Example 50mg 12-hour modified-release tablets", "12-hour modified-release tablet", "tablet")
    val entry = generateEntry(medicine)
    assertEquals(listOf("Example 12-hour modified-release tablets", "50mg", "Tablet", "10 tablet"), entry)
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
