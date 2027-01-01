package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun Modifier.scrollsWithFocusedFieldInView(scroll: ScrollState): Modifier =
  verticalScroll(scroll) then FormElement(scroll)

internal fun Modifier.staysInViewWhileFocused(): Modifier = this then FieldElement

private data class FormElement(private val scroll: ScrollState) : ModifierNodeElement<FormNode>() {
  override fun create() = FormNode(scroll)

  override fun update(node: FormNode) = node.scrollWith(scroll)
}

private data object FieldElement : ModifierNodeElement<FieldNode>() {
  override fun create() = FieldNode()

  override fun update(node: FieldNode) = Unit
}

private data object FormKey

private class FieldNode : Modifier.Node(), FocusEventModifierNode, GlobalPositionAwareModifierNode {
  private var isFocused = false
  private var place: LayoutCoordinates? = null

  override fun onFocusEvent(focusState: FocusState) {
    if (focusState.hasFocus == isFocused) return
    isFocused = focusState.hasFocus
    if (isFocused) form()?.see(this, place) else form()?.lose(this)
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    place = coordinates
    if (isFocused) form()?.see(this, coordinates)
  }

  override fun onDetach() {
    form()?.lose(this)
    isFocused = false
  }

  private fun form() = findNearestAncestor(FormKey) as? FormNode
}

private class FormNode(private var scroll: ScrollState) :
  Modifier.Node(), TraversableNode, GlobalPositionAwareModifierNode {
  override val traverseKey = FormKey
  private var form: LayoutCoordinates? = null
  private var focusedField: FieldNode? = null
  private var fieldPlace: LayoutCoordinates? = null
  private var lastSeen: Sighting? = null
  private var following: Job? = null
  private var dragWatch: Job? = null

  override fun onAttach() = letGoWhenDragged()

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    form = coordinates
    look()
  }

  fun scrollWith(scroll: ScrollState) {
    this.scroll = scroll
    letGoWhenDragged()
  }

  fun see(field: FieldNode, place: LayoutCoordinates?) {
    if (field != focusedField) lastSeen = null
    focusedField = field
    fieldPlace = place
    look()
  }

  fun lose(field: FieldNode) {
    if (field != focusedField) return
    focusedField = null
    fieldPlace = null
    lastSeen = null
  }

  private fun letGoWhenDragged() {
    dragWatch?.cancel()
    dragWatch = coroutineScope.launch {
      scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) following?.cancel() }
    }
  }

  private fun look() {
    val before = lastSeen
    val now = sighting() ?: return
    lastSeen = now
    if (now.place == before?.place || following?.isActive == true) return
    if (before == null || before.isInView) following = coroutineScope.launch { follow() }
  }

  private fun sighting(): Sighting? {
    val form = form?.takeIf { it.isAttached }
    val field = fieldPlace?.takeIf { it.isAttached }
    if (form == null || field == null) return null
    val bounds = form.localBoundingBoxOf(field, clipBounds = false)
    val place = FieldPlace(bounds.top, bounds.bottom, form.size.height)
    return Sighting(place, isInView = distanceIntoView(place) == 0f)
  }

  private suspend fun follow() {
    do {
      val followed = lastSeen?.place ?: return
      do withFrameNanos {} while (scroll.isScrollInProgress)
      lastSeen?.let { scroll.scrollBy(distanceIntoView(it.place)) }
    } while (lastSeen?.place != followed)
  }

  private fun distanceIntoView(place: FieldPlace): Float {
    val aboveTop = place.top - scroll.value
    val belowBottom = place.bottom - (scroll.value + scroll.viewportSize)
    return when {
      aboveTop < 0 -> aboveTop
      belowBottom > 0 -> minOf(belowBottom, aboveTop)
      else -> 0f
    }
  }
}

private data class FieldPlace(val top: Float, val bottom: Float, val formHeight: Int)

private class Sighting(val place: FieldPlace, val isInView: Boolean)
