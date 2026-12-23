package dev.marzahn.tabs.android.backup

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import dev.marzahn.tabs.android.LatestStarted
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.ui.backup.BackupDestination
import dev.marzahn.tabs.ui.backup.BackupFileName
import dev.marzahn.tabs.ui.backup.BackupFilePicker
import dev.marzahn.tabs.ui.backup.FileChoice
import dev.marzahn.tabs.ui.backup.withExtension
import kotlinx.coroutines.CompletableDeferred

private const val BACKUP_MIME_TYPE = "application/octet-stream"
private const val EVERY_MIME_TYPE = "*/*"

class SystemFilePicker(context: Context) : BackupFilePicker {
  private class Launchers(
    val create: ActivityResultLauncher<String>,
    val open: ActivityResultLauncher<Array<String>>,
  )

  private val resolver = context.contentResolver
  private val screens = LatestStarted<Launchers>()
  private var pendingChoice: CompletableDeferred<Uri?>? = null

  fun bindTo(activity: ComponentActivity, onPlaceChosenAfterStop: (BackupDestination) -> Unit) {
    val bound = Launchers(
      create = activity.registerForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { place ->
        val isAwaited = deliver(place)
        if (!isAwaited && place != null) onPlaceChosenAfterStop(ContentDestination(resolver, place))
      },
      open = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { deliver(it) },
    )
    screens.follow(activity.lifecycle, bound)
  }

  override suspend fun chooseWhereToSave(suggestedName: BackupFileName): FileChoice<BackupDestination> {
    val name = suggestedName.withExtension()
    return choose(launch = { create.launch(name) }) { place -> ContentDestination(resolver, place) }
  }

  override suspend fun chooseFileToOpen(): FileChoice<BackupSource> =
    choose(launch = { open.launch(arrayOf(EVERY_MIME_TYPE)) }) { place ->
      BackupSource { checkNotNull(resolver.openInputStream(place)) }
    }

  private suspend fun <T> choose(launch: Launchers.() -> Unit, toFile: (Uri) -> T): FileChoice<T> {
    val choice = CompletableDeferred<Uri?>()
    pendingChoice = choice
    return try {
      checkNotNull(screens.current.value) { "No activity can show the file picker" }.launch()
      choice.await()?.let { FileChoice.Chosen(toFile(it)) } ?: FileChoice.Closed
    } catch (_: ActivityNotFoundException) {
      FileChoice.NoPicker
    } finally {
      choice.cancel()
    }
  }

  private fun deliver(place: Uri?): Boolean = pendingChoice?.complete(place) ?: false
}
