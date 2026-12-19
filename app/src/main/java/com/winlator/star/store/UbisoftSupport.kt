package com.winlator.star.store

import java.io.File

/** Store-port shim: Ubisoft launcher chaining (Bannerlator's UbisoftSupport pulls install scripts). */
object UbisoftSupport {
    const val CHAIN_VALUE = "ubisoft"

    @JvmStatic
    fun hasLauncherFiles(dir: File?): Boolean {
        if (dir == null) return false
        return File(dir, "UbisoftGameLauncher").exists() || File(dir, "UbisoftConnect").exists()
    }
}
