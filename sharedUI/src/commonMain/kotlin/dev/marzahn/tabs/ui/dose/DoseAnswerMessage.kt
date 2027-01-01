package dev.marzahn.tabs.ui.dose

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.BadgeTone
import dev.marzahn.tabs.ui.common.CenteredMessage
import dev.marzahn.tabs.ui.common.CenteredPage
import dev.marzahn.tabs.ui.common.HeroBadge
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_all_done_body
import dev.marzahn.tabs.ui.resources.dose_answer_all_done_title
import dev.marzahn.tabs.ui.resources.dose_answer_empty_body
import dev.marzahn.tabs.ui.resources.dose_answer_empty_title
import dev.marzahn.tabs.ui.resources.dose_answer_error_body
import dev.marzahn.tabs.ui.resources.dose_answer_error_title
import dev.marzahn.tabs.ui.resources.ic_dose_done_all
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DoseAnswerMessage(content: DoseAnswerContentState.Message, dueTimeText: String, focus: DoseAnswerFocus) {
  CenteredPage(spacing = TabsTheme.spacing.extraExtraLarge) {
    when (content) {
      is DoseAnswerContentState.AllAnswered -> {
        HeroBadge(Res.drawable.ic_dose_done_all, MaterialShapes.Cookie4Sided.toShape(), BadgeTone.Secondary)
        Message(
          title = stringResource(Res.string.dose_answer_all_done_title),
          body = stringResource(Res.string.dose_answer_all_done_body, dueTimeText),
          focus = focus,
        )
      }
      DoseAnswerContentState.Empty -> Message(
        title = stringResource(Res.string.dose_answer_empty_title),
        body = stringResource(Res.string.dose_answer_empty_body, dueTimeText),
        focus = focus,
      )
      DoseAnswerContentState.Error -> Message(
        title = stringResource(Res.string.dose_answer_error_title),
        body = stringResource(Res.string.dose_answer_error_body),
        focus = focus,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Message(title: String, body: String, focus: DoseAnswerFocus) = CenteredMessage(
  title = title,
  body = body,
  titleModifier = focus.messageTitleModifier,
  titleStyle = MaterialTheme.typography.headlineSmallEmphasized,
  bodyStyle = MaterialTheme.typography.bodyLarge,
  bodyMaxWidth = null,
)
