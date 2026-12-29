package dev.prota.launcher

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.graphics.asAndroidBitmap

/**
 * Hides Google's home screen until the launcher is up, behind the launcher's wallpaper or, when the launcher was
 * already showing, behind a picture of it. It only covers: it takes no
 * focus, keys or touches, reads nothing, and goes away by itself if the launcher does not come.
 */
class HomeCover(private val service: AccessibilityService, private val handler: Handler) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: Cover? = null
    private val lift = Runnable { view?.animate()?.alpha(0f)?.setDuration(LIFT_MS)?.withEndAction(::hide) }

    /** @param picture shown instead of the wallpaper; it also replaces what an open cover shows. */
    fun show(picture: Bitmap? = null) {
        liftIn(LONGEST_MS)
        view?.let {
            it.animate().cancel()
            it.alpha = 1f
            if (picture != null) it.show(picture)
            return
        }
        val params = LayoutParams(
            LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply { fitInsetsTypes = 0 }
        val cover = Cover(picture ?: Wallpapers.latest?.image?.asAndroidBitmap())
        // Without the cover the redirect still works, only less smoothly.
        if (runCatching { windows.addView(cover, params) }.isSuccess) view = cover
    }

    fun liftIn(ms: Long) {
        handler.removeCallbacks(lift)
        if (view != null || ms == LONGEST_MS) handler.postDelayed(lift, ms)
    }

    fun hide() {
        handler.removeCallbacks(lift)
        view?.let { runCatching { windows.removeViewImmediate(it) } }
        view = null
    }

    private inner class Cover(private var picture: Bitmap?) : View(service) {
        private val area = Rect()
        fun show(next: Bitmap) {
            picture = next
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(BASE)
            area.set(0, 0, width, height)
            picture?.let { canvas.drawBitmap(it, null, area, null) }
        }
    }

    private companion object {
        const val LONGEST_MS = 2_200L // Longer than HomeGuard.RECHECK_MS plus a start.
        const val LIFT_MS = 120L
        const val BASE = 0xFF030405.toInt()
    }
}
