package dev.marzahn.tabs.logic.backup

import java.io.InputStream
import java.io.OutputStream

actual fun interface BackupSink {
  fun open(): OutputStream
}

actual fun interface BackupSource {
  fun open(): InputStream
}
