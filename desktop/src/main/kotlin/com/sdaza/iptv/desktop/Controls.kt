package com.sdaza.iptv.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A thin track with a small round knob, for volume and seeking: a click jumps there, a drag follows the pointer.
 * The knob grows a little under the pointer so it's easy to find without being loud.
 */
@Composable
fun SlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: () -> Unit = {},
) {
    val change by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)
    val range by rememberUpdatedState(valueRange)
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    fun valueAt(x: Float, width: Int): Float {
        val f = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
        return range.start + f * (range.endInclusive - range.start)
    }
    Canvas(
        modifier.height(18.dp).hoverable(hover).hand()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    change(valueAt(offset.x, size.width))
                    finish()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> dragging = true; change(valueAt(offset.x, size.width)) },
                    onDragEnd = { dragging = false; finish() },
                    onDragCancel = { dragging = false; finish() },
                ) { input, _ -> change(valueAt(input.position.x, size.width)) }
            },
    ) {
        val track = 3.dp.toPx()
        val y = size.height / 2
        val knob = (if (hovered || dragging) 6.dp else 4.5.dp).toPx()
        val filled = size.width * fraction
        drawRoundRect(Palette.Raised, Offset(0f, y - track / 2), Size(size.width, track), CornerRadius(track / 2))
        drawRoundRect(Palette.Accent, Offset(0f, y - track / 2), Size(filled, track), CornerRadius(track / 2))
        drawCircle(Color.White, knob, Offset(filled.coerceIn(knob, size.width - knob), y))
    }
}

/** Two options side by side in one pill, as the TV page's Channels and Guide. */
@Composable
fun Segmented2(first: Pair<String, Boolean>, second: Pair<String, Boolean>, onSelect: (second: Boolean) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.Raised).padding(2.dp)) {
        listOf(first, second).forEachIndexed { index, (label, on) ->
            Box(
                Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) Palette.Highlight else Color.Transparent)
                    .hand().clickable { onSelect(index == 1) }.padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    label,
                    color = if (on) Palette.TextPrimary else Palette.TextSecondary,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
