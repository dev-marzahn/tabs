package dev.marzahn.tabs.android.backup

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
  private var launchers: Launchers? = null
  private var pendingChoice: CompletableDeferred<Uri?>? = null

  fun bindTo(activity: ComponentActivity) {
    val bound = Launchers(
      create = activity.registerForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
        ::deliver,
      ),
      open = activity.registerForActivityResult(ActivityResultContracts.OpenDocument(), ::deliver),
    )
    launchers = bound
    activity.lifecycle.addObserver(
      LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_DESTROY && launchers === bound) launchers = null
      },
    )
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
    try {
      checkNotNull(launchers) { "No activity can show the file picker" }.launch()
    } catch (_: ActivityNotFoundException) {
      return FileChoice.NoPicker
    }
    return choice.await()?.let { FileChoice.Chosen(toFile(it)) } ?: FileChoice.Closed
  }

  private fun deliver(place: Uri?) {
    pendingChoice?.complete(place)
  }
}
