package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.reminders.ReminderScheduler

internal suspend fun <T> TransactionRunner.runThenReschedule(reminders: ReminderScheduler, block: suspend () -> T): T =
  runInTransaction(block).also { reminders.reschedule() }
