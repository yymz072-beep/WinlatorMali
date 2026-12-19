package com.winlator.star.store

/**
 * Store-port shim.
 *
 * Bannerlator's SteamGameLanguage maps each app to a Steam language token and computes the depot
 * list to fetch for that language; it sits on top of SteamDatabase language rows this port doesn't
 * have. SteamLite staging only needs a language token and a depot CSV, so English + the saved CSV
 * (or none) keeps the launch valid without pulling that bookkeeping.
 */
object SteamGameLanguage {

    @JvmStatic
    fun clearInstalled(appId: Int) {}

    @JvmStatic
    fun forSteamClient(appId: Int): String = "english"

    @JvmStatic
    fun depotsForLaunch(appId: Int, installDir: String?, savedCsv: String?): String = savedCsv ?: ""
}
