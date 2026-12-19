package com.winlator.star.store

/**
 * Store-port shim for Bannerlator's StoreLang.
 *
 * The library query calls steamName(name_localized_json, english_name). Bannerlator resolves the
 * user's language out of the localized JSON; this port picks Simplified/Traditional Chinese when the
 * JSON has it and otherwise falls back to the English name — returning an empty string here was
 * what made every card show "App <id>".
 */
object StoreLang {

    @JvmStatic
    fun steamName(localizedJson: String?, english: String?): String {
        val fallback = english?.trim().orEmpty()
        val raw = localizedJson?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            try {
                val o = org.json.JSONObject(raw)
                for (k in arrayOf("schinese", "chinese-simplified", "zh-cn", "tchinese", "english")) {
                    val v = o.optString(k, "").trim()
                    if (v.isNotEmpty()) return v
                }
            } catch (_: Throwable) {
                // not JSON or empty object — fall through to the English name
            }
        }
        return if (fallback.isNotEmpty()) fallback else raw
    }
}
