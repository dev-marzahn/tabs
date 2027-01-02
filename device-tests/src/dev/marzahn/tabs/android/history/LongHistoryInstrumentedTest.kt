package dev.marzahn.tabs.android.history

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.room.execSQL
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.APP_UPDATE_TIMEOUT_MILLIS
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_day_yesterday
import dev.marzahn.tabs.ui.resources.history_previous_day
import dev.marzahn.tabs.ui.resources.history_tab_adherence
import dev.marzahn.tabs.ui.resources.home_action_history
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LongHistoryInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val koin = GlobalContext.get()

  @Before
  fun recordALongHistory() = runBlocking {
    koin.get<FirstRunStorage>().markCompleted()
    koin.get<TabsDatabase>().answerEveryDoseUntilYesterday()
  }

  @Test
  fun todayAndHistoryOpenOnTheRightDaysWith200000Intakes() {
    ActivityScenario.launch(MainActivity::class.java).use {
      val dose = hasContentDescription("Examplin", substring = true)
      val taken = hasContentDescription("taken at", substring = true)
      compose.waitUntilAtLeastOneExists(dose and !taken, APP_UPDATE_TIMEOUT_MILLIS)

      compose.click(hasContentDescription(text(Res.string.home_action_history)))
      compose.click(hasContentDescription(text(Res.string.history_previous_day)))
      compose.awaitNode(hasText(text(Res.string.history_day_yesterday)))
      compose.awaitNode(dose and hasContentDescription("8:05", substring = true))
      compose.awaitNode(
        hasContentDescription("Samplex", substring = true) and hasContentDescription("8:30", substring = true),
      )

      compose.click(hasText(text(Res.string.history_tab_adherence)))
      compose.awaitNode(dose and hasContentDescription("Last 30 days: $DOSES_TAKEN_IN_29_DAYS of", substring = true))
    }
  }

  private suspend fun TabsDatabase.answerEveryDoseUntilYesterday() = useWriterConnection { connection ->
    val today = LocalDate.now()
    val startOfToday = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val firstDay = today.minusDays(DAYS)
    connection.immediateTransaction {
      execSQL(
        """
        INSERT INTO medications (id, name, form, unit, is_as_needed)
        VALUES (1, 'Examplin', 'Tablet', 'tablet', 0), (2, 'Samplex', 'Tablet', 'tablet', 1)
        """.trimIndent(),
      )
      execSQL(
        """
        INSERT INTO schedules (id, medication_id, day_pattern_type, start_date, effective_from_epoch_millis)
        VALUES (1, 1, 'DAILY', '$firstDay', 0)
        """.trimIndent(),
      )
      execSQL(
        """
        WITH RECURSIVE hours(h) AS (SELECT 8 UNION ALL SELECT h + 1 FROM hours WHERE h < 17)
        INSERT INTO schedule_times (schedule_id, hour, minute, amount) SELECT 1, h, 0, '1' FROM hours
        """.trimIndent(),
      )
      execSQL(
        """
        WITH RECURSIVE days(d) AS (SELECT 1 UNION ALL SELECT d + 1 FROM days WHERE d < $DAYS),
          doses(scheduled_at, due_at) AS (
            SELECT date('$today', '-' || d || ' days') || printf('T%02d:00', hour),
              $startOfToday - d * 86400000 + hour * 3600000
            FROM days, schedule_times
          )
        INSERT INTO intakes
          (medication_id, schedule_id, scheduled_at, kind, recorded_at_epoch_millis, logged_at_epoch_millis, amount)
        SELECT 1, 1, scheduled_at, 'Taken', due_at + 300000, due_at + 300000, '1' FROM doses
        UNION ALL
        SELECT 2, NULL, NULL, 'Taken', due_at + 1800000, due_at + 1800000, '2' FROM doses
        """.trimIndent(),
      )
    }
  }

  private companion object {
    const val DAYS = 10_000L
    const val DOSES_TAKEN_IN_29_DAYS = 290
  }
}
