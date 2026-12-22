package dev.marzahn.tabs.ui.backup

private const val MIN_PASSWORD_CHARACTERS = 8

enum class PasswordChoice { WithPassword, NoPassword }

enum class RepeatedPasswordError { Missing, Different }

data class SaveBackupForm(
  val choice: PasswordChoice = PasswordChoice.WithPassword,
  val password: String = "",
  val repeatedPassword: String = "",
  val isPasswordTooShort: Boolean = false,
  val repeatedPasswordError: RepeatedPasswordError? = null,
  val refusals: Int = 0,
  val isPickerMissing: Boolean = false,
  val failure: BackupSave.NotSaved? = null,
) {
  val passwordToUse: String?
    get() = password.takeIf { choice == PasswordChoice.WithPassword }

  val isRefused: Boolean
    get() = choice == PasswordChoice.WithPassword && (isPasswordTooShort || repeatedPasswordError != null)

  fun checked(): SaveBackupForm {
    if (choice == PasswordChoice.NoPassword) return this
    val checked = copy(
      isPasswordTooShort = password.count { !it.isLowSurrogate() } < MIN_PASSWORD_CHARACTERS,
      repeatedPasswordError = when {
        repeatedPassword.isEmpty() -> RepeatedPasswordError.Missing
        repeatedPassword != password -> RepeatedPasswordError.Different
        else -> null
      },
    )
    return if (checked.isRefused) checked.copy(refusals = refusals + 1) else checked
  }

  override fun toString(): String = "SaveBackupForm(choice=$choice)"
}
