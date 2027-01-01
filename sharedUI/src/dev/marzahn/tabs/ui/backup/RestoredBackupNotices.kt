package dev.marzahn.tabs.ui.backup

interface RestoredBackupNotices {
  fun post(medicationCount: Int, remindersAreSet: Boolean)

  fun failureWasSaid()
}
