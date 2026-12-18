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
    } finally {
      app.close()
    }
  }
}
