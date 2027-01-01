package dev.marzahn.tabs.android.home

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.History
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_history
import dev.marzahn.tabs.ui.resources.home_action_medications
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HomeNavigationInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  private var previousFirstRunCompleted = false

  @Before
  fun setUp() {
    val firstRunStorage = GlobalContext.get().get<FirstRunStorage>()
    previousFirstRunCompleted = firstRunStorage.isCompleted()
    firstRunStorage.markCompleted()
  }

  @After
  fun tearDown() {
    if (!previousFirstRunCompleted) {
      ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(FIRST_RUN_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(FIRST_RUN_COMPLETED_KEY)
        .commit()
    }
  }

  @Test
  fun todayHistoryActionOpensHistoryAndBackReturnsToToday() {
    assertTodayTopBarActionOpensRouteAndReturns(
      labelRes = Res.string.home_action_history,
      expectedRoute = History,
    )
  }

  @Test
  fun todayMedicationsActionOpensMedicationsAndBackReturnsToToday() {
    assertTodayTopBarActionOpensRouteAndReturns(
      labelRes = Res.string.home_action_medications,
      expectedRoute = Medications,
    )
  }

  private fun assertTodayTopBarActionOpensRouteAndReturns(
    labelRes: StringResource,
    expectedRoute: TabsRoute,
  ) {
    val contentDescription = runBlocking { getString(labelRes) }
    val navigator = GlobalContext.get().get<TabsNavigator>()

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      val action = hasContentDescription(contentDescription) and hasClickAction()
      compose.waitUntilExactlyOneExists(action, TODAY_LOAD_TIMEOUT_MS)
      compose.runOnIdle { assertEquals(Home, navigator.currentRoute) }

      compose.onNode(action).performClick()
      compose.onNodeWithContentDescription(contentDescription).assertDoesNotExist()
      compose.runOnIdle { assertEquals(expectedRoute, navigator.currentRoute) }

      scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
      compose.onNode(action).assertExists()
      compose.runOnIdle { assertEquals(Home, navigator.currentRoute) }
    }
  }

  private companion object {
    const val FIRST_RUN_PREFS_NAME = "tabs_first_run"
    const val FIRST_RUN_COMPLETED_KEY = "first_run_completed"
    const val TODAY_LOAD_TIMEOUT_MS = 5_000L
  }
}
