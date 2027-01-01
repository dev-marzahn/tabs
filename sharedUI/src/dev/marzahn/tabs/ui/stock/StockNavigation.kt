package dev.marzahn.tabs.ui.stock

internal class StockNavigation(
  val onBack: () -> Unit,
  val onEnterNewCount: () -> Unit,
  val onAddRefill: () -> Unit,
  val onChangeWarning: () -> Unit,
  val onShowMedication: () -> Unit,
  val onShowMedications: () -> Unit,
)
