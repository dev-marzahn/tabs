package dev.marzahn.tabs.logic.stock

import kotlin.test.Test

class LowStockNotificationSwipeTest {
  @Test
  fun swipedAwayItStaysAwayUntilAnotherMedicationIsNotified() = withPhone {
    addLow()
    start()
    waitForTheAlarm()
    notification.onSwipedAway(swipe())

    waitForTheAlarm()
    restartThePhone()
    assertShown(null)

    addLow()
    waitForTheAlarm()
    assertShown(2)
  }

  @Test
  fun aSwipeThatStartsTabsDoesNotBringTheNotificationBack() = withPhone {
    addLow()
    start()
    waitForTheAlarm()

    val swiped = swipe()
    start()
    assertShown(null)

    notification.onSwipedAway(swiped)
    restartThePhone()
    assertShown(null)
  }

  @Test
  fun aSwipeThatStartsTheNextCheckLeavesWhatItNotifies() = withPhone {
    addLow()
    start()
    waitForTheAlarm()
    addLow()

    val swiped = swipe()
    waitForTheAlarm()
    notification.onSwipedAway(swiped)

    assertShown(2)
  }
}
