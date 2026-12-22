package dev.marzahn.tabs.logic.catalogue

import dev.marzahn.tabs.logic.model.MedicationForm

data class CatalogueEntry(
  val name: String,
  val strength: String?,
  val form: MedicationForm,
  val packSizes: List<String>,
) {
  internal val searchable = name.lowercase() + " " + strength.orEmpty().lowercase()
}

class Catalogue(internal val entries: List<CatalogueEntry> = bundledEntries()) {
  fun search(query: String): List<CatalogueEntry> {
    if (query.isBlank()) return emptyList()
    val terms = query.trim().lowercase().split(whitespace)
    return entries.filter { entry -> terms.all { it in entry.searchable } }
  }

  private companion object {
    val whitespace = Regex("\\s+")
  }
}

internal expect fun bundledEntries(): List<CatalogueEntry>
