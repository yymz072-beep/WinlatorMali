package com.winlator.star.components

/**
 * Store-port shim: Bannerlator's SteamRedists component installer lives in star.components and
 * pulls the whole component catalog. SteamSharedDepots only needs the well-known "shared app" id
 * (Steamworks Common Redistributables), so that constant is all this provides.
 */
object SteamRedists {
    const val SHARED_APP: String = "228980"
}
