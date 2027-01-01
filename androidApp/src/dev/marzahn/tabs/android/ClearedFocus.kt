package dev.marzahn.tabs.android

import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.core.view.doOnAttach

internal fun ComponentActivity.keepClearedFocusOffTheFieldsInTouchMode() {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
    val content = findViewById<ViewGroup>(android.R.id.content)
    content.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    content.viewTreeObserver.addOnTouchModeChangeListener { isInTouchMode ->
      if (isInTouchMode) content.takeFocusBeforeItsFields() else content.leaveFocusToItsFields()
    }
    content.doOnAttach { if (content.isInTouchMode) content.takeFocusBeforeItsFields() }
  }
}

private fun ViewGroup.takeFocusBeforeItsFields() {
  descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
  isFocusableInTouchMode = true
}

private fun ViewGroup.leaveFocusToItsFields() {
  descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
  stopBeingFocusableOnceTheKeyPressHasMovedTheFocus()
}

private fun ViewGroup.stopBeingFocusableOnceTheKeyPressHasMovedTheFocus() {
  post { isFocusable = isInTouchMode }
}
