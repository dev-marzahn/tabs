package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.ui.focus.FocusRequester

@OptIn(ExperimentalFoundationApi::class)
internal class AddMedicationFocusRegistry {
  private val bringIntoViewRequesters = mutableMapOf<FormErrorTarget, BringIntoViewRequester>()
  private val focusRequesters = mutableMapOf<FormErrorTarget, FocusRequester>()

  fun bringIntoViewRequesterFor(target: FormErrorTarget): BringIntoViewRequester =
    bringIntoViewRequesters.getOrPut(target) { BringIntoViewRequester() }

  fun focusRequesterFor(target: FormErrorTarget): FocusRequester =
    focusRequesters.getOrPut(target) { FocusRequester() }

  suspend fun scrollAndFocus(target: FormErrorTarget) {
    bringIntoViewRequesters[target]?.bringIntoView()
    focusRequesters[target]?.requestFocus()
  }
}
