package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_addmed_info
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val InfoCardIconSize = 20.dp

@Composable
internal fun FormInfoCard(heading: String?, text: String, modifier: Modifier = Modifier) {
  FormNoteCard(Res.drawable.ic_addmed_info, heading, text, modifier)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FormNoteCard(
  leadingIcon: DrawableResource,
  heading: String?,
  text: String,
  modifier: Modifier = Modifier,
  belowText: @Composable () -> Unit = {},
) {
  val spacing = TabsTheme.spacing
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shape = MaterialTheme.shapes.largeIncreased,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(spacing.large),
      horizontalArrangement = Arrangement.spacedBy(spacing.medium),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        painter = painterResource(leadingIcon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(InfoCardIconSize),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(spacing.extraSmall),
      ) {
        if (heading != null) {
          Text(text = heading, style = MaterialTheme.typography.titleMediumEmphasized)
        }
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
        belowText()
      }
    }
  }
}
