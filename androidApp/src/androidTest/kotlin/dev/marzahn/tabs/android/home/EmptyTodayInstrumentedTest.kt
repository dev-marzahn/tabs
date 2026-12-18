package dev.marzahn.tabs.android.home

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNoticeHolder
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.firstrun.ReminderPermissionState
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.home.EMPTY_TODAY_PILL_BADGE_TAG
import dev.marzahn.tabs.ui.home.HomeScheduleLoader
import dev.marzahn.tabs.ui.home.HomeScreen
import dev.marzahn.tabs.ui.home.HomeViewModel
import dev.marzahn.tabs.ui.home.IntakeNavigation
import dev.marzahn.tabs.ui.intake.IntakeNoticeHolder
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.util.concurrent.TimeoutException
import kotlin.time.Clock

@RunWith(AndroidJUnit4::class)
class EmptyTodayInstrumentedTest {

  @Test
  fun emptyTodayShowsPillIconWithoutNotices() {
    val viewModel = emptyHomeViewModel(
      notificationsGranted = true,
      exactAlarmsRequired = false,
      exactAlarmsGranted = true,
    )

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          TabsTheme {
            HomeScreen(
              onAddMedication = {},
              onOpenHistory = {},
              onOpenMedications = {},
              intakeNavigation = IntakeNavigation(onLogIntake = {}, onEditIntake = {}),
              viewModel = viewModel,
              savedNoticeHolder = SavedMedicationNoticeHolder(),
              intakeNoticeHolder = IntakeNoticeHolder(),
              modifier = Modifier.semantics { testTagsAsResourceId = true },
            )
          }
        }
      }
      assertTrue(awaitVisibleText("Nothing scheduled yet"))
      val badge = awaitResourceId(EMPTY_TODAY_PILL_BADGE_TAG)
      assertNotNull(badge)
      val bounds = Rect()
      requireNotNull(badge).getBoundsInScreen(bounds)
      assertTrue(bounds.width() > 0 && bounds.height() > 0)
    }
  }

  @Test
  fun emptyTodayShowsPillIconWithNoticesAboveIt() {
    val viewModel = emptyHomeViewModel(
      notificationsGranted = false,
      exactAlarmsRequired = true,
      exactAlarmsGranted = false,
    )

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          TabsTheme {
            HomeScreen(
              onAddMedication = {},
              onOpenHistory = {},
              onOpenMedications = {},
              intakeNavigation = IntakeNavigation(onLogIntake = {}, onEditIntake = {}),
              viewModel = viewModel,
              savedNoticeHolder = SavedMedicationNoticeHolder(),
              intakeNoticeHolder = IntakeNoticeHolder(),
              modifier = Modifier.semantics { testTagsAsResourceId = true },
            )
          }
        }
      }
      assertTrue(awaitVisibleText("Notifications are off"))
      assertTrue(awaitVisibleText("Alarms & reminders"))
      assertTrue(awaitVisibleText("Nothing scheduled yet"))
      val badge = awaitResourceId(EMPTY_TODAY_PILL_BADGE_TAG)
      assertNotNull(badge)
      val bounds = Rect()
      requireNotNull(badge).getBoundsInScreen(bounds)
      assertTrue(bounds.width() > 0 && bounds.height() > 0)
    }
  }

  @Test
  fun failedReminderSnackbarSurvivesActivityRecreationUntilAnswered() {
    val koin = GlobalContext.get()
    koin.get<FirstRunStorage>().markCompleted()
    val holder = koin.get<SavedMedicationNoticeHolder>()
    holder.post(
      medicationName = "Examplin",
      nextDoseAt = null,
      reminderScheduled = false,
    )
    val noticeId = requireNotNull(holder.notice.value).id

    try {
      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        assertTrue(awaitVisibleText("Examplin added, but Tabs couldn't set its reminder."))
        assertTrue(awaitVisibleText("Try again"))

        scenario.recreate()

        assertTrue(awaitVisibleText("Examplin added, but Tabs couldn't set its reminder."))
        assertTrue(awaitVisibleText("Try again"))
      }
    } finally {
      holder.consume(noticeId)
    }
  }

  private fun emptyHomeViewModel(
    notificationsGranted: Boolean,
    exactAlarmsRequired: Boolean,
    exactAlarmsGranted: Boolean,
  ): HomeViewModel {
    val koin = GlobalContext.get()
    val clock = koin.get<Clock>()
    val timeZoneProvider = koin.get<TimeZoneProvider>()
    val scheduler = object : ReminderScheduler {
      override val exactAlarmsAllowed: Boolean = exactAlarmsGranted
      override suspend fun reschedule() = Unit
    }
    val tx = object : TransactionRunner {
      override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
    }
    val versioning = ScheduleVersioning(EmptyScheduleDao)
    val schedules = ScheduleRepository(
      EmptyScheduleDao,
      versioning,
      EmptyMedicationDao,
      tx,
      scheduler,
      clock,
      timeZoneProvider,
    )
    val medications = MedicationRepository(EmptyMedicationDao, versioning, EmptyIntakeDao, tx, scheduler, clock)
    val intakes = IntakeRepository(EmptyIntakeDao, EmptyScheduleDao, scheduler, clock, timeZoneProvider)
    val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
    val permissions = object : ReminderPermissions {
      override fun currentState(): ReminderPermissionState = ReminderPermissionState(
        notificationsRequired = !notificationsGranted,
        notificationsGranted = notificationsGranted,
        exactAlarmsRequired = exactAlarmsRequired,
        exactAlarmsGranted = exactAlarmsGranted,
      )

      override fun requestNotifications() = Unit
      override fun setNotificationResultListener(listener: ((Boolean) -> Unit)?) = Unit
      override fun openNotificationSettings() = Unit
      override fun openExactAlarmSettings() = Unit
    }
    return HomeViewModel(
      scheduleLoader = HomeScheduleLoader(
        medicationRepository = medications,
        scheduleRepository = schedules,
        intakeRepository = intakes,
        unscheduledIntakeRepository = UnscheduledIntakeRepository(
          EmptyIntakeDao,
          EmptyMedicationDao,
          tx,
          clock,
          timeZoneProvider,
        ),
        doses = doses,
      ),
      intakeRepository = intakes,
      clock = clock,
      timeZoneProvider = timeZoneProvider,
      reminderPermissions = permissions,
      reminderScheduler = scheduler,
    )
  }

  private object EmptyMedicationDao : MedicationDao {
    override suspend fun insert(entity: MedicationEntity): Long = 1L
    override suspend fun updateDetails(
      id: Long,
      name: String,
      strength: String?,
      form: MedicationForm,
      unit: String,
    ) = Unit
    override suspend fun updateArchivedAt(id: Long, archivedAtEpochMillis: Long?) = Unit
    override suspend fun deleteById(id: Long) = Unit
    override suspend fun getById(id: Long): MedicationEntity? = null
    override suspend fun getAll(): List<MedicationEntity> = emptyList()
    override fun observeAll(): Flow<List<MedicationEntity>> = flowOf(emptyList())
    override fun observeActive(): Flow<List<MedicationEntity>> = flowOf(emptyList())
    override fun observeArchived(): Flow<List<MedicationEntity>> = flowOf(emptyList())
  }

  private object EmptyScheduleDao : ScheduleDao {
    override suspend fun insertSchedule(entity: ScheduleEntity): Long = 1L
    override suspend fun insertTimes(entities: List<ScheduleTimeEntity>) = Unit
    override suspend fun retainUnit(medicationId: Long, unit: String) = Unit
    override suspend fun closeScheduleForEdit(scheduleId: Long, effectiveUntilEpochMillis: Long) = Unit
    override suspend fun closeActiveForArchive(medicationId: Long, effectiveUntilEpochMillis: Long) = Unit
    override suspend fun deleteForMedication(medicationId: Long) = Unit
    override suspend fun getActiveForMedication(medicationId: Long): ScheduleWithTimes? = null
    override suspend fun getLastArchivedForMedication(medicationId: Long): ScheduleWithTimes? = null
    override suspend fun getById(id: Long): ScheduleWithTimes? = null
    override suspend fun getForMedication(medicationId: Long): List<ScheduleWithTimes> = emptyList()
    override suspend fun getAll(): List<ScheduleWithTimes> = emptyList()
    override fun observeAll(): Flow<List<ScheduleWithTimes>> = flowOf(emptyList())
  }

  private object EmptyIntakeDao : IntakeDao {
    override suspend fun insert(entity: IntakeEntity): Long = 1L
    override suspend fun update(entity: IntakeEntity) = Unit
    override suspend fun deleteById(id: Long) = Unit
    override suspend fun deleteForDose(scheduleId: Long, scheduledAt: String) = Unit
    override suspend fun getById(id: Long): IntakeEntity? = null
    override suspend fun getForDose(scheduleId: Long, scheduledAt: String): IntakeEntity? = null
    override suspend fun getForScheduledRange(fromDate: String, toDateExclusive: String?): List<IntakeEntity> =
      emptyList()
    override suspend fun countForMedication(medicationId: Long): Int = 0
    override suspend fun getUnscheduledInRange(
      fromEpochMillis: Long,
      toEpochMillisExclusive: Long,
    ): List<IntakeEntity> = emptyList()
    override suspend fun getForMedication(medicationId: Long): List<IntakeEntity> = emptyList()
    override suspend fun getAll(): List<IntakeEntity> = emptyList()
    override fun observeAll(): Flow<List<IntakeEntity>> = flowOf(emptyList())
  }

  private fun awaitVisibleText(text: String): Boolean =
    awaitCondition {
      allWindowRoots().any { root -> findNode(root) { it.text?.toString()?.contains(text) == true } != null }
    }

  private fun awaitResourceId(resourceId: String): AccessibilityNodeInfo? {
    awaitCondition { findByResourceId(resourceId) != null }
    return findByResourceId(resourceId)
  }

  private fun findByResourceId(resourceId: String): AccessibilityNodeInfo? =
    allWindowRoots().firstNotNullOfOrNull { root ->
      findNode(root) { node ->
        val id = node.viewIdResourceName ?: return@findNode false
        id == resourceId || id.endsWith(":id/$resourceId")
      }
    }

  private fun findNode(
    node: AccessibilityNodeInfo?,
    predicate: (AccessibilityNodeInfo) -> Boolean,
  ): AccessibilityNodeInfo? = when {
    node == null -> null
    predicate(node) -> node
    else -> (0 until node.childCount).firstNotNullOfOrNull { index ->
      findNode(node.getChild(index), predicate)
    }
  }

  private fun awaitCondition(condition: () -> Boolean): Boolean {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    if (condition()) return true
    return try {
      uiAutomation.executeAndWaitForEvent({}, { condition() }, WINDOW_UPDATE_TIMEOUT_MS)
      true
    } catch (_: TimeoutException) {
      condition()
    }
  }

  private fun allWindowRoots(): List<AccessibilityNodeInfo> {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    return uiAutomation.windows.mapNotNull { it.root } + listOfNotNull(uiAutomation.rootInActiveWindow)
  }

  private companion object {
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
  }
}
