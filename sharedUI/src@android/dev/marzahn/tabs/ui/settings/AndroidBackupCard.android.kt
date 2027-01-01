package dev.marzahn.tabs.ui.settings

import android.os.Build

internal actual fun canAndroidBackUpTabs(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
