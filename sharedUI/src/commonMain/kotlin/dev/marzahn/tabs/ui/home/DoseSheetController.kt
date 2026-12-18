package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.ui.common.resolveTakenDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

internal data class OpenDoseSheet(
  val doseRef: DoseRef,
  val fallbackItem: HomeDoseItem,
  val selectedDate: LocalDate?,
  val selectedTime: LocalTime?,
  val revision: Int = 0,
)

private data class WriteErrorState(
  val nextId: Int = 0,
  val activeId: Int? = null,
)

class DoseSheetController(
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val scope: CoroutineScope,
) {

  private val _openSheet = MutableStateFlow<OpenDoseSheet?>(null)
  internal val openSheet: StateFlow<OpenDoseSheet?> = _openSheet.asStateFlow()

  private val _writeErrorState = MutableStateFlow(WriteErrorState())
  internal val writeErrorId: Flow<Int?> = _writeErrorState.map { it.activeId }.distinctUntilChanged()

  fun open(item: HomeDoseItem) {
    _openSheet.value = OpenDoseSheet(
      doseRef = item.dose.ref,
      fallbackItem = item,
      selectedDate = null,
      selectedTime = null,
    )
  }

  fun dismiss() {
    _openSheet.value = null
  }

  fun selectTakenDate(date: LocalDate) {
    val current = _openSheet.value ?: return
    val timeZone = timeZoneProvider.current()
    val today = clock.now().toLocalDateTime(timeZone).date
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    val allowed = date == today || (date == yesterday && current.fallbackItem.isYesterday)
    if (allowed) {
      _openSheet.value = current.copy(selectedDate = date)
    }
  }

  fun selectTakenTime(time: LocalTime) {
    val current = _openSheet.value ?: return
    val today = clock.now().toLocalDateTime(timeZoneProvider.current()).date
    _openSheet.value = current.copy(
      selectedDate = current.selectedDate ?: today,
      selectedTime = LocalTime(time.hour, time.minute),
    )
  }

  fun confirmTake() {
    val current = _openSheet.value ?: return
    val timeZone = timeZoneProvider.current()
    val dose = current.fallbackItem.dose
    val now = clock.now()
    val resolved = resolveTakenDateTime(
      now = now,
      timeZone = timeZone,
      selectedDate = current.selectedDate,
      selectedTime = current.selectedTime,
      fallbackYesterdayTime = dose.fireAt.toLocalDateTime(timeZone).time,
    )
    if (resolved.isLaterThanNow) {
      _openSheet.value = current.copy(revision = current.revision + 1)
      return
    }
    val takenAt = resolved.toInstant(timeZone)
    _openSheet.value = null
    runIntakeWrite {
      intakeRepository.record(
        Intake.Taken.recordedNow(
          clock = clock,
          medicationId = dose.medication.id,
          dose = dose.ref,
          takenAt = takenAt,
          amount = dose.amount,
        ),
      )
    }
  }

  fun confirmSkip() {
    val current = _openSheet.value ?: return
    val dose = current.fallbackItem.dose
    _openSheet.value = null
    runIntakeWrite {
      intakeRepository.record(
        Intake.Skipped(
          medicationId = dose.medication.id,
          dose = dose.ref,
          skippedAt = clock.now(),
        ),
      )
    }
  }

  fun clearAnswer() {
    val current = _openSheet.value ?: return
    val dose = current.fallbackItem.dose
    _openSheet.value = null
    runIntakeWrite {
      intakeRepository.clearForDose(dose.ref)
    }
  }

  fun dismissWriteError(id: Int) {
    _writeErrorState.update { state ->
      if (state.activeId == id) state.copy(activeId = null) else state
    }
  }

  internal fun resolveState(
    open: OpenDoseSheet,
    groups: List<HomeDoseGroup>,
    nowLocal: LocalDateTime,
    timeZone: TimeZone,
  ): DoseSheetState {
    val liveItem = groups
      .asSequence()
      .flatMap { it.doses.asSequence() }
      .firstOrNull { it.dose.ref == open.doseRef }
      ?: open.fallbackItem
    val today = nowLocal.date
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    val resolved = resolveTakenDateTime(
      now = nowLocal.toInstant(timeZone),
      timeZone = timeZone,
      selectedDate = open.selectedDate,
      selectedTime = open.selectedTime,
      fallbackYesterdayTime = liveItem.dose.fireAt.toLocalDateTime(timeZone).time,
    )
    return DoseSheetState(
      item = liveItem,
      selectedDate = resolved.dateTime.date,
      selectedTakenAt = resolved.dateTime.time,
      isNow = resolved.isNow,
      isLaterThanNow = resolved.isLaterThanNow,
      canPickYesterday = liveItem.isYesterday,
      yesterdayDate = yesterday,
      todayDate = today,
    )
  }

  @Suppress("TooGenericExceptionCaught")
  private fun runIntakeWrite(action: suspend () -> Unit) {
    scope.launch {
      try {
        action()
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        _writeErrorState.update { state ->
          val nextId = state.nextId + 1
          WriteErrorState(nextId = nextId, activeId = nextId)
        }
      }
    }
  }
}
