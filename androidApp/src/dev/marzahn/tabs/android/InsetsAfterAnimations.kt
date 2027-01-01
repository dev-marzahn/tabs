package dev.marzahn.tabs.android

import android.view.View
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat

internal fun ComponentActivity.dropInsetsLeftOverByTheirAnimations() {
  val content = findViewById<View>(android.R.id.content)
  ViewCompat.setWindowInsetsAnimationCallback(content, FreshInsetsAfterEachAnimation(content))
}

private class FreshInsetsAfterEachAnimation(private val content: View) :
  WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
  override fun onProgress(
    insets: WindowInsetsCompat,
    runningAnimations: List<WindowInsetsAnimationCompat>,
  ): WindowInsetsCompat = insets

  override fun onEnd(animation: WindowInsetsAnimationCompat) = content.requestApplyInsets()
}
