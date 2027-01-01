package catalogue

import java.io.File

internal class Tally(private val records: String) {
  private var kept = 0
  private val dropped = sortedMapOf<String, Int>()

  fun tallyAndAdmit(reasonToDrop: String?): Boolean {
    if (reasonToDrop == null) kept++ else dropped.merge(reasonToDrop, 1, Int::plus)
    return reasonToDrop == null
  }

  override fun toString() =
    "$records: $kept kept" + dropped.entries.joinToString("") { (reason, count) -> ", $count $reason" }
}

class CatalogueReport internal constructor(internal val entries: Map<Presentation, Listing>, private val tallies: List<Tally>) {
  fun describe(release: String, output: File): List<String> =
    listOf("Catalogue: ${entries.size} entries, ${output.length()} bytes, dm+d $release") + lines().map { "  $it" }

  internal fun lines(): List<String> = listOf(
    "With a separate strength: ${entries.keys.count { it.strength != null }}",
    "With pack sizes: ${entries.values.count { it.packSizes.isNotEmpty() }}",
    "Forms: ${mostFirst(entries.keys.map { it.form.name })}",
    "dm+d forms (units) listed as Other: ${mostFirst(entries.filterKeys { it.form == Form.Other }.values.flatMap { it.recordedForms })}",
  ) + tallies.map(Tally::toString)

  private fun mostFirst(names: List<String>) = names.groupingBy { it }.eachCount().entries
    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    .joinToString { (name, count) -> "$name $count" }
}
