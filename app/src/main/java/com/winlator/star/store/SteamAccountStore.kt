package com.winlator.star.store

/**
 * Store-port shim.
 *
 * Bannerlator's SteamAccountStore is tied to its SteamLite session manager, self-profile cache and
 * launch-ownership sidecars — none of which exist in this port. SteamDatabase (superset) only calls
 * the two "forget this app" hooks from its uninstall path, so those are all this needs to provide.
 */
object SteamAccountStore {

    @JvmStatic
    fun clearInstaller(appId: Int) {}

    @JvmStatic
    fun clearUnowned(appId: Int) {}
}
