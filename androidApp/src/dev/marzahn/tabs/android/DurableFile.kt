package dev.marzahn.tabs.android

import dev.marzahn.tabs.logic.files.syncToDisk
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

internal class DurableFile(private val directory: File, name: String) {
  private val file = File(directory, name)
  private val nextFile = File(directory, "$name.next")

  fun readTextIfThere(): String? = if (file.exists()) file.readText() else null

  fun replaceText(text: String): Boolean = try {
    FileOutputStream(nextFile).use {
      it.write(text.encodeToByteArray())
      it.fd.sync()
    }
    nextFile.renameTo(file).also { directory.syncToDisk() }
  } catch (_: IOException) {
    false
  }

  fun delete() {
    nextFile.delete()
    file.delete()
  }
}
