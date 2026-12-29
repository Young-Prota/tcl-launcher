package dev.prota.launcher

import android.content.Intent
import android.media.tv.TvContract
import android.net.Uri
import android.provider.Settings

/** Every screen of the TV that the launcher opens. */
object Links {
    val allSettings get() = Intent(Settings.ACTION_SETTINGS)
    val picture get() = Intent(Settings.ACTION_DISPLAY_SETTINGS)
    val sound get() = Intent(Settings.ACTION_SOUND_SETTINGS)
    val manageApps get() = Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
    val accessibility get() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    val wifi get() = Intent(Settings.ACTION_WIFI_SETTINGS)
    val bluetooth get() = Intent("com.google.android.intent.action.CONNECT_INPUT")
    val moreInputs get() = Intent("com.android.tv.action.VIEW_INPUTS").setPackage("com.tcl.suspension")
    val googleTv get() = Intent().setClassName(HomeGuard.STOCK, HomeGuard.STOCK + ".home.HomeActivity")

    const val STORE = "com.android.vending"
    fun storeSearch(query: String): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.Builder().scheme("market").authority("search").appendQueryParameter("q", query).appendQueryParameter("c", "apps").build(),
    ).setPackage(STORE)

    fun appInfo(packageName: String) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri(packageName))

    /** The system always asks for confirmation. */
    fun uninstall(packageName: String) = Intent(Intent.ACTION_DELETE, uri(packageName))

    /** Type and package matter: without them the TV opens this link in TCL's browser. */
    fun input(id: String): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(TvContract.buildChannelUriForPassthroughInput(id), TvContract.Channels.CONTENT_ITEM_TYPE)
        .setPackage("com.tcl.tv")

    private fun uri(packageName: String) = Uri.fromParts("package", packageName, null)
}
