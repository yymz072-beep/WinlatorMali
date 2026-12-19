package com.winlator.star.store

import android.util.Log
import java.io.File

/**
 * Store-port shim.
 *
 * Bannerlator's SteamAppManifest is a full ACF writer/reader tied to the installer/updater stack.
 * The store-port only needs two read-only facts: an appmanifest's appid + installdir, and the folder
 * name a fresh install should use. Parsing those two keys out of Valve's KeyValues text is enough.
 */
object SteamAppManifest {

    private const val TAG = "BH_STEAM_ACF"

    data class AcfInfo(val appId: Int, val installDir: String)

    private val RE_APPID = Regex("\"appid\"\\s+\"(\\d+)\"")
    private val RE_INSTALLDIR = Regex("\"installdir\"\\s+\"([^\"]*)\"")

    @JvmStatic
    fun readInfo(file: File?): AcfInfo? {
        if (file == null || !file.isFile) return null
        return try {
            val text = file.readText(Charsets.UTF_8)
            val appId = RE_APPID.find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val dir = RE_INSTALLDIR.find(text)?.groupValues?.get(1).orEmpty()
            AcfInfo(appId, dir)
        } catch (t: Throwable) {
            Log.w(TAG, "readInfo(${file.name}) failed: ${t.message}")
            null
        }
    }

    /** Folder name for a fresh install: the manifest's installdir when present, else [safeName]. */
    @JvmStatic
    fun installFolderName(steamapps: File?, appId: Int, safeName: String): String {
        val f = File(steamapps, "appmanifest_$appId.acf")
        val dir = readInfo(f)?.installDir.orEmpty()
        return dir.takeIf { it.isNotBlank() } ?: safeName
    }
}
