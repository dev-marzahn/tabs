package dev.marzahn.tabs.logic.stock

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.time.Instant

private val TIME_OF_CHECK = LocalTime(10, 0)

@Serializable
data class LowStockNotice(
  val restoreId: Int = 0,
  val lastCheckAt: Instant? = null,
  val notifiedMedicationIds: Set<Long> = emptySet(),
  val shown: ShownLowStock? = null,
) {
  internal fun inDataOf(restoreId: Int): LowStockNotice =
    if (restoreId == this.restoreId) this else LowStockNotice(restoreId, lastCheckAt)

  internal fun isCheckDue(now: Instant, zone: TimeZone): Boolean {
    val dueAt = now.toLocalDateTime(zone).date.checkIn(zone)
    val isDone = lastCheckAt != null && lastCheckAt in dueAt..now
    return now >= dueAt && !isDone
  }

  internal fun afterCheck(lowMedicationIds: Set<Long>, now: Instant): LowStockNotice {
    val notifiesAnother = (lowMedicationIds - notifiedMedicationIds).isNotEmpty()
    return copy(
      lastCheckAt = now,
      notifiedMedicationIds = lowMedicationIds,
      shown = if (notifiesAnother) ShownLowStock(lowMedicationIds.size, now) else shownWhileStillLow(lowMedicationIds),
    )
  }

  internal fun afterChange(lowMedicationIds: Set<Long>): LowStockNotice =
    copy(shown = shownWhileStillLow(lowMedicationIds))

  internal fun afterSwipeOf(notifiedAt: Instant): LowStockNotice =
    copy(shown = shown?.takeUnless { it.notifiedAt == notifiedAt })

  private fun shownWhileStillLow(lowMedicationIds: Set<Long>): ShownLowStock? =
    shown
      ?.copy(medicationCount = notifiedMedicationIds.count { it in lowMedicationIds })
      ?.takeIf { it.medicationCount > 0 }
}

@Serializable
data class ShownLowStock(val medicationCount: Int, val notifiedAt: Instant)

internal fun nextLowStockCheckAfter(now: Instant, zone: TimeZone): Instant {
  val today = now.toLocalDateTime(zone).date
  return today.checkIn(zone).takeIf { it > now } ?: today.plus(1, DateTimeUnit.DAY).checkIn(zone)
}

private fun LocalDate.checkIn(zone: TimeZone): Instant = atTime(TIME_OF_CHECK).toInstant(zone)
