package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.ui.common.FormTopBar
import dev.marzahn.tabs.ui.common.PassingSnackbarEffect
import dev.marzahn.tabs.ui.common.PinnedBarScaffold
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_close
import dev.marzahn.tabs.ui.resources.backup_no_file_picker
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupScaffold(
  title: StringResource,
  isLocked: Boolean,
  snackbarHostState: SnackbarHostState,
  onClose: () -> Unit,
  bottomBar: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable (PaddingValues) -> Unit,
) {
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = { if (!isLocked) onClose() },
  )
  PinnedBarScaffold(
    modifier = modifier,
    snackbarHostState = snackbarHostState,
    topBar = {
      FormTopBar(
        title = stringResource(title),
        scrollBehavior = it,
        navigationContentDescription = stringResource(Res.string.backup_close),
        navigationEnabled = !isLocked,
        onNavigate = onClose,
      )
    },
    bottomBar = bottomBar,
    content = content,
  )
}

@Composable
internal fun PickerMissingEffect(isMissing: Boolean, snackbarHostState: SnackbarHostState, onAcknowledge: () -> Unit) {
  if (isMissing) {
    PassingSnackbarEffect(stringResource(Res.string.backup_no_file_picker), snackbarHostState, onAcknowledge)
  }
}
