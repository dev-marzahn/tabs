package dev.marzahn.tabs.logic.lock

enum class KeptAppLock { Off, On, TurnedItselfOff }

interface AppLockStorage {
  fun read(): KeptAppLock

  suspend fun keep(lock: KeptAppLock): Boolean
}
