package dev.marzahn.tabs.ui.stock

import androidx.compose.ui.focus.FocusRequester

internal class StockFormFocus {
  private val requesters = StockFormField.entries.associateWith { FocusRequester() }

  operator fun get(field: StockFormField): FocusRequester = requesters.getValue(field)
}
