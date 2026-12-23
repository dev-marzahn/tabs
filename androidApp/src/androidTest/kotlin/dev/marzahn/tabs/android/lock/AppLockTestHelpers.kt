package dev.marzahn.tabs.android.lock

import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.lock.ChangeEnding
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.koin.core.module.Module
import org.koin.dsl.module

internal fun askingThrough(owner: FakeOwnerPrompt): Module = module { single<OwnerPrompt> { owner } }

internal fun AppLock.turnOnAs(owner: FakeOwnerPrompt) =
  confirmedBy(owner) { turnOn(TurnOnWords("Title", text = "Text", cancel = "Cancel")) }

internal fun AppLock.turnOffAs(owner: FakeOwnerPrompt) = confirmedBy(owner) { turnOff("Title") }

private fun confirmedBy(owner: FakeOwnerPrompt, change: suspend () -> ChangeEnding) {
  owner.answer(PromptAnswer.Confirmed)
  assertEquals(PromptAnswer.Confirmed, runBlocking { change() })
}
