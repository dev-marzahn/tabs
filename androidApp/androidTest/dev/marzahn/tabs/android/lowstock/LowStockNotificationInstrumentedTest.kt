package dev.marzahn.tabs.android.lowstock

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.openTabsIntent
import dev.marzahn.tabs.android.reminders.TestShade
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.stock.ShownLowStock
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class LowStockNotificationInstrumentedTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val shade = TestShade()

  @get:Rule
  val compose = createEmptyComposeRule()

  @Test
  fun itSaysHowManyAreLowAndIsTheSameOnTheLockScreen() {
    val titles = mapOf(1 to "1 medication is running low", 2 to "2 medications are running low")

    titles.forEach { (count, title) ->
      AndroidLowStockNotifier(context, shade).show(ShownLowStock(count, Instant.parse("2026-12-15T10:00:00Z")))

      val shown = checkNotNull(shade.active(AndroidLowStockNotifier.NOTIFICATION_ID))
      assertEquals(title, shown.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
      assertEquals("Open Tabs to see which.", shown.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
      assertEquals(Notification.VISIBILITY_PUBLIC, shown.visibility)
    }
  }

  @Test
  fun itsChannelIsSilent() {
    AndroidLowStockNotifier(context)

    val channel = context.getSystemService(NotificationManager::class.java)
      .getNotificationChannel(AndroidLowStockNotifier.CHANNEL_ID)
    assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
    assertNull(channel.sound)
    assertFalse(channel.shouldVibrate())
  }

  @Test
  fun tappingItOpensTodayOverAnotherScreen() {
    GlobalContext.get().get<FirstRunStorage>().markCompleted()
    val settings = hasContentDescription(text(Res.string.home_action_settings))

    launchTabsWithIntentMatchingTheNotificationTap().use {
      compose.click(settings)
      compose.waitUntil { compose.onAllNodes(settings).fetchSemanticsNodes().isEmpty() }

      LowStockIntents.showToday(context).send()

      compose.awaitNode(settings)
    }
  }

  private fun launchTabsWithIntentMatchingTheNotificationTap(): ActivityScenario<MainActivity> =
    ActivityScenario.launch(openTabsIntent(context).setAction(LowStockIntents.ACTION_SHOW_TODAY))
}
