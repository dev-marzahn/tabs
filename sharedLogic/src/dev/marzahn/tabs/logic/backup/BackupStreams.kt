package dev.marzahn.tabs.logic.backup

import java.io.InputStream
import java.io.OutputStream

fun interface BackupSink {
  fun open(): OutputStream
}

fun interface BackupSource {
  fun open(): InputStream
}
