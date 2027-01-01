package dev.marzahn.tabs.android.lock

import android.content.Context
import android.view.View
import android.view.Window
import android.view.WindowManager.LayoutParams
import android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
import android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
import android.view.WindowManager.LayoutParams.TYPE_APPLICATION
import androidx.activity.ComponentActivity
import dev.marzahn.tabs.android.R

internal class PlainWindow(context: Context) : View(context) {
  init {
    setBackgroundResource(R.color.surface)
  }
}

internal suspend fun ComponentActivity.withPlainWindowInFront(whileInFront: suspend () -> Unit) {
  val plainWindow = PlainWindow(this)
  windowManager.addView(plainWindow, window.sameLayoutLettingInputThrough())
  try {
    whileInFront()
  } finally {
    windowManager.removeViewImmediate(plainWindow)
  }
}

private fun Window.sameLayoutLettingInputThrough() = LayoutParams().apply {
  copyFrom(attributes)
  type = TYPE_APPLICATION
  flags = flags or FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCHABLE
  windowAnimations = 0
}
