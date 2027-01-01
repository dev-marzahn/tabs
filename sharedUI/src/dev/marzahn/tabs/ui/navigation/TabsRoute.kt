package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@Serializable
sealed interface TabsRoute : NavKey

@Serializable
data object Home : TabsRoute

@Serializable
data object AddMedication : TabsRoute

@Serializable
data class DoseAnswer(val dueAt: LocalDateTime) : TabsRoute

@Serializable
data object FirstRun : TabsRoute

@Serializable
data object Medications : TabsRoute

@Serializable
data object About : TabsRoute

@Serializable
data class EditMedication(val medicationId: Long) : TabsRoute

@Serializable
data class LogIntake(val medicationId: Long? = null) : TabsRoute

@Serializable
data class EditIntake(val intakeId: Long) : TabsRoute

@Serializable
data object History : TabsRoute

@Serializable
data object Settings : TabsRoute

@Serializable
data object SaveBackup : TabsRoute

@Serializable
data object RestoreBackup : TabsRoute

@Serializable
data class Stock(val medicationId: Long) : TabsRoute

@Serializable
data class StockCount(val medicationId: Long, val replacesCount: Boolean) : TabsRoute

@Serializable
data class AddRefill(val medicationId: Long, val openedFromToday: Boolean = false) : TabsRoute

@Serializable
data class LowStockWarning(val medicationId: Long) : TabsRoute

@Composable
internal fun rememberBackStackOpenedOn(route: TabsRoute): NavBackStack<NavKey> = when (route) {
  is DoseAnswer -> rememberNavBackStack(tabsBackStackConfiguration, Home, route)
  else -> rememberNavBackStack(tabsBackStackConfiguration, route)
}

val tabsBackStackConfiguration: SavedStateConfiguration = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) {
      subclass(Home::class)
      subclass(AddMedication::class)
      subclass(DoseAnswer::class)
      subclass(FirstRun::class)
      subclass(Medications::class)
      subclass(About::class)
      subclass(EditMedication::class)
      subclass(LogIntake::class)
      subclass(EditIntake::class)
      subclass(History::class)
      subclass(Settings::class)
      subclass(SaveBackup::class)
      subclass(RestoreBackup::class)
      subclass(Stock::class)
      subclass(StockCount::class)
      subclass(AddRefill::class)
      subclass(LowStockWarning::class)
    }
  }
}

internal fun MutableList<NavKey>.popTopRoute() {
  removeAt(lastIndex)
}
