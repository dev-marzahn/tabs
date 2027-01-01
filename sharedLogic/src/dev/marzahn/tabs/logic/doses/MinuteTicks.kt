package dev.marzahn.tabs.logic.doses

import kotlinx.coroutines.flow.Flow

fun interface MinuteTicks {
  fun observe(): Flow<Unit>
}
