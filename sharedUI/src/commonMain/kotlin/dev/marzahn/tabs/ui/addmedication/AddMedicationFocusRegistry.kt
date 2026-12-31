package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.common.FieldFocus

internal class AddMedicationFocusRegistry {
  private val fields = mutableMapOf<FormErrorTarget, FieldFocus>()

  fun focusFor(target: FormErrorTarget): FieldFocus = fields.getOrPut(target) { FieldFocus() }

  suspend fun scrollAndFocus(target: FormErrorTarget) {
    val field = fields[target] ?: return
    field.bringIntoView()
    field.takeCursor()
  }
}
