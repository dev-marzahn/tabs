package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.model.DoseRef

val DoseRef.stableKey: String
  get() = "$scheduleId:$scheduledAt"
