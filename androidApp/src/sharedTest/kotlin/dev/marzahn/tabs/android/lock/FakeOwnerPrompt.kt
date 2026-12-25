package dev.marzahn.tabs.android.lock

import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.logic.lock.UnlockMeans
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class Ask { Biometric, BiometricOrScreenLock }

internal class FakeOwnerPrompt : OwnerPrompt {
  @Volatile
  var means = UnlockMeans.UsableBiometric

  private val answers = Channel<PromptAnswer>(Channel.UNLIMITED)
  private val everyAsk = MutableStateFlow(emptyList<Ask>())
  val asks: StateFlow<List<Ask>> = everyAsk.asStateFlow()

  fun answer(answer: PromptAnswer) {
    answers.trySend(answer)
  }

  override fun unlockMeans(): UnlockMeans = means

  override fun isBiometricPossible(): Boolean = means != UnlockMeans.NoUsableBiometric

  override suspend fun askForBiometric(words: TurnOnWords) = answerTo(Ask.Biometric)

  override suspend fun askForBiometricOrScreenLock(title: String) = answerTo(Ask.BiometricOrScreenLock)

  private suspend fun answerTo(ask: Ask): PromptAnswer {
    everyAsk.update { it + ask }
    return answers.receive()
  }
}
