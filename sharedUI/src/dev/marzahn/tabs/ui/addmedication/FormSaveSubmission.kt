package dev.marzahn.tabs.ui.addmedication

internal data class FormSaveSubmission(
  val nextState: AddMedicationUiState,
  val validated: ValidatedAddMedication?,
)

internal fun prepareFormSaveSubmission(
  state: AddMedicationUiState,
  nextFocusRequestId: () -> Int,
): FormSaveSubmission {
  val result = validateAddMedicationForm(state)
  val validated = result.validated
  return if (validated == null) {
    val focusTarget = result.firstError?.let {
      FormFocusRequest(target = it, requestId = nextFocusRequestId())
    }
    FormSaveSubmission(
      nextState = result.updatedState.copy(focusRequest = focusTarget),
      validated = null,
    )
  } else {
    FormSaveSubmission(
      nextState = result.updatedState.copy(isSaving = true, focusRequest = null),
      validated = validated,
    )
  }
}
