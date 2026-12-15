package dev.marzahn.tabs.ui.firstrun

interface FirstRunStorage {
  fun isCompleted(): Boolean
  fun markCompleted()
}
