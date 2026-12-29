package dev.prota.launcher

import android.app.Activity
import android.os.Bundle

/** Invisible, closes at once. See HomeService.nudgeAfterBoot. */
class BootNudgeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.post(::finish)
    }
}
