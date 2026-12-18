package catalogue

import java.io.File
import java.nio.file.Files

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

private data class Generic(val name: String, val selectable: Boolean, val form: Form)
private data class Product(val parent: String, val entries: List<Presentation>)
private data class Pack(val parent: String, val size: String?)

fun generateCatalogue(archive: File, output: File): Int {
  val directory = Files.createTempDirectory("dmd").toFile()
  try {
    val release = Release(directory)
    release.read(archive)
    val lookups = Lookups(release)
    val products = release.products(release.generics(lookups))
    val entries = release.medicines(products, release.packs(lookups))
    require(entries.isNotEmpty()) { "No eligible dm+d medicines" }
    output.parentFile.mkdirs()
    output.bufferedWriter().use { writer ->
      entries.forEach { (entry, sizes) ->
        val fields = listOf(entry.name, entry.strength.orEmpty(), entry.form.name) + sizes
        require(fields.none { '\t' in it || '\n' in it || '\r' in it })
        writer.write(fields.joinToString("\t", postfix = "\n"))
      }
    }
    return entries.size
  } finally {
    directory.deleteRecursively()
  }
}

private fun Release.generics(lookups: Lookups): Map<String, Generic> {
  val medicines = mutableMapOf<String, Row>()
  val forms = mutableMapOf<String, MutableSet<String?>>()
  val nonOral = mutableSetOf<String>()
  rows("vmp", "VMPS/VMP", "DRUG_FORM/DFORM", "DRUG_ROUTE/DROUTE") { path, row ->
    val id = row.getValue("VPID")
    when (path) {
      "DRUG_ROUTE/DROUTE" -> if (!lookups.routes[row["ROUTECD"]].equals("oral", ignoreCase = true)) nonOral += id
      "DRUG_FORM/DFORM" -> forms.getOrPut(id) { mutableSetOf() } += lookups.forms[row["FORMCD"]]
      else -> if (row["NON_AVAILCD"]?.toIntOrNull() != 1) medicines[id] = row
    }
  }
  return medicines.mapValues { (id, row) ->
    val handling = lookups.units[row["UNIT_DOSE_UOMCD"]]?.lowercase()
    val dose = lookups.units[row["UDFS_UOMCD"]]?.lowercase()
    val form = form(forms[id]?.singleOrNull(), handling, dose, id in nonOral)
    Generic(row.getValue("NM"), row["PRES_STATCD"]?.toIntOrNull() == 1, form)
  }
}

private fun Release.products(generics: Map<String, Generic>): Map<String, Product> = buildMap {
  rows("amp", "AMPS/AMP") { _, row ->
    if (row["LIC_AUTHCD"]?.toIntOrNull() !in setOf(1, 4) || row["AVAIL_RESTRICTCD"]?.toIntOrNull() != 1) return@rows
    val parent = row.getValue("VPID")
    val generic = generics[parent] ?: return@rows
    val name = row.getValue("NM")
    val entries = buildList {
      if (generic.selectable) add(presentation(generic.name, generic.form))
      if (!name.equals(generic.name, ignoreCase = true)) add(presentation(name, generic.form))
    }
    put(row.getValue("APID"), Product(parent, entries))
  }
}

private fun Release.packs(lookups: Lookups): Map<String, Pack> = buildMap {
  rows("vmpp", "VMPPS/VMPP") { _, row ->
    val unit = lookups.units[row["QTY_UOMCD"]]
    val quantity = row["QTYVAL"]?.toBigDecimalOrNull()?.stripTrailingZeros()
    val size = if (unit != null && !unit.equals("no value", ignoreCase = true) && quantity != null && quantity.signum() > 0) {
      "${quantity.toPlainString()} $unit"
    } else null
    put(row.getValue("VPPID"), Pack(row.getValue("VPID"), size))
  }
}

private fun Release.medicines(products: Map<String, Product>, packs: Map<String, Pack>): Map<Presentation, Set<String>> {
  val order = compareBy(Presentation::name, Presentation::strength, Presentation::form)
  val results = sortedMapOf<Presentation, MutableSet<String>>(order)
  rows("ampp", "AMPPS/AMPP") { _, row ->
    if (row["DISCCD"]?.toIntOrNull() == 1) return@rows
    val product = products[row["APID"]] ?: return@rows
    val pack = packs[row["VPPID"]] ?: return@rows
    if (product.parent != pack.parent) return@rows
    product.entries.forEach { entry ->
      val sizes = results.getOrPut(entry) { sortedSetOf() }
      pack.size?.let(sizes::add)
    }
  }
  return results
}
