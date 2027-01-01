package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.logic.catalogue.CatalogueSearch
import dev.marzahn.tabs.ui.common.FilledStatusCircle
import dev.marzahn.tabs.ui.common.SectionTitle
import dev.marzahn.tabs.ui.common.rememberMovingSegmentShape
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.find_as_typed
import dev.marzahn.tabs.ui.resources.find_details
import dev.marzahn.tabs.ui.resources.find_failed
import dev.marzahn.tabs.ui.resources.find_fill_in
import dev.marzahn.tabs.ui.resources.find_help
import dev.marzahn.tabs.ui.resources.find_missing
import dev.marzahn.tabs.ui.resources.find_no_matches
import dev.marzahn.tabs.ui.resources.find_not_listed
import dev.marzahn.tabs.ui.resources.ic_find_edit
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FindResults(
  query: String,
  results: Result<List<CatalogueEntry>>?,
  onChoose: (MedicationChoice) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val matches = results?.getOrNull().orEmpty()
  val search = remember(query) { CatalogueSearch(query) }
  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(vertical = spacing.large),
  ) {
    if (matches.isNotEmpty()) {
      itemsIndexed(matches) { index, entry ->
        if (index > 0) Spacer(Modifier.height(spacing.hairline))
        val form = stringResource(formLabelRes(entry.form))
        ChoiceRow(
          name = nameWithMatchedLetters(entry, search),
          details = entry.strength?.let { stringResource(Res.string.find_details, it, form) } ?: form,
          shape = segmentedItemShape(index, matches.size),
          onClick = { onChoose(MedicationChoice(entry)) },
        )
      }
      item {
        SectionTitle(
          text = stringResource(Res.string.find_not_listed),
          modifier = Modifier.padding(top = spacing.extraLarge, bottom = spacing.small, start = spacing.extraSmall),
        )
      }
    } else if (query.isBlank() || results != null) {
      item { SearchMessage(query, failed = results?.isFailure == true) }
    }
    if (query.isNotBlank() && results != null) {
      item {
        ChoiceRow(
          name = AnnotatedString(stringResource(Res.string.find_as_typed, query)),
          details = stringResource(Res.string.find_fill_in),
          shape = segmentedItemShape(0, 1),
          asTyped = true,
          onClick = { onChoose(MedicationChoice(query)) },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchMessage(query: String, failed: Boolean) {
  val spacing = TabsTheme.spacing
  val missing = query.isNotBlank() && !failed
  Column(
    modifier = Modifier.padding(horizontal = spacing.extraSmall).padding(bottom = spacing.large)
      .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    verticalArrangement = Arrangement.spacedBy(spacing.small),
  ) {
    if (missing) Text(stringResource(Res.string.find_no_matches), style = MaterialTheme.typography.titleLargeEmphasized)
    Text(
      text = when {
        failed -> stringResource(Res.string.find_failed)
        missing -> stringResource(Res.string.find_missing, query)
        else -> stringResource(Res.string.find_help)
      },
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun ChoiceRow(
  name: AnnotatedString,
  details: String,
  shape: CornerBasedShape,
  onClick: () -> Unit,
  asTyped: Boolean = false,
) {
  val spacing = TabsTheme.spacing
  val colors = MaterialTheme.colorScheme
  val presses = remember { MutableInteractionSource() }
  Surface(
    onClick = onClick,
    modifier = Modifier.semantics { role = Role.Button },
    shape = rememberMovingSegmentShape(shape, presses),
    color = TabsTheme.colors.rowContainer,
    interactionSource = presses,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = TabsTheme.sizes.rowMinHeight)
        .padding(horizontal = spacing.large, vertical = spacing.medium),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(spacing.large),
    ) {
      FilledStatusCircle(
        containerColor = if (asTyped) colors.surfaceContainerHighest else colors.primaryContainer,
        contentColor = if (asTyped) colors.onSurfaceVariant else colors.onPrimaryContainer,
        icon = if (asTyped) Res.drawable.ic_find_edit else Res.drawable.ic_medication,
      )
      Column {
        Text(name, style = MaterialTheme.typography.bodyLarge)
        Text(details, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
      }
    }
  }
}

private fun nameWithMatchedLetters(entry: CatalogueEntry, search: CatalogueSearch) = buildAnnotatedString {
  append(entry.name)
  for (letters in search.matchedLettersInName(entry)) {
    addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), letters.first, letters.last + 1)
  }
}
