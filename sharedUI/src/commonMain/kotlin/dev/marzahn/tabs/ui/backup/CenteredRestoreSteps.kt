package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.firstrun.HeroBadge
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
  CenteredStep(innerPadding, spacing = TabsTheme.spacing.extraExtraLarge) {
    HeroBadge(
      icon = icon,
      shape = MaterialShapes.Slanted.toShape(),
      containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    RestoreStepIntro(title, body, Alignment.CenterHorizontally, TextAlign.Center)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RestoreWorkingPage(text: StringResource, innerPadding: PaddingValues) {
  CenteredStep(innerPadding, spacing = TabsTheme.spacing.large) {
    LoadingIndicator()
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
  }
}

@Composable
private fun CenteredStep(innerPadding: PaddingValues, spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(innerPadding)
      .verticalScroll(rememberScrollState())
      .wrapContentWidth()
      .widthIn(max = TabsTheme.sizes.maxContentWidth)
      .padding(TabsTheme.spacing.screenMargin),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically),
    content = content,
  )
}
