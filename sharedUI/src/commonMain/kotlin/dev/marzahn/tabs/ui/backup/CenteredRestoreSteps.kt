package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.BadgeTone
import dev.marzahn.tabs.ui.common.CenteredMessage
import dev.marzahn.tabs.ui.common.CenteredPage
import dev.marzahn.tabs.ui.common.HeroBadge
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RestoreResultPage(
  icon: DrawableResource,
  title: StringResource,
  body: StringResource,
  innerPadding: PaddingValues,
) {
  CenteredPage(spacing = TabsTheme.spacing.extraExtraLarge, Modifier.padding(innerPadding)) {
    HeroBadge(icon, MaterialShapes.Slanted.toShape(), BadgeTone.Neutral)
    CenteredMessage(
      title = stringResource(title),
      body = stringResource(body),
      titleModifier = Modifier.focusedHeading(),
      titleStyle = MaterialTheme.typography.headlineSmall,
      bodyStyle = MaterialTheme.typography.bodyLarge,
      bodyMaxWidth = null,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RestoreWorkingPage(text: StringResource, innerPadding: PaddingValues) {
  CenteredPage(spacing = TabsTheme.spacing.large, Modifier.padding(innerPadding)) {
    LoadingIndicator()
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
  }
}
