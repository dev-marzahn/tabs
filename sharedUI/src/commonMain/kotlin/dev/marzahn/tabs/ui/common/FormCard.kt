package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun FormGroup(cards: @Composable ColumnScope.() -> Unit) =
  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium), content = cards)

@Composable
internal fun FormCardWithInfo(info: String, fields: @Composable ColumnScope.() -> Unit) = FormGroup {
  FormCard(fields = fields)
  FormInfoCard(heading = null, text = info)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FormCard(modifier: Modifier = Modifier, fields: @Composable ColumnScope.() -> Unit) = Column(
  modifier = modifier.fillMaxWidth()
    .background(shape = MaterialTheme.shapes.largeIncreased, color = TabsTheme.colors.rowContainer)
    .padding(TabsTheme.spacing.large),
  verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium),
  content = fields,
)
