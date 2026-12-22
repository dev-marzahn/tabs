package dev.marzahn.tabs.logic.catalogue

internal enum class MatchStart { WordOrNumber, AnyLetterOrNumber }

internal class Place(val letters: IntRange, val endsInsideNumber: Boolean)

internal class SearchableText(original: String) : Comparable<SearchableText> {
  private val text = original.foldedForSearch()
  private val numbers = number.findAll(text)
    .map { NumberInText(it.range, size = it.value.replace(",", "").toDouble()) }
    .toList()

  fun places(part: String, start: MatchStart): List<Place> =
    text.indices
      .filter { text[it] == part.first() && canStart(it, start) }
      .mapNotNull { placeAt(it, part) }

  override fun compareTo(other: SearchableText): Int {
    var index = 0
    var otherIndex = 0
    while (index < text.length && otherIndex < other.text.length) {
      val number = numberStartingAt(index)
      val otherNumber = other.numberStartingAt(otherIndex)
      val order = if (number != null && otherNumber != null) {
        index = number.range.last
        otherIndex = otherNumber.range.last
        number.size.compareTo(otherNumber.size)
      } else {
        text[index].compareTo(other.text[otherIndex])
      }
      if (order != 0) return order
      index++
      otherIndex++
    }
    return (text.length - index).compareTo(other.text.length - otherIndex)
  }

  private fun placeAt(start: Int, part: String): Place? {
    var next = start
    var lastMatched = start
    for (typed in part) {
      while (next < text.length && text[next] != typed && canBeLeftOut(next)) next++
      if (text.getOrNull(next) != typed) return null
      if (typed.isLetterOrNumeral()) lastMatched = next
      next++
    }
    return Place(start..lastMatched, endsInsideNumber = isInsideNumber(next))
  }

  private fun canStart(index: Int, start: MatchStart) = when {
    !text[index].isLetter() -> numberStartingAt(index) != null
    start == MatchStart.AnyLetterOrNumber -> true
    else -> !hasLetterAt(index - 1) && !(text.getOrNull(index - 1) == '\'' && hasLetterAt(index - 2))
  }

  private fun canBeLeftOut(index: Int) = when (text[index]) {
    '\'' -> true
    '-' -> hasLetterAt(index - 1) && hasLetterAt(index + 1)
    ',' -> isInsideNumber(index)
    else -> false
  }

  private fun hasLetterAt(index: Int) = text.getOrNull(index)?.isLetter() == true

  private fun numberStartingAt(index: Int) =
    if (text[index].isNumeral()) numbers.find { it.range.first == index } else null

  private fun isInsideNumber(index: Int) = numbers.any { index > it.range.first && index <= it.range.last }

  private class NumberInText(val range: IntRange, val size: Double)

  private companion object {
    val number = Regex("""(?:[0-9]{1,3}(?:,[0-9]{3})+(?![0-9])|[0-9]+)(?:\.[0-9]+)?""")
  }
}

internal fun String.foldedForSearch(): String = buildString(length) {
  for (char in this@foldedForSearch) append(if (char in CURLY_APOSTROPHES) '\'' else char.lowercaseChar())
}

internal fun Char.isLetterOrNumeral() = isLetter() || isNumeral()

internal fun Char.isNumeral() = this in '0'..'9'

private const val CURLY_APOSTROPHES = "\u2018\u2019"
