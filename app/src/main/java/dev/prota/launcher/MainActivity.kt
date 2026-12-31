package dev.prota.launcher

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

fun isOk(keyCode: Int) =
    keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

class MainActivity : ComponentActivity() {
    val model by lazy { Model(applicationContext) }
    var section by mutableStateOf(Section.APPS)
        private set
    /** Settings shows the hidden apps instead of its own rows. */
    var showHidden by mutableStateOf(false)
        private set
    val field = TextFieldState()
    /** Asks the search field to open the keyboard once it has the focus. */
    var typing by mutableStateOf(false)
    /** The keyboard opens by itself once per visit to Search, so it stays closed after Back. */
    private var keyboardOffered = false
    private var inKey = false
    val focus = FocusMemory { inKey }
    val menuFocus = FocusMemory { inKey }
    private var menu by mutableStateOf<App?>(null)
    var menuFor
        get() = menu
        set(app) {
            menuFocus.forget()
            menu = app
            dropOk = app != null && inKey
        }

    /** OK is still held after it opened the menu; the rest of that press belongs to nobody. */
    private var dropOk = false
    /** The way home is not animated while the picture for HomeCover is taken. */
    var jump by mutableStateOf(false)
        private set
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set
    /** Goes up each time Home is pressed, to put the focus back on the first app. */
    var homePresses by mutableIntStateOf(0)
        private set

    /** Goes up each time a section is entered from the sidebar, to bring its lists back to the top. */
    var entries by mutableIntStateOf(0)
        private set

