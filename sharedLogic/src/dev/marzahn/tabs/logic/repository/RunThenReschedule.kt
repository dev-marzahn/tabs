package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal suspend fun <T> TransactionRunner.runThenReschedule(reminders: ReminderScheduler, block: suspend () -> T): T =
  finishingWithoutCaller {
    runInTransaction(block).also { reminders.reschedule() }
  }

internal suspend fun <T> finishingWithoutCaller(changeAndReschedule: suspend () -> T): T =
  withContext(NonCancellable) { changeAndReschedule() }
