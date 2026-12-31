package dev.marzahn.tabs.ui.addmedication

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.DiscardConfirmation
import dev.marzahn.tabs.ui.common.MedicationConfirmation
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_discard_body
import dev.marzahn.tabs.ui.resources.add_medication_discard_title
import dev.marzahn.tabs.ui.resources.edit_medication_archive_dialog_body
import dev.marzahn.tabs.ui.resources.edit_medication_archive_dialog_confirm
import dev.marzahn.tabs.ui.resources.edit_medication_archive_dialog_title
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_body
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_body_as_needed_stock
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_body_stock
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_confirm
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_title
import dev.marzahn.tabs.ui.resources.edit_medication_discard_body
import dev.marzahn.tabs.ui.resources.edit_medication_discard_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DiscardMedicationDialog(
  state: AddMedicationUiState,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  if (!state.showDiscardDialog) return
  val isEditMode = state.isEditMode
  DiscardConfirmation(
    title = stringResource(
      if (isEditMode) Res.string.edit_medication_discard_title else Res.string.add_medication_discard_title,
    ),
    body = stringResource(
      if (isEditMode) Res.string.edit_medication_discard_body else Res.string.add_medication_discard_body,
    ),
    onKeepEditing = { onEvent(AddMedicationEvent.DismissDiscard) },
    onDiscard = { onEvent(AddMedicationEvent.ConfirmDiscard) },
  )
}

@Composable
internal fun ArchiveMedicationDialog(medicationName: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
  MedicationConfirmation(
    title = stringResource(Res.string.edit_medication_archive_dialog_title, medicationName),
    body = stringResource(Res.string.edit_medication_archive_dialog_body),
    confirm = stringResource(Res.string.edit_medication_archive_dialog_confirm),
    onCancel = onCancel,
    onConfirm = onConfirm,
  )
}

@Composable
internal fun DeleteMedicationDialog(
  medicationName: String,
  body: StringResource,
  onCancel: () -> Unit,
  onConfirm: () -> Unit,
) {
  MedicationConfirmation(
    title = stringResource(Res.string.edit_medication_delete_dialog_title, medicationName),
    body = stringResource(body),
    confirm = stringResource(Res.string.edit_medication_delete_dialog_confirm),
    onCancel = onCancel,
    onConfirm = onConfirm,
  )
}

internal fun deleteDialogBody(isAsNeeded: Boolean, hasStock: Boolean): StringResource = when {
  !hasStock -> Res.string.edit_medication_delete_dialog_body
  isAsNeeded -> Res.string.edit_medication_delete_dialog_body_as_needed_stock
  else -> Res.string.edit_medication_delete_dialog_body_stock
}
