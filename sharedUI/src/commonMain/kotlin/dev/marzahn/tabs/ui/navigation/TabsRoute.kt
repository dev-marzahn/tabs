package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey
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

val tabsBackStackConfiguration: SavedStateConfiguration = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) {
      subclass(Home::class)
      subclass(AddMedication::class)
      subclass(DoseAnswer::class)
      subclass(FirstRun::class)
    }
  }
}

internal fun MutableList<NavKey>.popTopRoute() {
  removeAt(lastIndex)
}
