package dev.prota.launcher

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window

/**
 * A picture of the launcher's own window, for HomeCover to show when Home is pressed while the launcher is already
 * on screen. It is taken only then, stays in memory, and never contains another app.
 */
object LastScreen {
    private val handler = Handler(Looper.getMainLooper())

    fun capture(window: Window, onReady: (Bitmap) -> Unit) {
        val view = window.decorView
        if (view.width == 0 || view.height == 0) return
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        // Without a picture, for example when the window is already gone, the cover shows the wallpaper later.
        runCatching {
            PixelCopy.request(window, picture, { if (it == PixelCopy.SUCCESS) onReady(picture) }, handler)
        }
    }
}
