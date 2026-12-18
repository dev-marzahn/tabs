package dev.marzahn.tabs.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import dev.marzahn.tabs.ui.common.ScreenTopBar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.about_app_licence
import dev.marzahn.tabs.ui.resources.about_app_name
import dev.marzahn.tabs.ui.resources.about_attribution
import dev.marzahn.tabs.ui.resources.about_catalogue
import dev.marzahn.tabs.ui.resources.about_gpl
import dev.marzahn.tabs.ui.resources.about_nhs_credit
import dev.marzahn.tabs.ui.resources.about_no_browser
import dev.marzahn.tabs.ui.resources.about_ogl
import dev.marzahn.tabs.ui.resources.about_source
import dev.marzahn.tabs.ui.resources.about_title
import dev.marzahn.tabs.ui.resources.about_version
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val LICENCE_URL = "https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AboutScreen(version: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  val snackbar = remember { SnackbarHostState() }
  val spacing = TabsTheme.spacing
  Scaffold(
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = { ScreenTopBar(Res.string.about_title, onBack, scrollBehavior) },
    snackbarHost = { SnackbarHost(snackbar) },
  ) { padding ->
    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
      Column(
        Modifier.widthIn(max = TabsTheme.sizes.maxContentWidth)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(spacing.screenMargin),
      ) {
        Text(stringResource(Res.string.about_app_name), style = MaterialTheme.typography.displaySmallEmphasized)
        Text(
          stringResource(Res.string.about_version, version),
          modifier = Modifier.padding(vertical = spacing.small),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          style = MaterialTheme.typography.bodyLarge,
        )
        LicenceGroup(Res.string.about_app_licence) {
          Text(stringResource(Res.string.about_gpl))
        }
        LicenceGroup(Res.string.about_catalogue) {
          Text(stringResource(Res.string.about_source))
          Text(stringResource(Res.string.about_nhs_credit))
          Attribution(snackbar)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenceGroup(title: StringResource, content: @Composable () -> Unit) {
  val spacing = TabsTheme.spacing
  Column(Modifier.padding(top = spacing.extraLarge), verticalArrangement = Arrangement.spacedBy(spacing.small)) {
    Text(
      stringResource(title),
      color = MaterialTheme.colorScheme.primary,
      style = MaterialTheme.typography.titleSmall,
    )
    Surface(color = TabsTheme.colors.rowContainer, shape = MaterialTheme.shapes.largeIncreased) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(spacing.large),
        verticalArrangement = Arrangement.spacedBy(spacing.large),
      ) {
        content()
      }
    }
  }
}

internal fun UriHandler.tryOpenLicence(): Boolean = try {
  openUri(LICENCE_URL)
  true
} catch (_: IllegalArgumentException) {
  false
} catch (_: SecurityException) {
  false
}

@Composable
private fun Attribution(snackbar: SnackbarHostState) {
  val browser = LocalUriHandler.current
  val scope = rememberCoroutineScope()
  val unavailable = stringResource(Res.string.about_no_browser)
  val licence = stringResource(Res.string.about_ogl)
  val paragraph = stringResource(Res.string.about_attribution, licence)
  val start = paragraph.indexOf(licence)
  val style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
  val link = LinkAnnotation.Url(LICENCE_URL, TextLinkStyles(style)) {
    if (!browser.tryOpenLicence()) {
      scope.launch { snackbar.showSnackbar(unavailable) }
    }
  }
  Text(
    buildAnnotatedString {
      append(paragraph)
      addLink(link, start, start + licence.length)
    },
  )
}
