package dev.marzahn.tabs.logic.catalogue

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlin.test.Test
import kotlin.test.assertEquals

class PackSizesTest {
  private val examplin = Medication(
    name = "Examplin",
    strength = "10 mg",
    form = MedicationForm.Tablet,
    unit = "tablet",
  )

  @Test
  fun everyEqualEntryGivesItsPackSizesOnceAndSmallestFirst() {
    val catalogue = Catalogue(
      listOf(
        entry("Examplin", "10 mg", MedicationForm.Tablet, "100 tablet", "28 tablet"),
        entry("EXAMPLIN", "10  MG", MedicationForm.Tablet, "56 tablet", "28 tablet"),
      ),
    )
    assertEquals(listOf("28", "56", "100"), catalogue.offers(examplin))
    val typedLoosely = examplin.copy(name = " exAmplin  ", strength = " 10   Mg")
    assertEquals(listOf("28", "56", "100"), catalogue.offers(typedLoosely))
  }

  @Test
  fun aMedicationThatDiffersInNameStrengthOrFormGetsNone() {
    val catalogue = Catalogue(
      listOf(
        entry("Examplin", "10 mg", MedicationForm.Tablet, "28 tablet"),
        entry("Samplex", null, MedicationForm.Tablet, "30 tablet"),
      ),
    )
    val different = listOf(
      examplin.copy(name = "Examplin tablets"),
      examplin.copy(name = "Exampli"),
      examplin.copy(strength = "100 mg"),
      examplin.copy(strength = null),
      examplin.copy(form = MedicationForm.Capsule),
      examplin.copy(name = "Samplex"),
    )
    for (medication in different) assertEquals(emptyList(), catalogue.offers(medication), "$medication")
    assertEquals(listOf("30"), catalogue.offers(examplin.copy(name = "Samplex", strength = null)))
  }

  @Test
  fun aPackIsOfferedOnlyInTheMedicationsUnitSingularOrPlural() {
    assertOffers(MedicationForm.Tablet, unit = "Tablets", packs = listOf("28 tablet", "5 ml"), offered = listOf("28"))
    assertOffers(MedicationForm.Patch, unit = "patch", packs = listOf("4 patches"), offered = listOf("4"))
    assertOffers(MedicationForm.Other, unit = "suppositories", packs = listOf("12 suppository"), offered = listOf("12"))
    assertOffers(MedicationForm.Other, unit = "sprays", packs = listOf("60 spray"), offered = listOf("60"))
    assertOffers(MedicationForm.Liquid, unit = "ml", packs = listOf("125 ml", "2.5 ml"), offered = listOf("2.5", "125"))
    assertOffers(MedicationForm.Injection, unit = "injection", packs = listOf("5 vial"), offered = emptyList())
    assertOffers(MedicationForm.Cream, unit = "application", packs = listOf("30 gram"), offered = emptyList())
  }

  @Test
  fun dosesAndActuationsCountAsPuffsOnlyForAnInhalerCountedInPuffs() {
    val packs = listOf("200 dose", "120 actuations", "60 puff", "1 inhaler")
    assertOffers(MedicationForm.Inhaler, unit = "puffs", packs = packs, offered = listOf("60", "120", "200"))
    assertOffers(MedicationForm.Inhaler, unit = "dose", packs = packs, offered = listOf("200"))
    assertOffers(MedicationForm.Other, unit = "puff", packs = packs, offered = listOf("60"))
  }

  @Test
  fun missingAndUnreadablePackSizesAreLeftOut() {
    assertOffers(MedicationForm.Tablet, unit = "tablet", packs = emptyList(), offered = emptyList())
    assertOffers(
      MedicationForm.Tablet,
      unit = "tablet",
      packs = listOf("", " ", "28", "tablet", "many tablet", "0 tablet", "-7 tablet", "2 x 14 tablet", "56 tablet"),
      offered = listOf("56"),
    )
  }

  private fun assertOffers(form: MedicationForm, unit: String, packs: List<String>, offered: List<String>) {
    val catalogue = Catalogue(listOf(entry("Examplin", "10 mg", form, *packs.toTypedArray())))
    assertEquals(offered, catalogue.offers(examplin.copy(form = form, unit = unit)), "$form in $unit from $packs")
  }

  private fun Catalogue.offers(medication: Medication) = packSizesFor(medication).map { it.toDecimalString() }

  private fun entry(name: String, strength: String?, form: MedicationForm, vararg packs: String) =
    CatalogueEntry(name, strength, form, packs.toList())
}
