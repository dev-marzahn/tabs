package dev.marzahn.tabs.android

import android.content.SharedPreferences
import androidx.core.content.edit

internal fun SharedPreferences.editAndCommit(changes: SharedPreferences.Editor.() -> Unit): Boolean {
  var isSaved = false
  edit {
    changes()
    isSaved = commit()
  }
  return isSaved
}
