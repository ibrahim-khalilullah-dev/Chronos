package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Automatically brings a focused input field smoothly into view inside scrollable sheets/dialogs,
 * adding generous bottom clearance so the field is never hidden beneath a sticky bottom Save CTA
 * or the soft keyboard (IME) as it animates open or switches fields.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bringIntoViewOnFocus(
  extraBottomClearance: Dp = 96.dp
): Modifier = composed {
  val bringIntoViewRequester = remember { BringIntoViewRequester() }
  var isFocused by remember { mutableStateOf(false) }
  var fieldSize by remember { mutableStateOf(IntSize.Zero) }
  val density = LocalDensity.current
  val imeBottomPx = WindowInsets.ime.getBottom(density)
  val extraBottomPx = with(density) { extraBottomClearance.toPx() }

  LaunchedEffect(isFocused, imeBottomPx) {
    if (isFocused) {
      delay(120)
      val targetRect = if (fieldSize.width > 0 && fieldSize.height > 0) {
        Rect(
          left = 0f,
          top = 0f,
          right = fieldSize.width.toFloat(),
          bottom = fieldSize.height.toFloat() + extraBottomPx
        )
      } else {
        null
      }
      bringIntoViewRequester.bringIntoView(targetRect)
    }
  }

  this
    .bringIntoViewRequester(bringIntoViewRequester)
    .onGloballyPositioned { coordinates ->
      fieldSize = coordinates.size
    }
    .onFocusEvent { focusState ->
      isFocused = focusState.isFocused
    }
}
