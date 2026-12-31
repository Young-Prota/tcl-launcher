package dev.prota.launcher

import android.content.Intent
import dev.prota.launcher.HomeGuard.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val home = HomeGuard.STOCK + ".home.HomeActivity"
    private fun guard() = HomeGuard("dev.prota.launcher")
    private fun HomeGuard.see(pkg: String, cls: String, at: Long, activity: Boolean = true) = onWindow(pkg, cls, at) { activity }

    @Test fun `Google home gives way`() = assertEquals(Action.OPEN_SOON, guard().see(HomeGuard.STOCK, home, 10_000))

    @Test fun `Assistant results stay, a later Home press does not`() {
        val g = guard()
        assertEquals(Action.CANCEL, g.see(HomeGuard.ASSISTANT, "any", 10_000, activity = false))
        assertEquals(Action.CANCEL, g.see(HomeGuard.STOCK, home, 11_000))
        assertEquals(Action.CANCEL, g.see(HomeGuard.STOCK, home, 11_400))
        assertEquals(Action.OPEN_SOON, g.see(HomeGuard.STOCK, home, 20_000))
    }

    @Test fun `an app that opens cancels the redirect, a panel does not`() {
        val g = guard()
        assertEquals(Action.OPEN_SOON, g.see(HomeGuard.STOCK, home, 10_000))
        g.onRedirect()
        assertEquals(Action.NONE, g.see("com.android.tv.settings", "android.widget.FrameLayout", 10_050, activity = false))
        assertEquals(Action.CANCEL, g.see("com.netflix.ninja", "Main", 10_100))
        assertTrue(g.movedOn)
    }

    @Test fun `Google home gives way after the TV powers on`() {
        val g = guard()
        assertEquals(Action.NONE, g.see(HomeGuard.STOCK, HomeGuard.STOCK + ".coreservices.bootmode.DispatchActivity", 10_000))
        assertEquals(Action.OPEN_SOON, g.see(HomeGuard.STOCK, home, 11_600))
    }

    @Test fun `Home leaves Google home when it is already in front`() {
        val g = guard()
        assertFalse(g.onHomeUsed())
        g.keepStock(10_000)
        assertEquals(Action.CANCEL, g.see(HomeGuard.STOCK, home, 10_300))
        assertTrue(g.onHomeUsed())
        assertEquals(Action.OPEN_SOON, g.see(HomeGuard.STOCK, home, 10_500))
        g.see("com.netflix.ninja", "Main", 11_000)
        assertFalse(g.onHomeUsed())
    }

    @Test fun `quick settings panel does not hold Google home`() {
        val g = guard()
        g.see(HomeGuard.STOCK, HomeGuard.STOCK + ".dashboard.DashboardHandler", 10_000)
        assertEquals(Action.OPEN_SOON, g.see(HomeGuard.STOCK, home, 10_500))
    }

    @Test fun `own window is ignored`() {
        val g = guard()
        assertEquals(Action.NONE, g.see("dev.prota.launcher", "MainActivity", 10_000))
        assertFalse(g.movedOn)
    }

    @Test fun `Google TV opened on purpose stays`() {
        val g = guard()
        g.keepStock(10_000)
        assertEquals(Action.CANCEL, g.see(HomeGuard.STOCK, home, 10_300))
    }

    @Test fun `wallpaper changes at each boundary and runs past midnight`() {
        val starts = intArrayOf(5, 9, 17, 19)
        assertEquals(listOf(3, 3, 0, 0, 1, 1, 2, 2, 3, 3), listOf(0, 4, 5, 8, 9, 16, 17, 18, 19, 23).map { wallpaperIndex(it, starts) })
    }

    @Test fun `search ignores accents and puts prefixes first`() {
        val apps = listOf("Mi música", "Música", "Netflix").map { App(it, it, Intent(), null, null, false) }
        assertEquals(listOf("Música", "Mi música"), Favorites.search("MUSI", apps).map { it.label })
        assertEquals(emptyList<App>(), Favorites.search(" ", apps))
    }

    @Test fun `search puts visible apps before hidden ones and keeps the ranking in each group`() {
        val apps = listOf("A tele", "B tele", "Tele A", "Tele B").map { App(it, it, Intent(), null, null, false) }
        val hidden = setOf("A tele", "Tele A")
        assertEquals(listOf("Tele B", "B tele", "Tele A", "A tele"), Favorites.search("tele", apps) { it.label in hidden }.map { it.label })
    }

    @Test fun `inputs only count as connected when the TV says so`() {
        // 0 connected, 1 standby (this TV's unplugged), 2 disconnected.
        assertEquals(listOf(true, false, false, null, null), listOf(0, 1, 2, 9, null).map { Input.connected(it) })
    }

    @Test fun `favorites`() {
        assertEquals(listOf("com.netflix.ninja", "a", "b"), Favorites.defaults(listOf("a", "b", "com.netflix.ninja")))
        val full = List(Favorites.MAX) { "$it" }
        assertEquals(full, Favorites.toggle(full, "new"))
        assertEquals(listOf("b", "a", "c"), Favorites.opened(listOf("a", "b", "c"), "b"))
        val five = listOf("1", "2", "3", "4", "5")
        assertEquals(listOf("2", "3", "4", "5"), Favorites.toggle(five, "1"))
        assertEquals(listOf("2", "1", "3", "4", "5"), Favorites.move(five, "1", 1))
        assertEquals(five, Favorites.move(five, "1", -1))
        assertEquals(listOf("2", "3", "1", "4", "5"), Favorites.move(five, "1", 1, five - "2"))
        assertEquals(five, Favorites.move(five, "4", 1, five - "5"))
        assertEquals(listOf("2", "4", null), listOf("1", "5", "9").map { Favorites.neighbor(five, it) })
    }
}
