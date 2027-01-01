package dev.marzahn.tabs.ui.common

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    modifier = modifier.semantics { heading() },
    style = MaterialTheme.typography.titleMediumEmphasized,
    color = MaterialTheme.colorScheme.primary,
  )
}
