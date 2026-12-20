package dev.marzahn.tabs.logic.catalogue

import dev.marzahn.tabs.logic.model.MedicationForm

internal actual fun bundledEntries(): List<CatalogueEntry> {
  val stream = checkNotNull(Catalogue::class.java.getResourceAsStream("/catalogue.tsv"))
  return stream.bufferedReader().useLines { lines ->
    lines.map { line ->
      val fields = line.split('\t')
      val (name, strength, form) = fields
      CatalogueEntry(name, strength.ifEmpty { null }, MedicationForm.valueOf(form), fields.drop(FIRST_PACK))
    }.toList()
  }
}

private const val FIRST_PACK = 3
