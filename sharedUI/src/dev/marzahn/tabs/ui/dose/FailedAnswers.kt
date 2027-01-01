package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.snapshotFlow
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.ui.common.retryAfterFailedRead
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlin.time.Instant

class FailedAnswer internal constructor(
  val dueAt: LocalDateTime,
  internal val answeredAt: Instant,
  internal val restoreId: Int,
  internal val storedBefore: Map<DoseRef, Result<Intake?>>,
)

class FailedAnswers(
  private val intakes: IntakeRepository,
  private val screenWrites: ScreenWrites,
  private val navigator: TabsNavigator,
) {
  private val scopeOutlivingTheScreens = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val _unsaid = MutableStateFlow(emptyList<FailedAnswer>())
  val unsaid: StateFlow<List<FailedAnswer>> = _unsaid.asStateFlow()

  init {
    scopeOutlivingTheScreens.launch {
      _unsaid.collectLatest { failed -> if (failed.isNotEmpty()) dropOnceOutdated(failed) }
    }
  }

  internal suspend fun failureIfNotSaved(
    dueAt: LocalDateTime,
    doses: List<DoseRef>,
    answeredAt: Instant,
  ): FailedAnswer {
    screenWrites.ensureNotBasedOnReplacedData()
    return FailedAnswer(
      dueAt = dueAt,
      answeredAt = answeredAt,
      restoreId = screenWrites.lastRestoreId.value,
      storedBefore = doses.associateWith { storedFor(it) },
    )
  }

  internal suspend fun post(failed: FailedAnswer) {
    if (!failed.isOutdated()) _unsaid.update { it + failed }
  }

  fun markAsSaid(said: List<FailedAnswer>) = _unsaid.update { it - said.toSet() }

  private suspend fun dropOnceOutdated(failed: List<FailedAnswer>) =
    merge(
      intakes.observeChanges().retryAfterFailedRead(),
      screenWrites.lastRestoreId,
      snapshotFlow { navigator.currentRoute },
    ).collect {
      val outdated = failed.filter { answer -> answer.isOutdated() }.toSet()
      _unsaid.update { unsaid -> unsaid - outdated }
    }

  private suspend fun FailedAnswer.isOutdated(): Boolean =
    restoreId != screenWrites.lastRestoreId.value || (!isItsScreenInFront() && isAnsweredAgain())

  private fun FailedAnswer.isItsScreenInFront(): Boolean = navigator.currentRoute == DoseAnswer(dueAt)

  private suspend fun FailedAnswer.isAnsweredAgain(): Boolean = storedBefore.all { (dose, before) ->
    before.isSuccess && storedFor(dose).let { stored -> stored != before && stored.isOfAnotherAnswerThan(this) }
  }

  private suspend fun storedFor(dose: DoseRef): Result<Intake?> =
    runCatchingNonCancellation { intakes.getForDose(dose) }
}

private fun Result<Intake?>.isOfAnotherAnswerThan(failed: FailedAnswer): Boolean {
  val storedAnsweredAt = when (val intake = getOrNull()) {
    null -> return false
    is Intake.Taken -> intake.recordedAt
    is Intake.Skipped -> intake.skippedAt
  }
  return storedAnsweredAt.toEpochMilliseconds() != failed.answeredAt.toEpochMilliseconds()
}
