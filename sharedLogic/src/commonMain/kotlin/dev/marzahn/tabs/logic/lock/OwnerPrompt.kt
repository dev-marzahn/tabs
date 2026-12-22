package dev.marzahn.tabs.logic.lock

interface OwnerPrompt {
  fun unlockMeans(): UnlockMeans

  suspend fun askForBiometric(words: TurnOnWords): PromptAnswer

  suspend fun askForBiometricOrScreenLock(title: String): PromptAnswer
}
