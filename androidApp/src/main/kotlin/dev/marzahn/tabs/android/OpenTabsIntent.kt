package dev.marzahn.tabs.android

import android.content.Context
import android.content.Intent

internal fun openTabsIntent(context: Context) =
  Intent(context, MainActivity::class.java).setFlags(
    Intent.FLAG_ACTIVITY_NEW_TASK or
      Intent.FLAG_ACTIVITY_CLEAR_TOP or
      Intent.FLAG_ACTIVITY_SINGLE_TOP,
  )
