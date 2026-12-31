package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import dev.marzahn.tabs.logic.catalogue.Catalogue
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.ui.common.FormTopBar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_close
import dev.marzahn.tabs.ui.resources.add_medication_title
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.resources.find_clear
import dev.marzahn.tabs.ui.resources.find_placeholder
import dev.marzahn.tabs.ui.resources.find_search
import dev.marzahn.tabs.ui.resources.ic_find_clear
import dev.marzahn.tabs.ui.resources.ic_find_search
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FindMedication(
  query: TextFieldState,
  search: suspend (String) -> List<CatalogueEntry>,
  onClose: () -> Unit,
  onChoose: (MedicationChoice) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scroll = TopAppBarDefaults.pinnedScrollBehavior()
  Scaffold(
    modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
    topBar = {
      FormTopBar(
        title = stringResource(Res.string.add_medication_title),
        scrollBehavior = scroll,
        navigationIcon = Res.drawable.ic_addmed_close,
        navigationContentDescription = stringResource(Res.string.add_medication_close),
        onNavigate = onClose,
      )
    },
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val content = Modifier.widthIn(max = TabsTheme.sizes.maxContentWidth).fillMaxWidth()
        .padding(horizontal = TabsTheme.spacing.screenMargin)
      FindBar(query, modifier = content.padding(top = TabsTheme.spacing.small))
      CatalogueResults(query.text.toString(), search, onChoose, modifier = content)
    }
  }
}

@Composable
internal fun rememberCatalogueSearch(): suspend (String) -> List<CatalogueEntry> {
  val koin = getKoin()
  return remember(koin) {
    { query -> withContext(Dispatchers.Default) { koin.get<Catalogue>().search(query) } }
  }
}

@Composable
@Suppress("TooGenericExceptionCaught")
private fun CatalogueResults(
  query: String,
  search: suspend (String) -> List<CatalogueEntry>,
  onChoose: (MedicationChoice) -> Unit,
  modifier: Modifier = Modifier,
) {
  val focus = LocalFocusManager.current
  key(query) {
    val results by produceState<Result<List<CatalogueEntry>>?>(null, search) {
      if (query.isBlank()) return@produceState
      value = try {
        Result.success(search(query))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }
    FindResults(query.trim(), results, modifier = modifier, onChoose = {
      focus.clearFocus()
      onChoose(it)
    })
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FindBar(query: TextFieldState, modifier: Modifier = Modifier) {
  val focus = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current
  Surface(modifier = modifier, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    val searchDescription = stringResource(Res.string.find_search)
    val iconInset = TabsTheme.spacing.extraSmall
    TextField(
      state = query,
      modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = searchDescription },
      placeholder = { Text(stringResource(Res.string.find_placeholder)) },
      leadingIcon = {
        Icon(
          painterResource(Res.drawable.ic_find_search),
          contentDescription = null,
          modifier = Modifier.offset(x = iconInset),
        )
      },
      trailingIcon = if (query.text.isEmpty()) null else {
        {
          IconButton(
            onClick = {
              query.clearText()
              focus.requestFocus()
              keyboard?.show()
            },
            modifier = Modifier.offset(x = -iconInset),
          ) {
            Icon(painterResource(Res.drawable.ic_find_clear), stringResource(Res.string.find_clear))
          }
        }
      },
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      onKeyboardAction = { keyboard?.hide() },
      lineLimits = TextFieldLineLimits.SingleLine,
      shape = CircleShape,
      colors = SearchBarDefaults.inputFieldColors()
        .copy(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
    )
  }
  var hasTakenFocusOnOpening by retain { mutableStateOf(false) }
  LaunchedEffect(focus) {
    if (!hasTakenFocusOnOpening) {
      focus.requestFocus()
      hasTakenFocusOnOpening = true
    }
  }
}
