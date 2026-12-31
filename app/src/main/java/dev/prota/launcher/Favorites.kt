package dev.prota.launcher

import java.text.Normalizer

/** The Favorites and Recents rows as ordered lists of package names, and app search. Pure functions. */
object Favorites {
    const val MAX = 10
    /** Recents shows this many. A few more are remembered, so the row stays full when one is hidden or uninstalled. */
    const val RECENTS = 5
    private const val FIRST = 5

    /** First start: the apps with their own remote button, then whatever else is installed. */
    private val preferred = listOf(
        "com.google.android.youtube.tv", "com.netflix.ninja", "com.disney.disneyplus",
        "com.amazon.amazonvideo.livingroom", "com.apple.atve.androidtv.appletv",
    )

    fun defaults(installed: List<String>) = (preferred.filter(installed::contains) + installed).distinct().take(FIRST)

    fun opened(recents: List<String>, app: String) = (listOf(app) + recents).distinct().take(MAX)

    fun toggle(list: List<String>, app: String) = when {
        app in list -> list - app
        list.size < MAX -> list + app
        else -> list
    }

    /** Ignores case and accents. Visible apps come first, and in each group the names that start with the text. */
    fun search(query: String, apps: List<App>, hidden: (App) -> Boolean = { false }): List<App> {
        val text = plain(query.trim())
        if (text.isEmpty()) return emptyList()
        return apps.filter { text in plain(it.label) }.sortedWith(compareBy({ hidden(it) }, { !plain(it.label).startsWith(text) }))
    }

    fun matches(query: String, text: String) = plain(query.trim()) in plain(text)

    private fun plain(text: String) =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}"), "")

    /** Where the focus goes when an app leaves its row: the next app, or the one before at the end. */
    fun neighbor(list: List<String>, app: String): String? {
        val at = list.indexOf(app)
        return if (at < 0) null else list.getOrNull(at + 1) ?: list.getOrNull(at - 1)
    }

    /** Steps over saved favorites that are not [shown], such as hidden apps. */
    fun move(list: List<String>, app: String, by: Int, shown: Collection<String> = list): List<String> {
        val from = list.indexOf(app)
        var to = from + by
        while (to in list.indices && list[to] !in shown) to += by
        if (from < 0 || to !in list.indices) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }
}
