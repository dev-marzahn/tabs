package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

fun <Text> englishTextForCount(count: Int, one: Text, more: Text): Text = if (count == 1) one else more

@Composable
internal fun countStringResource(count: Int, one: StringResource, more: StringResource): String =
  stringResource(englishTextForCount(count, one, more), count)
