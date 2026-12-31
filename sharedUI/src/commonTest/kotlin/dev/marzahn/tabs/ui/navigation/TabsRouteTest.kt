package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TabsRouteTest {
  private val json = Json {
    serializersModule = tabsBackStackConfiguration.serializersModule
  }
  private val serializer = PolymorphicSerializer(NavKey::class)

  @Test
  fun routesRoundTripThroughBackStackSerializer() {
    val routes: List<NavKey> = listOf(
      Home,
      AddMedication,
      DoseAnswer(dueAt = LocalDateTime(2026, 12, 15, 8, 30)),
      FirstRun,
      Medications,
      About,
      EditMedication(medicationId = 42L),
      LogIntake(),
      LogIntake(medicationId = 42L),
      EditIntake(intakeId = 7L),
      History,
      Settings,
      SaveBackup,
      RestoreBackup,
      Stock(medicationId = 42L),
      StockCount(medicationId = 42L, replacesCount = true),
      AddRefill(medicationId = 42L),
      AddRefill(medicationId = 42L, openedFromToday = true),
      LowStockWarning(medicationId = 42L),
    )

    for (route in routes) {
      val encoded = json.encodeToString(serializer, route)
      val decoded = json.decodeFromString(serializer, encoded)
      assertEquals(route, decoded)
    }
  }

  @Test
  fun popTopRouteRemovesLastEntry() {
    val backStack = mutableListOf<NavKey>(Home, AddMedication)
    backStack.popTopRoute()
    assertEquals(listOf<NavKey>(Home), backStack)
  }

  @Test
  fun popTopRouteThrowsOnEmptyBackStack() {
    val backStack = mutableListOf<NavKey>()
    assertFailsWith<IndexOutOfBoundsException> {
      backStack.popTopRoute()
    }
  }
}
