package com.winlator.star.store

/**
 * Store-port shim for the per-game language bookkeeping Bannerlator keeps (SteamGameLanguage),
 * which the port doesn't track. Only the uninstall hook is called from SteamDatabase.
 */
object SteamGameLanguage {

    @JvmStatic
    fun clearInstalled(appId: Int) {}
}
