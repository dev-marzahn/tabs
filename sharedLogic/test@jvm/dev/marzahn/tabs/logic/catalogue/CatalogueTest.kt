package dev.marzahn.tabs.logic.catalogue

import dev.marzahn.tabs.logic.di.logicModule
import dev.marzahn.tabs.logic.model.MedicationForm
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CatalogueTest {
  @Test
  fun searchMatchesEveryFragmentAcrossNameAndStrengthInEitherOrder() {
    val app = koinApplication { modules(logicModule) }
    try {
      val catalogue = app.koin.get<Catalogue>()
      assertTrue(catalogue.search("  ").isEmpty())
      assertTrue(catalogue.search("moon ml").isEmpty())
      assertEquals(
        listOf(CatalogueEntry("Lunava oral solution", "250mg/5ml", MedicationForm.Liquid, listOf("125 ml"))),
        catalogue.search("  5ML   unaV "),
      )
      assertEquals(listOf("28 tablet"), catalogue.search("vale 50").single().packSizes)
      assertEquals(listOf("28 tablet", "56 tablet"), catalogue.search("lun modified").single().packSizes)
      val tablets = "Lunava modified-release tablets"
      val solution = "Lunava oral solution"
      assertEquals(listOf(tablets, solution), catalogue.search("lun").map { it.name })
      assertEquals(listOf(tablets), catalogue.search("50 lun").map { it.name })
      assertEquals(listOf(solution), catalogue.search("5ml").map { it.name })
    } finally {
      app.close()
    }
  }

  @Test
  fun aPartMatchesFromTheStartOfAWordOrNumber() {
    assertMatches(
      "250mg/5ml",
      found = listOf("250", "mg", "5", "5ml", "250mg/5"),
      missed = listOf("50", "0mg", "250mg5"),
    )
    assertMatches("2.5mg", found = listOf("2", "2.5", "mg"), missed = listOf("5", ".5"))
    assertMatches("0.5mg", found = listOf(".5", "0.5", "(.5mg"), missed = listOf("5"))
    assertMatches("1,000 units", found = listOf("1000", "1,000", "1"), missed = listOf("000", "0"))
    assertMatches("10,20 kit", found = listOf("20", "10,20"), missed = listOf("1020"))
    assertMatches("John's balm", found = listOf("johns", "JOHN’S", "john's"), missed = listOf("john-s"))
    assertMatches("John’s balm", found = listOf("johns", "john's"), missed = listOf("john-s"))
    assertMatches(
      "Co-codamol",
      found = listOf("codamol", "co-codamol", "cocodamol", "(co", "co /"),
      missed = listOf("/", "- '"),
    )
    assertMatches("12-hour", found = listOf("hour", "12-hour"), missed = listOf("12hour"))
  }

  @Test
  fun lettersMatchInsideAWordOnlyWhenNothingMatchesFromAStart() {
    val catalogue = catalogueOf("Levothyroxine" to "250mg", "Zorathyr" to null)
    assertEquals(listOf("Levothyroxine"), catalogue.search("thyroxine").map { it.name })
    assertTrue(catalogue.search("thyroxine 50").isEmpty())
    val withThyroid = catalogueOf("Levothyroxine" to null, "Thyroid extract" to null)
    assertEquals(listOf("Thyroid extract"), withThyroid.search("thyro").map { it.name })
    val withApostrophe = catalogueOf("John's balm" to null, "Zelva salve" to null)
    assertEquals(listOf("Zelva salve"), withApostrophe.search("s").map { it.name })
  }

  @Test
  fun resultsShowNameStartsThenWholeNumbersThenNameStrengthAndForm() {
    val catalogue = Catalogue(
      listOf(
        entry("Zelva", "50mg"),
        entry("Zelva", "10mg"),
        entry("Zelva", "5mg", MedicationForm.Other),
        entry("Zelva", "5mg", MedicationForm.Tablet),
        entry("zelva", null),
        entry("Zelva", "1,000mg"),
        entry("Zelva", "2.5mg"),
        entry("Arlune with Zelva", "5mg"),
      ),
    )
    fun shown(query: String) = catalogue.search(query).map { "${it.name} ${it.strength} ${it.form}" }
    assertEquals(
      listOf(
        "zelva null Tablet",
        "Zelva 2.5mg Tablet",
        "Zelva 5mg Tablet",
        "Zelva 5mg Other",
        "Zelva 10mg Tablet",
        "Zelva 50mg Tablet",
        "Zelva 1,000mg Tablet",
        "Arlune with Zelva 5mg Tablet",
      ),
      shown("zel"),
    )
    assertEquals(
      listOf("Zelva 5mg Tablet", "Zelva 5mg Other", "Zelva 50mg Tablet", "Arlune with Zelva 5mg Tablet"),
      shown("5 zel"),
    )
    assertEquals(
      listOf("Arlune with Zelva 5mg Tablet", "Zelva 5mg Tablet", "Zelva 5mg Other", "Zelva 50mg Tablet"),
      shown("5"),
    )
  }

  @Test
  fun entriesThatTieKeepTheCatalogueOrder() {
    val packs = listOf("56 tablet", "28 tablet")
    val catalogue = Catalogue(packs.map { CatalogueEntry("Zelva", "5mg", MedicationForm.Tablet, listOf(it)) })
    assertEquals(packs, catalogue.search("zelva").map { it.packSizes.single() })
  }

  @Test
  fun onlyTheLettersThatMatchedAreMarkedInAName() {
    assertEquals("[Lun]ava with Arlune", marked("Lunava with Arlune", "lun"))
    assertEquals("[5]0mg/[5]ml", marked("50mg/5ml", "5"))
    assertEquals("250mg/[5]ml", marked("250mg/5ml", "5"))
    assertEquals("Levo[thyroxine]", marked("Levothyroxine", "thyroxine"))
    assertEquals("[Co-codamol]", marked("Co-codamol", "cocodamol"))
    assertEquals("[Co]-codamol", marked("Co-codamol", "co-"))
    assertEquals("[John's] balm", marked("John's balm", "johns"))
    assertEquals("[0.5]mg", marked("0.5mg", ".5"))
    assertEquals("[Zelva]", marked("Zelva", "50 zelva", strength = "50mg"))
  }

  private fun assertMatches(name: String, found: List<String>, missed: List<String>) {
    val catalogue = catalogueOf(name to null)
    for (query in found) assertEquals(1, catalogue.search(query).size, "“$query” finds “$name”")
    for (query in missed) assertEquals(0, catalogue.search(query).size, "“$query” misses “$name”")
  }

  private fun marked(name: String, query: String, strength: String? = null): String {
    val places = CatalogueSearch(query).matchedLettersInName(entry(name, strength))
    return buildString {
      name.forEachIndexed { index, char ->
        if (places.any { it.first == index }) append('[')
        append(char)
        if (places.any { it.last == index }) append(']')
      }
    }
  }

  private fun catalogueOf(vararg medications: Pair<String, String?>) =
    Catalogue(medications.map { (name, strength) -> entry(name, strength) })

  private fun entry(name: String, strength: String?, form: MedicationForm = MedicationForm.Tablet) =
    CatalogueEntry(name, strength, form, emptyList())
}
