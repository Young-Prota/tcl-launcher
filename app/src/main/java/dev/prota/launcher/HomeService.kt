package dev.prota.launcher

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import kotlin.concurrent.thread

/** Opens the launcher when Google TV's home screen appears. Receives no keys and reads no content. */
class HomeService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val guard by lazy { HomeGuard(packageName) }
    private val cover by lazy { HomeCover(this, handler) }
    private var rechecks = 0
    private var listening = false
    private var unlock: BroadcastReceiver? = null

    override fun onServiceConnected() {
        running = this
        @Suppress("DEPRECATION") // Only sending it is restricted.
        if (!listening) registerReceiver(homeUsed, IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS), RECEIVER_NOT_EXPORTED)
        listening = true
        thread { Wallpapers.at(applicationContext, System.currentTimeMillis()) } // Ready for the cover.
        if (getSystemService(UserManager::class.java).isUserUnlocked) return nudgeAfterBoot()
        unlock = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                stopWaiting()
                nudgeAfterBoot()
            }
        }.also { registerReceiver(it, IntentFilter(Intent.ACTION_USER_UNLOCKED), RECEIVER_NOT_EXPORTED) }
        if (getSystemService(UserManager::class.java).isUserUnlocked) {
            stopWaiting()
            nudgeAfterBoot()
        }
    }

    private fun stopWaiting() {
        unlock?.let(::unregisterReceiver)
        unlock = null
    }

    override fun onDestroy() {
        if (running === this) running = null
        handler.removeCallbacksAndMessages(null)
        cover.hide()
        if (listening) unregisterReceiver(homeUsed)
        listening = false
        stopWaiting()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString() ?: return
        if (cls == MainActivity::class.java.name) cover.liftIn(HomeGuard.UNCOVER_MS)
        when (guard.onWindow(pkg, cls, SystemClock.elapsedRealtime()) { isActivity(pkg, cls) }) {
            HomeGuard.Action.OPEN_SOON -> openSoon()
            HomeGuard.Action.CANCEL -> {
                handler.removeCallbacks(redirect)
                cover.hide()
            }
            HomeGuard.Action.NONE -> Unit
        }
    }

    private fun openSoon() {
        if (!MainActivity.inFront) cover.show()
        handler.removeCallbacks(redirect)
        handler.postDelayed(redirect, HomeGuard.OPEN_DELAY_MS)
    }

    /** Android announces to every app that Home was used; the button itself stays with the system. */
    private val homeUsed = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getStringExtra("reason") == "homekey" && !MainActivity.inFront && guard.onHomeUsed()) openSoon()
        }
    }

    private val redirect = Runnable {
        guard.onRedirect()
        rechecks = HomeGuard.RECHECKS
        openLauncher()
    }

    private val recheck = Runnable {
        if (!MainActivity.inFront && !guard.movedOn && rechecks > 0) {
            rechecks--
            cover.show()
            openLauncher()
        }
    }

    private fun openLauncher() {
        // Started like an app, not as Home, so Google's launcher keeps serving the remote's app buttons.
        startActivity(
            Intent(this, MainActivity::class.java).putExtra(MainActivity.FROM_HOME, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
        handler.removeCallbacks(recheck)
        handler.postDelayed(recheck, HomeGuard.RECHECK_MS)
    }

    private fun isActivity(pkg: String, cls: String) = try {
        packageManager.getActivityInfo(ComponentName(pkg, cls), 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /**
     * After a restart Google's home is often up before this service, so no event arrives for it. An invisible
     * screen that opens and closes once makes whatever is in front report itself again.
     */
    private fun nudgeAfterBoot() {
        val boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
        val prefs = getSharedPreferences("boot", MODE_PRIVATE)
        if (boot == prefs.getInt("nudged", -1) || SystemClock.elapsedRealtime() > HomeGuard.BOOT_WINDOW_MS) return
        prefs.edit().putInt("nudged", boot).apply()
        startActivity(
            Intent(this, BootNudgeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
    }

    override fun onInterrupt() = Unit

    companion object {
        private var running: HomeService? = null

        /** Home was used with the launcher on screen: keep showing it. */
        fun hold(picture: Bitmap) { running?.cover?.show(picture) }

        fun keepStockHome() { running?.guard?.keepStock(SystemClock.elapsedRealtime()) }
    }
}
