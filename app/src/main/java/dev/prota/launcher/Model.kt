package dev.prota.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.UserManager
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class App(
    val label: String, val packageName: String, val intent: Intent,
    val banner: ImageBitmap?, val icon: ImageBitmap?, val removable: Boolean,
)

/** [connected] is what the TV itself reports, or null when it reports nothing. Never a guess. */
class Input(val id: String, val number: Int, val name: String?, val connected: Boolean?) {
    companion object {
        /**
         * This TV sets the state from the HDMI plug event: CONNECTED when something is plugged in, CONNECTED_STANDBY when
         * not. The raw cable status it also has says "disconnected" for every port. Whether a picture arrives is only
         * known after switching to the input.
         */
        fun connected(state: Int?): Boolean? = when (state) {
            TvInputManager.INPUT_STATE_CONNECTED -> true
            TvInputManager.INPUT_STATE_CONNECTED_STANDBY, TvInputManager.INPUT_STATE_DISCONNECTED -> false
            else -> null
        }
    }
}

enum class Link { WIFI, ETHERNET, NO_INTERNET, OFFLINE }

/** What the screens show. Loaded off the main thread, kept for the life of the process. */
class Model(private val context: Context) {
    var installed by mutableStateOf<List<App>>(emptyList())
        private set
    private var hidden by mutableStateOf<Set<String>>(emptySet())
    /** Every list starts from here, so a hidden app appears in none of them. Only the search also finds hidden apps. */
    val apps by derivedStateOf { installed.filter { it.packageName !in hidden } }
    val hiddenApps by derivedStateOf { installed.filter { it.packageName in hidden } }
    var favorites by mutableStateOf<List<String>>(emptyList())
        private set
    private var recents by mutableStateOf<List<String>>(emptyList())
    var inputs by mutableStateOf<List<Input>>(emptyList())
        private set
    var link by mutableStateOf(Link.OFFLINE)
        private set

    private val neverListed = setOf(context.packageName, "dev.prota.launcherprobe")
    private val prefs = context.getSharedPreferences("home", Context.MODE_PRIVATE)

    val homeApps get() = find(favorites)
    val recentApps get() = find(recents - Links.STORE).take(Favorites.RECENTS)
    private fun find(names: List<String>) = names.mapNotNull { name -> apps.find { it.packageName == name } }

    suspend fun loadApps() {
        val loaded = withContext(Dispatchers.IO) { readApps() }
        val saved = read("favorites")
        recents = read("recents") ?: emptyList()
        hidden = read("hidden").orEmpty().toSet() - Links.STORE
        // Saved apps that are missing right now stay in the list: an app being updated comes back.
        favorites = saved ?: Favorites.defaults(loaded.map { it.packageName })
        installed = loaded
    }

    fun isHidden(app: App) = app.packageName in hidden

    /** Hidden here only. The app itself stays installed, enabled and unchanged. */
    fun setHidden(app: String, hide: Boolean) {
        if (app == Links.STORE) return
        hidden = if (hide) hidden + app else hidden - app
        write("hidden", hidden.toList())
    }

    fun save(list: List<String>) {
        favorites = list
        write("favorites", list)
    }

    /** Only apps opened from this launcher: reading the TV's own history would need a special permission. */
    fun opened(app: String) {
        if (app == Links.STORE) return
        recents = Favorites.opened(recents, app)
        write("recents", recents)
    }

    private fun read(name: String) = prefs.getString(name, null)?.split(',')?.filter(String::isNotEmpty)
    private fun write(name: String, list: List<String>) = prefs.edit().putString(name, list.joinToString(",")).apply()

    private fun readApps(): List<App> {
        val pm = context.packageManager
        val locked = context.getSystemService(UserManager::class.java).hasUserRestriction(UserManager.DISALLOW_UNINSTALL_APPS)
        return listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER).flatMap { category ->
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0).map { it to category }
        }.distinctBy { it.first.activityInfo.packageName }
            .filter { it.first.activityInfo.packageName !in neverListed }
            .map { (found, category) ->
                val info = found.activityInfo
                val banner = info.loadBanner(pm) ?: info.applicationInfo.loadBanner(pm)
                val store = info.packageName == Links.STORE
                App(
                    if (store) context.getString(R.string.store) else found.loadLabel(pm).toString(), info.packageName,
                    Intent(Intent.ACTION_MAIN).addCategory(category).setClassName(info.packageName, info.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
                    banner?.bitmap(288, 162), if (banner == null) found.loadIcon(pm).bitmap(80, 80) else null,
                    !store && !locked && info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0, // Preinstalled apps cannot be uninstalled.
                )
            }.sortedWith(compareBy({ it.packageName != Links.STORE }, { it.label.lowercase() }))
    }

    private fun Drawable.bitmap(width: Int, height: Int) =
        toBitmap(width, height).asImageBitmap().apply { prepareToDraw() }

    fun loadInputs() {
        val manager = context.getSystemService(TvInputManager::class.java) ?: return
        inputs = manager.tvInputList
            .filter { it.isPassthroughInput && it.type == TvInputInfo.TYPE_HDMI && it.parentId == null }
            .sortedBy { it.id }
            .mapIndexed { i, input ->
                // Players, tuners and recorders that announce themselves over HDMI-CEC appear as an input below their port.
                val device = manager.tvInputList.firstOrNull { it.parentId == input.id }?.loadLabel(context)
                Input(
                    input.id, i + 1, (input.loadCustomLabel(context) ?: device)?.toString()?.takeIf(String::isNotBlank),
                    Input.connected(runCatching { manager.getInputState(input.id) }.getOrNull()),
                )
            }
    }

    /** Plugging something in or out, and HDMI-CEC devices that announce themselves. */
    private val inputCallback = object : TvInputManager.TvInputCallback() {
        override fun onInputStateChanged(inputId: String, state: Int) = loadInputs()
        override fun onInputAdded(inputId: String) = loadInputs()
        override fun onInputRemoved(inputId: String) = loadInputs()
        override fun onInputUpdated(inputId: String) = loadInputs()
        override fun onTvInputInfoUpdated(inputInfo: TvInputInfo) = loadInputs()
    }

    fun watchInputs(handler: android.os.Handler) {
        context.getSystemService(TvInputManager::class.java)?.registerCallback(inputCallback, handler)
        loadInputs()
    }

    fun stopInputs() { context.getSystemService(TvInputManager::class.java)?.unregisterCallback(inputCallback) }

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { link = describe(caps) }
        override fun onLost(network: Network) { link = Link.OFFLINE }
    }

    fun watchNetwork(handler: android.os.Handler) {
        link = connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.let(::describe) ?: Link.OFFLINE
        connectivity.registerDefaultNetworkCallback(networkCallback, handler)
    }

    fun stopNetwork() = connectivity.unregisterNetworkCallback(networkCallback)

    private fun describe(caps: NetworkCapabilities) = when {
        !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> Link.NO_INTERNET
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Link.ETHERNET
        else -> Link.WIFI
    }
}
