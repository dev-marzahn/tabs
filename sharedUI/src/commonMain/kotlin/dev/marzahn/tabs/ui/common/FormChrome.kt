package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    title = { ScreenTitle(title, MaterialTheme.typography.titleLargeEmphasized) },
    navigationIcon = {
      TabsIconButton(
        icon = navigationIcon,
        label = navigationContentDescription,
        onClick = onNavigate,
        style = TabsIconButtonStyle.Tonal,
        enabled = navigationEnabled,
      )
    },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
    scrollBehavior = scrollBehavior,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BottomActionBar(
  label: String,
  enabled: Boolean,
  isWorking: Boolean,
  onPress: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BottomBar(modifier) {
    TabsButton(TabsButtonStyle.Filled, onPress, Modifier.fillMaxWidth(), TabsButtonSize.Medium, enabled) {
      if (isWorking) {
        LoadingIndicator(
          Modifier.padding(end = TabsTheme.spacing.small).size(TabsTheme.sizes.buttonLoadingIndicator),
          color = LocalContentColor.current,
        )
      }
      Text(label)
    }
  }
}

@Composable
internal fun BottomBar(modifier: Modifier = Modifier, buttons: @Composable () -> Unit) {
  Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
    Box(
      modifier = Modifier
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = TabsTheme.spacing.screenMargin, vertical = TabsTheme.spacing.medium),
      contentAlignment = Alignment.Center,
    ) {
      Box(Modifier.widthIn(max = TabsTheme.sizes.maxContentWidth)) { buttons() }
    }
  }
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
        .scrollsWithFocusedFieldInView(rememberScrollState())
        .fillMaxWidth()
        .padding(
          vertical = spacing.large,
          horizontal = spacing.screenMargin,
        ),
      verticalArrangement = Arrangement.spacedBy(sectionSpacing),
      content = content,
    )
  }
}
