package com.winlator.star.store

import android.content.Context
import java.io.File

/**
 * Store-port shim.
 *
 * Bannerlator's SteamSharedDepots records source apps (Half-Life for Counter-Strike etc.) as
 * installed in the real client's library so Steam accepts the launch. That needs the ported
 * SteamAppManifest / BlDepotInstaller / SteamGameUpdater stack, which this port doesn't carry yet,
 * so staging is a no-op: games that depend on shared depots may still get "Update Required" from
 * the real client. Single-app games are unaffected.
 */
object SteamSharedDepots {

    @JvmStatic
    fun stageSourceApps(
        context: Context?,
        appId: Int,
        installDir: String?,
        steamapps: File,
        gameFolder: String,
        ownerSteamId: Long,
        language: String,
    ): List<String> = emptyList()

    /** Store-port shim: nothing is recalled for shared sources, so the manifest CSV passes through. */
    @JvmStatic
    fun withInstalled(context: Context?, appId: Int, installDir: String?, csv: String?): String = csv.orEmpty()
}
