package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_not_selected
import dev.marzahn.tabs.ui.resources.add_medication_selected
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

private val DayToggleCheckedShape = RoundedCornerShape(14.dp)
private val DayToggleHeight = 44.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DayToggle(
  letter: String,
  dayName: String,
  isSelected: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state = stringResource(
    if (isSelected) Res.string.add_medication_selected else Res.string.add_medication_not_selected,
  )
  ToggleButton(
    checked = isSelected,
    onCheckedChange = { onToggle() },
    shapes = ToggleButtonShapes(CircleShape, ToggleButtonDefaults.pressedShape, DayToggleCheckedShape),
    colors = with(MaterialTheme.colorScheme) {
      ToggleButtonDefaults.colors(
        containerColor = TabsTheme.colors.toggleContainer,
        contentColor = onSurface,
        checkedContainerColor = secondaryContainer,
        checkedContentColor = onSecondaryContainer,
      )
    },
    contentPadding = PaddingValues(0.dp),
    modifier = modifier.heightIn(min = DayToggleHeight).semantics {
      contentDescription = dayName
      stateDescription = state
    },
  ) {
    Text(letter)
  }
}
