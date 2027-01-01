package dev.marzahn.tabs.ui.test

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher

internal fun hasError(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.Error, text)
