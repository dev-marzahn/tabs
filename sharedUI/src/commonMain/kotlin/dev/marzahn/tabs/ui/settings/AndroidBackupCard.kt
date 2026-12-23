package dev.marzahn.tabs.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.ui.addmedication.FormInfoCard
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.settings_android_backup_conditions
import dev.marzahn.tabs.ui.resources.settings_android_backup_title
import dev.marzahn.tabs.ui.resources.settings_android_backup_unavailable
import org.jetbrains.compose.resources.stringResource

internal expect fun canAndroidBackUpTabs(): Boolean

@Composable
internal fun AndroidBackupCard(modifier: Modifier = Modifier) {
  FormInfoCard(
    heading = stringResource(Res.string.settings_android_backup_title),
    text = stringResource(
      if (canAndroidBackUpTabs()) {
        Res.string.settings_android_backup_conditions
      } else {
        Res.string.settings_android_backup_unavailable
      },
    ),
    modifier = modifier.semantics(mergeDescendants = true) {},
  )
}