    private val clock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { now = System.currentTimeMillis() }
    }
    /**
     * Android announces to every app that Home was used. This is not the button press itself, which stays with the
     * system; the launcher only holds its own picture while Google's home passes behind it.
     */
    private val homeUsed = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!inFront || intent.getStringExtra("reason") != "homekey") return
            val atTop = menuFor == null && section == Section.APPS && focus.isOn(firstKey(this@MainActivity))
            LastScreen.capture(window) { picture ->
                HomeService.hold(picture)
                if (!atTop) goToTop()
            }
        }

        /** Behind the held picture, then in its place, instead of after Google's home has passed. */
        private fun goToTop() {
            jump = true
            menuFor = null
            goHome()
            val view = window.decorView
            view.postOnAnimation { view.postOnAnimation { view.postOnAnimation {
                jump = false
                LastScreen.capture(window, HomeService::hold)
            } } }
        }
    }
    private val packages = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Really uninstalled, not updated: if it is installed again one day, it should be visible.
            if (intent.action == Intent.ACTION_PACKAGE_REMOVED && !intent.getBooleanExtra(Intent.EXTRA_REPLACING, false))
                intent.data?.schemeSpecificPart?.let { model.setHidden(it, false) }
            lifecycleScope.launch { model.loadApps() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            // One level at a time: menu, hidden apps, section, sidebar, Apps. Home is the last screen, so Back never leaves it.
            override fun handleOnBackPressed() {
                when {
                    menuFor != null -> menuFor = null
                    !focus.inSidebar -> if (showHidden) closeHidden() else focus.request(sideKey(section))
                    section != Section.APPS -> {
                        field.clearText()
                        focus.request(sideKey(Section.APPS))
                    }
                }
            }
        })
        registerReceiver(packages, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }, RECEIVER_NOT_EXPORTED)
        model.watchNetwork(Handler(Looper.getMainLooper()))
        lifecycleScope.launch { model.loadApps() }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING) // The keyboard covers, nothing jumps.
        setContent { LauncherScreen(this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!intent.hasExtra(FROM_HOME)) return
        menuFor = null
        goHome()
    }

    /** Back to the first app, where the launcher starts. */
    private fun goHome() {
        section = Section.APPS
        showHidden = false
        field.clearText()
        typing = false
        keyboardOffered = false
        focus.forget()
        homePresses++
    }

    /** Lets the focus memory tell the person's moves from Android's own. */
    @SuppressLint("RestrictedApi") // The library marks its own override as internal.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (dropOk && isOk(event.keyCode)) {
            val newPress = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
            if (newPress || event.action == KeyEvent.ACTION_UP) dropOk = false
            if (!newPress) return true
        }
        inKey = true
        return try { super.dispatchKeyEvent(event) } finally { inKey = false }
    }

    override fun onStart() {
        super.onStart()
        now = System.currentTimeMillis()
        registerReceiver(clock, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }, RECEIVER_NOT_EXPORTED)
        @Suppress("DEPRECATION") // Only sending it is restricted.
        registerReceiver(homeUsed, IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS), RECEIVER_NOT_EXPORTED)
        model.watchInputs(Handler(Looper.getMainLooper()))
    }

    override fun onStop() {
        model.stopInputs()
        unregisterReceiver(homeUsed)
        unregisterReceiver(clock)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        inFront = true
        now = System.currentTimeMillis()
    }

    override fun onPause() {
        inFront = false
        super.onPause()
    }

    override fun onDestroy() {
        unregisterReceiver(packages)
        model.stopNetwork()
        super.onDestroy()
    }

    fun show(which: Section) {
        if (which == section) return
        if (which == Section.INPUTS) model.loadInputs()
        section = which
        showHidden = false
        typing = false
        keyboardOffered = false
    }

    /**
     * From the sidebar into the section, always at its top and first item. In Search, OK always opens the keyboard,
     * moving right only the first time.
     * @return whether the focus moved already. Otherwise it follows once the list is back at its top.
     */
    fun enterSection(ok: Boolean): Boolean {
        entries++
        if (section != Section.SEARCH) {
            focus.aim(firstKey(this))
            return false
        }
        val moved = focus.request(firstKey(this))
        if (moved && (ok || !keyboardOffered)) {
            keyboardOffered = true
            typing = true
        }
        return moved
    }

    /** A hidden app, found in Search, stays hidden and out of Recents. */
    fun launchApp(app: App) {
        if (open(app.intent) && !model.isHidden(app)) model.opened(app.packageName)
    }

    fun open(intent: Intent) = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        toast(getString(R.string.unavailable))
        false
    } catch (_: SecurityException) {
        toast(getString(R.string.unavailable))
        false
    }

    fun openGoogleTv() {
        HomeService.keepStockHome()
        open(Links.googleTv.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun toggleFavorite(app: App) {
        val before = model.favorites
        // Apps that are hidden or no longer installed give up their place when a new one needs it.
        val current = if (app.packageName in before || before.size < Favorites.MAX) before else before.filter { p -> model.apps.any { it.packageName == p } }
        val after = Favorites.toggle(current, app.packageName)
        if (after == current) toast(getString(R.string.home_full, Favorites.MAX)) else model.save(after)
    }

    fun hide(app: App) {
        val row = when (focus.list) {
            "fav" -> model.homeApps
            "rec" -> model.recentApps
            else -> model.apps
        }
        // Search still shows the app, so the focus stays on it. Elsewhere the card goes away.
        val next = if (focus.list == "find") app.packageName else Favorites.neighbor(row.map { it.packageName }, app.packageName)
        model.setHidden(app.packageName, true)
        focus.aim(next?.let { "${focus.list}:$it" } ?: firstKey(this))
        toast(getString(R.string.hidden_done, app.label))
    }

    /** Puts the app back in every list, in its old place in Favorites. */
    fun unhide(app: App) {
        val next = Favorites.neighbor(model.hiddenApps.map { it.packageName }, app.packageName)
        model.setHidden(app.packageName, false)
        if (!showHidden) return focus.aim("find:${app.packageName}")
        focus.aim(next?.let { "hid:$it" } ?: NO_HIDDEN)
    }

    fun openHidden() {
        show(Section.SETTINGS)
        showHidden = true
        focus.aim(firstKey(this))
    }

    private fun closeHidden() {
        showHidden = false
        focus.aim("row:$HIDDEN_ROW")
    }

    fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    companion object {
        const val FROM_HOME = "fromHome"
        @Volatile var inFront = false
            private set
    }
}
