package com.aistudio.familygames.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp

/**
 * Big one-touch player button (SPEC §3, §7.4).
 * Min 64dp in the player zone; text wraps freely, never a fixed width on
 * the text container; padding + free wrapping, never squeezed.
 *
 * [onPress] fires on press-down (hold controls: accelerate, rotate);
 * [onRelease] fires when the finger lifts; [onClick] fires on a tap.
 */
@Composable
fun PlayerButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onPress: (() -> Unit)? = null,
    onRelease: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = 64.dp, minHeight = 64.dp)
            .background(color, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress?.invoke()
                        tryAwaitRelease()
                        onRelease?.invoke()
                    },
                    onTap = { onClick?.invoke() }
                )
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = scaledSp(18f),
            textAlign = TextAlign.Center
        )
    }
}
