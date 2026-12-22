package catalogue

import java.io.File
import java.nio.file.Files
import java.util.SortedMap

private class Lookups(release: Release) {
  val units = mutableMapOf<String, String>()
  val forms = mutableMapOf<String, String>()
  val routes = mutableMapOf<String, String>()

  init {
    release.rows("lookup", "UNIT_OF_MEASURE/INFO", "FORM/INFO", "ROUTE/INFO") { path, row ->
      val table = when (path) {
        "FORM/INFO" -> forms
        "ROUTE/INFO" -> routes
        else -> units
      }
      table[row.getValue("CD")] = row.getValue("DESC")
    }
  }
}

private data class Generic(val name: String, val prescribingStatus: Int?, val form: Form, val recordedForm: String) {
  val selectable = prescribingStatus == 1
}
private data class Product(val generic: String, val name: String)
private data class Pack(val generic: String, val size: String?)

internal class Listing {
  val packSizes = sortedSetOf<String>()
  val recordedForms = sortedSetOf<String>()
}

fun generateCatalogue(archive: File, output: File): CatalogueReport {
  val directory = Files.createTempDirectory("dmd").toFile()
  try {
    val release = Release(directory)
    release.read(archive)
    val report = Selection(release).report
    require(report.entries.isNotEmpty()) { "No eligible dm+d medicines" }
    output.parentFile.mkdirs()
    output.bufferedWriter().use { writer ->
      report.entries.forEach { (entry, listing) ->
        val fields = listOf(entry.name, entry.strength.orEmpty(), entry.form.name) + listing.packSizes
        require(fields.none { '\t' in it || '\n' in it || '\r' in it })
        writer.write(fields.joinToString("\t", postfix = "\n"))
      }
    }
    return report
  } finally {
    directory.deleteRecursively()
  }
}

private class Selection(private val release: Release) {
  private val genericTally = Tally("Generics")
  private val productTally = Tally("Products")
  private val packTally = Tally("Packs")
  private val soldProductTally = Tally("Products with a pack")
  private val genericNameTally = Tally("Names of generics with a pack")

  private val lookups = Lookups(release)
  private val generics = generics()
  private val products = products()
  private val genericPacks = genericPacks()

  val report = CatalogueReport(
    entries(),
    listOf(genericTally, productTally, packTally, soldProductTally, genericNameTally),
  )

  private fun entries(): SortedMap<Presentation, Listing> {
    val packsByProduct = packsByProduct()
    val sold = products.filterKeys { id ->
      soldProductTally.tallyAndAdmit(if (id in packsByProduct) null else "without a surviving pack")
    }
    sold.values.map { it.generic }.distinct().map(generics::getValue).forEach { generic ->
      genericNameTally.tallyAndAdmit(if (generic.selectable) null else "withheld by prescribing status ${generic.prescribingStatus}")
    }
    val entries = sortedMapOf<Presentation, Listing>(
      compareBy(Presentation::name, Presentation::strength, Presentation::form),
    )
    sold.forEach { (id, product) ->
      val generic = generics.getValue(product.generic)
      names(product, generic).forEach { name ->
        val listing = entries.getOrPut(presentation(name, generic.form)) { Listing() }
        listing.packSizes += packsByProduct.getValue(id).mapNotNull(Pack::size)
        listing.recordedForms += generic.recordedForm
      }
    }
    return entries
  }

  private fun names(product: Product, generic: Generic) = listOfNotNull(
    generic.name.takeIf { generic.selectable },
    product.name.takeUnless { it.equals(generic.name, ignoreCase = true) },
  )

  private fun generics(): Map<String, Generic> {
    val medicines = mutableMapOf<String, Row>()
    val forms = mutableMapOf<String, MutableSet<String>>()
    val routes = mutableMapOf<String, MutableSet<String>>()
    release.rows("vmp", "VMPS/VMP", "DRUG_FORM/DFORM", "DRUG_ROUTE/DROUTE") { path, row ->
      val id = row.getValue("VPID")
      when (path) {
        "DRUG_ROUTE/DROUTE" -> routes.getOrPut(id) { sortedSetOf() } += lookups.routes[row["ROUTECD"]] ?: "unknown route"
        "DRUG_FORM/DFORM" -> forms.getOrPut(id) { sortedSetOf() } += lookups.forms[row["FORMCD"]] ?: "unknown form"
        else -> if (genericTally.tallyAndAdmit(reasonToDropGeneric(row))) medicines[id] = row
      }
    }
    return medicines.mapValues { (id, row) ->
      val labels = forms[id].orEmpty()
      val handling = lookups.units[row["UNIT_DOSE_UOMCD"]]?.lowercase()
      val dose = lookups.units[row["UDFS_UOMCD"]]?.lowercase()
      Generic(
        name = row.getValue("NM"),
        prescribingStatus = row.code("PRES_STATCD"),
        form = form(labels.singleOrNull(), handling, dose, routes[id].orEmpty()),
        recordedForm = "${labels.joinToString(" + ").ifEmpty { "no form" }} (${handling ?: dose ?: "no unit"})",
      )
    }
  }

  private fun products(): Map<String, Product> = buildMap {
    release.rows("amp", "AMPS/AMP") { _, row ->
      if (productTally.tallyAndAdmit(reasonToDropProduct(row))) {
        put(row.getValue("APID"), Product(row.getValue("VPID"), row.getValue("NM")))
      }
    }
  }

  private fun genericPacks(): Map<String, Pack> = buildMap {
    release.rows("vmpp", "VMPPS/VMPP") { _, row ->
      if (!row.flagged("INVALID")) put(row.getValue("VPPID"), Pack(row.getValue("VPID"), packSize(row)))
    }
  }

  private fun packSize(row: Row): String? {
    val unit = lookups.units[row["QTY_UOMCD"]]?.takeUnless { it.equals("no value", ignoreCase = true) } ?: return null
    val quantity = row["QTYVAL"]?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
    return "${quantity.stripTrailingZeros().toPlainString()} $unit"
  }

  private fun packsByProduct(): Map<String, List<Pack>> = buildMap<String, MutableList<Pack>> {
    release.rows("ampp", "AMPPS/AMPP") { _, row ->
      if (packTally.tallyAndAdmit(reasonToDropPack(row))) {
        getOrPut(row.getValue("APID")) { mutableListOf() } += genericPacks.getValue(row.getValue("VPPID"))
      }
    }
  }

  private fun reasonToDropGeneric(row: Row) = when {
    row.flagged("INVALID") -> "invalid"
    row.flagged("NON_AVAILCD") -> "not available"
    else -> null
  }

  private fun reasonToDropProduct(row: Row) = when {
    row.flagged("INVALID") -> "invalid"
    row.code("LIC_AUTHCD") !in setOf(1, 4) -> "with licensing authority ${row.code("LIC_AUTHCD")}"
    row.code("AVAIL_RESTRICTCD") != 1 -> "with availability restriction ${row.code("AVAIL_RESTRICTCD")}"
    row["VPID"] !in generics -> "of a dropped generic"
    else -> null
  }

  private fun reasonToDropPack(row: Row): String? {
    val product = products[row["APID"]]
    val genericPack = genericPacks[row["VPPID"]]
    return when {
      row.flagged("INVALID") -> "invalid"
      row.flagged("DISCCD") -> "discontinued"
      product == null -> "of a dropped product"
      genericPack == null -> "of a dropped generic pack"
      product.generic != genericPack.generic -> "of another generic"
      else -> null
    }
  }
}

private fun Row.code(field: String) = get(field)?.toIntOrNull()

private fun Row.flagged(field: String) = code(field) == 1
