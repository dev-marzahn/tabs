package dev.marzahn.tabs.ui.dose

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import dev.marzahn.tabs.ui.snooze.SnoozeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Clock
import kotlin.time.Instant

internal typealias WriteAnswers =
  suspend (state: DoseAnswerInternalState.Loaded, now: Instant, timeZone: TimeZone) -> List<Intake>?

internal class DoseAnswerSession(
  private val dueAt: LocalDateTime,
  private val doses: Doses,
  private val snooze: DoseAnswerSnooze,
  private val timeZoneProvider: TimeZoneProvider,
  private val clock: Clock,
  private val scope: CoroutineScope,
) {
  private val actionMutex = Mutex()
  private val _state = MutableStateFlow<DoseAnswerInternalState>(DoseAnswerInternalState.Loading)
  val state: StateFlow<DoseAnswerInternalState> = _state.asStateFlow()
  private val _saves = MutableStateFlow<AnswerSaves>(AnswerSaves.None)
  val saves: StateFlow<AnswerSaves> = _saves.asStateFlow()

  fun refresh() {
    scope.launch { actionMutex.withLock { load() } }
  }

  fun onTap(change: (DoseAnswerInternalState.Loaded) -> DoseAnswerInternalState.Loaded) {
    if (snooze.leavesButtonsActive) scope.launch { actionMutex.withLock { updateLoaded(change) } }
  }

  fun onAnswerTap(write: WriteAnswers) {
    if (!snooze.leavesButtonsActive) return
    _saves.update { it.withOneStarted() }
    scope.launch {
      val isSaved = actionMutex.withLock { recordAnswers(write) }
      _saves.update { it.withOneEnded(isSaved) }
    }
  }

  fun acknowledgeAllSaved() {
    _saves.compareAndSet(AnswerSaves.AllSaved, AnswerSaves.None)
  }

  fun onSnoozeTap() {
    if (!snooze.leavesButtonsActive) return
    snooze.start()
    scope.launch {
      withContext(NonCancellable) {
        actionMutex.withLock {
          val unanswered = loadedStatuses().filter { it.intake == null }.map { it.dose.ref }.toSet()
          val request = SnoozeRequest(dueAt, unansweredWhenChecked = unanswered)
          snooze.finish(request, showAnswers = ::load)
        }
      }
    }
  }

  fun updateLoaded(change: (DoseAnswerInternalState.Loaded) -> DoseAnswerInternalState.Loaded) {
    _state.update { current ->
      if (current is DoseAnswerInternalState.Loaded) change(current) else current
    }
  }

  private fun loadedStatuses(): List<DoseStatus> =
    (_state.value as? DoseAnswerInternalState.Loaded)?.statuses.orEmpty()

  private suspend fun load() {
    val timeZone = timeZoneProvider.current()
    val now = clock.now()
    readStatuses(timeZone)
      .onSuccess { statuses ->
        val fresh = snooze.loadedState(statuses, now, timeZone)
        _state.update { current ->
          if (current is DoseAnswerInternalState.Loaded) current.withStatusesOf(fresh) else fresh
        }
      }
      .onFailure { _state.compareAndSet(DoseAnswerInternalState.Loading, DoseAnswerInternalState.LoadError) }
  }

  private suspend fun recordAnswers(write: WriteAnswers): Boolean {
    val current = _state.value as? DoseAnswerInternalState.Loaded ?: return true
    val timeZone = timeZoneProvider.current()
    val now = clock.now()
    return runCatchingNonCancellation { write(current, now, timeZone) }
      .onSuccess { recorded -> if (recorded != null) showRecorded(recorded, now, timeZone) }
      .onFailure {
        updateLoaded { latest ->
          val nextId = latest.nextWriteErrorId + 1
          latest.copy(nextWriteErrorId = nextId, writeErrorId = nextId)
        }
      }
      .isSuccess
  }

  private suspend fun showRecorded(intakes: List<Intake>, now: Instant, timeZone: TimeZone) {
    val recordedByRef = intakes.mapNotNull { intake ->
      intake.dose?.let { ref -> ref to intake }
    }.toMap()
    val statuses = readStatuses(timeZone).getOrElse {
      loadedStatuses().map { status ->
        val recorded = recordedByRef[status.dose.ref]
        if (recorded != null) status.copy(intake = recorded) else status
      }
    }
    val fresh = snooze.loadedState(statuses, now, timeZone)
    updateLoaded { latest ->
      latest.withStatusesOf(fresh).copy(
        expandedDoses = latest.expandedDoses - recordedByRef.keys,
        customAmounts = latest.customAmounts - recordedByRef.keys,
      )
    }
  }

  private suspend fun readStatuses(timeZone: TimeZone): Result<List<DoseStatus>> =
    runCatchingNonCancellation { doses.statusesAt(dueAt.toInstant(timeZone), timeZone) }
}

private fun DoseAnswerSnooze.loadedState(statuses: List<DoseStatus>, now: Instant, timeZone: TimeZone) =
  DoseAnswerInternalState.Loaded(statuses, now, timeZone, isSnoozeOffered = canSnooze(statuses))

private fun DoseAnswerInternalState.Loaded.withStatusesOf(fresh: DoseAnswerInternalState.Loaded) = copy(
  statuses = fresh.statuses,
  now = fresh.now,
  timeZone = fresh.timeZone,
  isSnoozeOffered = fresh.isSnoozeOffered,
)
