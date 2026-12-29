package dev.prota.launcher

/**
 * Decides when Google TV's home screen should give way to this launcher. Pure logic, no Android calls.
 *
 * Adapted from HomeKeyService in cleanyourtv (MIT, see THIRD_PARTY.md).
 */
class HomeGuard(private val ownPackage: String) {
    enum class Action { NONE, OPEN_SOON, CANCEL }

    private var keepUntil = 0L

    /** Set by any other screen; a second look after a redirect is then pointless. */
    var movedOn = false
        private set

    /** Google's home was the last full screen seen. */
    private var stockInFront = false

    /** @param isActivity true for a full screen, false for a dialog or panel. */
    fun onWindow(packageName: String, className: String, now: Long, isActivity: () -> Boolean): Action = when {
        packageName == STOCK && className in STOCK_HOME -> {
            stockInFront = true
            if (now < keepUntil) {
                // Google reports this screen two or three times while it settles; keep the whole burst.
                keepUntil = minOf(keepUntil, now + BURST_MS)
                movedOn = true
                Action.CANCEL
            } else Action.OPEN_SOON
        }

        // Google's launcher passes through this screen each time the TV powers on, right before its home.
        packageName == STOCK && className.startsWith(STOCK_POWER_ON) -> Action.NONE

        // Assistant shows its results on Google's home screen, reached through its own window or a link inside
        // Google's launcher. That home screen was asked for, so it stays.
        packageName == ASSISTANT ||
            (packageName == STOCK && !className.contains(".dashboard.") && isActivity()) -> {
            keepUntil = now + KEEP_MS
            movedOn = true
            Action.CANCEL
        }

        packageName == ownPackage || packageName == STOCK -> {
            if (packageName == ownPackage && isActivity()) stockInFront = false
            Action.NONE
        }

        else -> {
            movedOn = true
            if (isActivity()) {
                stockInFront = false
                Action.CANCEL
            } else Action.NONE
        }
    }

    /** Home was used. With Google's home already in front no window opens, so nothing else would report it. */
    fun onHomeUsed(): Boolean {
        if (stockInFront) keepUntil = 0
        return stockInFront
    }

    fun onRedirect() { movedOn = false }

    /** The owner chose "Open Google TV". */
    fun keepStock(now: Long) { keepUntil = now + KEEP_MS }

    companion object {
        const val STOCK = "com.google.android.apps.tv.launcherx"
        const val ASSISTANT = "com.google.android.katniss"
        val STOCK_HOME = setOf("$STOCK.home.HomeActivity", "$STOCK.home.VanillaModeHomeActivity")

        const val STOCK_POWER_ON = "$STOCK.coreservices.bootmode."

        const val KEEP_MS = 5_000L
        const val BURST_MS = 1_500L
        /** Assistant can show Google's home a moment before the app it opens, so do not cover that app. */
        const val OPEN_DELAY_MS = 150L
        /** The launcher reports its window while Android still fades it in over Google's home; wait for the end. */
        const val UNCOVER_MS = 300L
        /** Google's launcher sometimes restarts its home screen just after the redirect. */
        const val RECHECK_MS = 1_200L
        const val RECHECKS = 2
        const val BOOT_WINDOW_MS = 3 * 60_000L
    }
}
