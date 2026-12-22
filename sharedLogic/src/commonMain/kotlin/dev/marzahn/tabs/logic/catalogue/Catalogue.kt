package dev.marzahn.tabs.logic.catalogue

import dev.marzahn.tabs.logic.model.MedicationForm

data class CatalogueEntry(
  val name: String,
  val strength: String?,
  val form: MedicationForm,
  val packSizes: List<String>,
) {
  internal val searchableName = SearchableText(name)
  internal val searchableStrength = SearchableText(strength.orEmpty())
}

class Catalogue(internal val entries:List<CatalogueEntry> = bundledEntries()) {
  private val alphabetical = entries.sortedWith(
    compareBy(CatalogueEntry::searchableName, CatalogueEntry::searchableStrength, CatalogueEntry::form),
  )

  fun search(query: String): List<CatalogueEntry> = CatalogueSearch(query).find(alphabetical)
}

internal expect fun bundledEntries(): List<CatalogueEntry>
