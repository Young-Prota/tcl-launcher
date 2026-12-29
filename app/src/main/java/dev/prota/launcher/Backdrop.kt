package dev.prota.launcher

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

class Wallpaper(val index: Int, val image: ImageBitmap, val blurred: ImageBitmap)

/** Loads wallpapers and keeps the latest one, which HomeCover shows too. */
object Wallpapers {
    @Volatile var latest: Wallpaper? = null
        private set

    fun indexAt(context: Context, now: Long) = wallpaperIndex(
        Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY),
        context.resources.getIntArray(R.array.wallpaper_hours),
    )

    fun at(context: Context, now: Long): Wallpaper {
        val index = indexAt(context, now)
        latest?.let { if (it.index == index) return it }
        return Wallpaper(index, bitmap(context, R.array.wallpapers, index), bitmap(context, R.array.wallpapers_blurred, index))
            .also { latest = it }
    }

    private fun bitmap(context: Context, array: Int, index: Int): ImageBitmap {
        val list = context.resources.obtainTypedArray(array)
        val id = list.getResourceId(index, 0)
        list.recycle()
        return BitmapFactory.decodeResource(context.resources, id).asImageBitmap().apply { prepareToDraw() }
    }
}

/** The wallpaper for the local time, and the previous one while they crossfade. */
class Backdrop(private val context: Context, now: Long) {
    var current by mutableStateOf(Wallpapers.at(context, now))
        private set
    var previous by mutableStateOf<Wallpaper?>(null)
        private set
    val fade = Animatable(1f)

    suspend fun update(now: Long) {
        if (Wallpapers.indexAt(context, now) != current.index) {
            val next = withContext(Dispatchers.IO) { Wallpapers.at(context, now) }
            fade.snapTo(0f)
            previous = current
            current = next
        }
        // Also finishes a crossfade that was interrupted.
        if (previous != null) {
            fade.animateTo(1f, tween(FADE_MS))
            previous = null
        }
    }

    private companion object { const val FADE_MS = 1500 }
}

/** The last period that has started; before the first one of the day, the one from the evening before. */
fun wallpaperIndex(hour: Int, starts: IntArray) = starts.indexOfLast { it <= hour }.let { if (it < 0) starts.lastIndex else it }

@Composable
fun rememberBackdrop(context: Context, now: Long): Backdrop {
    val backdrop = remember { Backdrop(context.applicationContext, now) }
    LaunchedEffect(now) { backdrop.update(now) }
    return backdrop
}

@Composable
fun BackdropImage(backdrop: Backdrop) = Box(
    Modifier.fillMaxSize().drawBehind {
        val size = IntSize(size.width.toInt(), size.height.toInt())
        backdrop.previous?.let { drawImage(it.image, dstSize = size, filterQuality = FilterQuality.Low) }
        val alpha = if (backdrop.previous == null) 1f else backdrop.fade.value
        drawImage(backdrop.current.image, dstSize = size, alpha = alpha, filterQuality = FilterQuality.Low)
    },
)
