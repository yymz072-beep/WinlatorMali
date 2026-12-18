package com.winlator.star.store

/**
 * Store-port shim.
 *
 * Bannerlator's StoreLang localises store titles through its Lab language pack (ui.simple.LabLang),
 * which this port doesn't carry. Games keep their store name; the call sites in SteamDatabase only
 * need a String back.
 */
object StoreLang {

    @JvmStatic
    fun steamName(name: String?, fallback: String?): String = name ?: fallback ?: ""
}
