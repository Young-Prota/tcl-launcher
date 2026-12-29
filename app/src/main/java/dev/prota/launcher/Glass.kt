package dev.prota.launcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round

val Base = Color(0xFF030405)
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

private val sheen = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.10f), 0.45f to Color.White.copy(alpha = 0.03f), 1f to Color.White.copy(alpha = 0.05f),
)
/** Glass without live blur: the matching part of a pre-blurred wallpaper, and a faint sheen. */
@Composable
fun Modifier.glass(shape: Shape, shade: () -> Float = { 0f }): Modifier {
    val backdrop = LocalBackdrop.current ?: return this
    var position by remember { mutableStateOf(Offset.Zero) }
    val window = LocalWindowInfo.current.containerSize
    return onPlaced { position = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val origin = position.round()
            fun draw(image: ImageBitmap, alpha: Float) = drawImage(
                image, dstOffset = IntOffset(-origin.x, -origin.y), dstSize = IntSize(window.width, window.height),
                alpha = alpha, filterQuality = FilterQuality.Low,
            )
            backdrop.previous?.let { draw(it.blurred, 1f) }
            draw(backdrop.current.blurred, if (backdrop.previous == null) 1f else backdrop.fade.value)
            if (shade() > 0f) drawRect(Color.Black, alpha = shade())
            drawRect(sheen)
        }
}
