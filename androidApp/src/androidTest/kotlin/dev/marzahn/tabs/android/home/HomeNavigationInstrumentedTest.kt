package dev.marzahn.tabs.android.home

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.util.concurrent.TimeoutException

@RunWith(AndroidJUnit4::class)
class HomeNavigationInstrumentedTest {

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
      assertTrue(
        awaitCondition {
          navigator.currentRoute == Home && findActionButton(contentDescription) != null
        },
      )
      val button = findActionButton(contentDescription)
      assertNotNull(button)
      assertTrue(requireNotNull(button).performAction(AccessibilityNodeInfo.ACTION_CLICK))
      assertTrue(
        awaitCondition {
          navigator.currentRoute == expectedRoute && findActionButton(contentDescription) == null
        },
      )
      assertEquals(expectedRoute, navigator.currentRoute)

      scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
      assertTrue(
        awaitCondition {
          navigator.currentRoute == Home && findActionButton(contentDescription) != null
        },
      )
      assertEquals(Home, navigator.currentRoute)
    }
  }

  private fun findActionButton(contentDescription: String): AccessibilityNodeInfo? {
    val root = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow
    val labelled = findNodeWithContentDescription(root, contentDescription) ?: return null
    return generateSequence(labelled) { it.parent }.firstOrNull { it.isClickable }
  }

  private fun findNodeWithContentDescription(
    node: AccessibilityNodeInfo?,
    contentDescription: String,
  ): AccessibilityNodeInfo? = when {
    node == null -> null
    node.contentDescription?.toString() == contentDescription -> node
    else -> (0 until node.childCount).firstNotNullOfOrNull { index ->
      findNodeWithContentDescription(node.getChild(index), contentDescription)
    }
  }

  private fun awaitCondition(condition: () -> Boolean): Boolean {
    if (condition()) return true
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    return try {
      uiAutomation.executeAndWaitForEvent({}, { condition() }, WINDOW_UPDATE_TIMEOUT_MS)
      true
    } catch (_: TimeoutException) {
      condition()
    }
  }

  private companion object {
    const val FIRST_RUN_PREFS_NAME = "tabs_first_run"
    const val FIRST_RUN_COMPLETED_KEY = "first_run_completed"
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
  }
}
