package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.ui.addmedication.AmountFraction

private const val TEXT_KEY = "typed-text"
private const val FRACTION_KEY = "typed-fraction"

internal typealias TypedQuantityChange = (TypedQuantity) -> TypedQuantity

internal data class TypedQuantity(
  val text: String = "",
  val fraction: AmountFraction? = null,
) {
  val isBlank: Boolean get() = text.isEmpty() && fraction == null

  fun toggling(toggled: AmountFraction): TypedQuantity = copy(fraction = toggled.takeUnless { it == fraction })
}

internal var SavedStateHandle.typedQuantity: TypedQuantity?
  get() = get<String>(TEXT_KEY)?.let { text ->
    TypedQuantity(text, fraction = get<String>(FRACTION_KEY)?.let(AmountFraction::valueOf))
  }
  set(typed) {
    set(TEXT_KEY, typed?.text)
    set(FRACTION_KEY, typed?.fraction?.name)
  }
