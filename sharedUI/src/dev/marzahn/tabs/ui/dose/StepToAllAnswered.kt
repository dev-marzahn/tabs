package dev.marzahn.tabs.ui.dose

import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.marzahn.tabs.ui.navigation.PageMovement
import dev.marzahn.tabs.ui.navigation.rememberScreenMotion

@Stable
internal class StepToAllAnswered {
  val movement = PageMovement()
  private var lastToAnswer by mutableStateOf<DoseAnswerContentState.Active?>(null)
  var hasShownDosesToAnswer = false
    private set
  var areLastAnswersMoving by mutableStateOf(false)
    private set

  val isUnderway: Boolean
    get() = areLastAnswersMoving || movement.isUnderway

  @Composable
  fun follow(content: DoseAnswerContentState): ShownAnswers {
    val isMotionOn = rememberScreenMotion().isOn
    val rows = updateTransition(content.items, label = "answers")
    val areRowsMoving = isMotionOn && rows.currentState != rows.targetState
    val heldBack = lastToAnswer.takeIf { content is DoseAnswerContentState.AllAnswered && areRowsMoving }
    val shown = heldBack ?: content
    SideEffect {
      lastToAnswer = shown as? DoseAnswerContentState.Active
      if (lastToAnswer != null) hasShownDosesToAnswer = true
      areLastAnswersMoving = heldBack != null
    }
    return ShownAnswers(shown, rows)
  }
}

@Composable
internal fun ReplacedAtOnceWithoutMotion(content: DoseAnswerContentState, steps: @Composable () -> Unit) {
  val isMotionOn = rememberScreenMotion().isOn
  key(if (isMotionOn) null else content::class) { steps() }
}

@Stable
internal class ShownAnswers(
  val content: DoseAnswerContentState,
  val rows: Transition<List<DoseAnswerItem>>,
)
