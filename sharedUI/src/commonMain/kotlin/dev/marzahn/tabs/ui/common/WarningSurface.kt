package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_backup_warning
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun WarningSurface(
  shape: Shape,
  contentPadding: PaddingValues,
  iconSpacing: Dp,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Surface(modifier.fillMaxWidth(), shape, colors.tertiaryContainer, colors.onTertiaryContainer) {
    Row(Modifier.padding(contentPadding), Arrangement.spacedBy(iconSpacing)) {
      FirstLineIcon(Res.drawable.ic_backup_warning, TabsTheme.sizes.noticeIcon)
      Box(Modifier.weight(1f)) { content() }
    }
  }
}
