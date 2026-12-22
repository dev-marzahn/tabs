package dev.marzahn.tabs.logic.catalogue

class CatalogueSearch(query: String) {
  private val parts = query.foldedForSearch().split(whitespace).mapNotNull(::searchedPart)

  internal fun find(entries: List<CatalogueEntry>): List<CatalogueEntry> {
    if (parts.isEmpty()) return emptyList()
    return entries.mapNotNull { match(it, MatchStart.WordOrNumber) }
      .ifEmpty { entries.mapNotNull { match(it, MatchStart.AnyLetterOrNumber) } }
      .sortedWith(bestFirst)
      .map { it.entry }
  }

  fun matchedLettersInName(entry: CatalogueEntry): List<IntRange> {
    val match = match(entry, MatchStart.WordOrNumber) ?: match(entry, MatchStart.AnyLetterOrNumber)
    return match?.places.orEmpty().flatMap { it.inName }.map { it.letters }
  }

  private fun match(entry: CatalogueEntry, start: MatchStart): Match? {
    val places = parts.map { part ->
      PartPlaces(entry.searchableName.places(part, start), entry.searchableStrength.places(part, start))
        .takeUnless { it.isEmpty } ?: return null
    }
    return Match(entry, places)
  }

  private class PartPlaces(val inName: List<Place>, private val inStrength: List<Place>) {
    val isEmpty get() = inName.isEmpty() && inStrength.isEmpty()
    val beginsName get() = inName.any { it.letters.first == 0 }
    val matchesWholeNumbers get() = (inName + inStrength).any { !it.endsInsideNumber }
  }

  private class Match(val entry: CatalogueEntry, val places: List<PartPlaces>) {
    val nameBeginsWithAPart = places.any { it.beginsName }
    val everyNumberIsWhole = places.all { it.matchesWholeNumbers }
  }

  private companion object {
    val whitespace = Regex("\\s+")
    val bestFirst = compareByDescending(Match::nameBeginsWithAPart).thenByDescending(Match::everyNumberIsWhole)

    fun searchedPart(typed: String): String? {
      val start = typed.indexOfFirst { it.isLetterOrNumeral() }
      return when {
        start < 0 -> null
        typed[start].isNumeral() && typed.getOrNull(start - 1) == '.' -> "0" + typed.substring(start - 1)
        else -> typed.substring(start)
      }
    }
  }
}
