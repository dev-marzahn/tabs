package dev.marzahn.tabs.logic.files

import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

fun File.syncToDisk() = FileChannel.open(toPath(), StandardOpenOption.READ).use { it.force(true) }
