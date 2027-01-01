package dev.marzahn.tabs.android.reminders

import android.content.Intent
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.FirstRun
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsRoute
import kotlinx.datetime.LocalDateTime

object ReminderRoutes {
  fun parseDueAt(raw: String?): LocalDateTime? =
    raw?.let(LocalDateTime.Formats.ISO::parseOrNull)

  fun parseDoseAnswerRoute(dueAtIso: String?): DoseAnswer? =
    parseDueAt(dueAtIso)?.let { DoseAnswer(dueAt = it) }

  fun parseDoseAnswerRoute(intent: Intent?): DoseAnswer? =
    parseDoseAnswerRoute(intent?.getStringExtra(ReminderIntents.EXTRA_DUE_AT_ISO))

  fun resolveInitialRoute(dueAtIso: String?, firstRunCompleted: Boolean): TabsRoute =
    parseDoseAnswerRoute(dueAtIso) ?: if (firstRunCompleted) Home else FirstRun
}
