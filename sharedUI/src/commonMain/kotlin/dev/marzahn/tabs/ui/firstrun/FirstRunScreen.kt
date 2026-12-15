package dev.marzahn.tabs.ui.firstrun

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.first_run_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun FirstRunScreen(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.fillMaxSize().safeDrawingPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(Res.string.first_run_title),
      style = MaterialTheme.typography.headlineMedium,
    )
  }
}
