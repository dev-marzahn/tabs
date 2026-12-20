import java.io.File

data class ReleaseKey(
  val storeFile: File,
  val storePassword: String,
  val alias: String,
  val keyPassword: String,
) {
  override fun toString(): String =
    "ReleaseKey(storeFile=$storeFile, storePassword=REDACTED, alias=$alias, keyPassword=REDACTED)"

  companion object {
    const val STORE_FILE_VAR = "ANDROID_KEYSTORE_FILE"
    const val STORE_PASSWORD_VAR = "ANDROID_KEYSTORE_PASSWORD"
    const val KEY_ALIAS_VAR = "ANDROID_KEY_ALIAS"
    const val KEY_PASSWORD_VAR = "ANDROID_KEY_PASSWORD"

    val VARIABLES = listOf(
      STORE_FILE_VAR,
      STORE_PASSWORD_VAR,
      KEY_ALIAS_VAR,
      KEY_PASSWORD_VAR,
    )

    fun fromEnvironment(read: (String) -> String?): ReleaseKey? {
      val values = VARIABLES.associateWith { read(it).orEmpty() }
      val missing = values.filterValues(String::isEmpty).keys
      if (missing.size == VARIABLES.size) return null
      require(missing.isEmpty()) {
        "Release signing needs all of ${VARIABLES.joinToString()}; missing ${missing.joinToString()}"
      }
      return ReleaseKey(
        storeFile = File(values.getValue(STORE_FILE_VAR)),
        storePassword = values.getValue(STORE_PASSWORD_VAR),
        alias = values.getValue(KEY_ALIAS_VAR),
        keyPassword = values.getValue(KEY_PASSWORD_VAR),
      )
    }
  }
}
