package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FormTopBar(
  title: String,
  scrollBehavior: TopAppBarScrollBehavior,
  navigationContentDescription: String,
  onNavigate: () -> Unit,
  navigationIcon: DrawableResource = Res.drawable.ic_addmed_close,
  navigationEnabled: Boolean = true,
) {
  TopAppBar(
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
      )
    },
    navigationIcon = {
      IconButton(onClick = onNavigate, enabled = navigationEnabled) {
        Icon(
          painter = painterResource(navigationIcon),
          contentDescription = navigationContentDescription,
        )
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
    scrollBehavior = scrollBehavior,
  )
}

@Composable
internal fun FormSaveBar(
  label: String,
  enabled: Boolean,
  isWorking: Boolean,
  onSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Surface(
    color = MaterialTheme.colorScheme.surface,
    modifier = modifier.fillMaxWidth(),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(
          horizontal = spacing.screenMargin,
          vertical = spacing.medium,
        ),
      contentAlignment = Alignment.Center,
    ) {
      Button(
        onClick = onSave,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier
          .widthIn(max = sizes.maxContentWidth)
          .fillMaxWidth()
          .heightIn(min = sizes.mainButtonHeight),
      ) {
        if (isWorking) ButtonLoadingIndicator()
        Text(text = label)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ButtonLoadingIndicator() {
  LoadingIndicator(
    color = LocalContentColor.current,
    modifier = Modifier.padding(end = TabsTheme.spacing.small).size(TabsTheme.sizes.buttonLoadingIndicator),
  )
}

@Composable
internal fun FormScrollColumn(
  innerPadding: PaddingValues,
  modifier: Modifier = Modifier,
  sectionSpacing: Dp = TabsTheme.spacing.section,
  content: @Composable ColumnScope.() -> Unit,
) {
  val spacing = TabsTheme.spacing
  Box(
    modifier = modifier
      .fillMaxSize()
      .padding(innerPadding),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = TabsTheme.sizes.maxContentWidth)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(
          horizontal = spacing.screenMargin,
          vertical = spacing.large,
        ),
      verticalArrangement = Arrangement.spacedBy(sectionSpacing),
      content = content,
    )
  }
}
