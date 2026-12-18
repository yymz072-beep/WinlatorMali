package com.winlator.star.store

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.winlator.cmod.container.Container
import com.winlator.cmod.container.Shortcut
import com.winlator.star.ui.XServerDialogState

/**
 * Store-port wiring for in-game Steam achievements.
 *
 * AchievementWatcher diffs the Goldberg/GSE `achievements.json` and pushes unlocks into
 * XServerDialogState; this class starts that watcher for a genuine Steam shortcut and renders the
 * queued pills as a simple additive overlay (no Compose host needed inside the game activity).
 */
object StarAchievementHook {

    private const val TAG = "BH_STEAM_ACHV"
    private const val PILL_MS = 4500L

    private var watcher: AchievementWatcher? = null
    private var overlay: LinearLayout? = null
    private var handler: Handler? = null
    private var shown = HashSet<Long>()
    private var startedAppId = -1

    private val poll = object : Runnable {
        override fun run() {
            try {
                val host = overlay ?: return
                val pills = XServerDialogState.achievementPills.value
                val ids = pills.map { it.id }.toSet()
                // Drop views whose pill has already been retired.
                for (id in HashSet(shown)) {
                    if (id !in ids) {
                        shown.remove(id)
                        val v = host.findViewWithTag<View>(id)
                        if (v != null) host.removeView(v)
                    }
                }
                // Add views for new pills.
                for (pill in pills) {
                    if (pill.id in shown) continue
                    shown.add(pill.id)
                    host.addView(makePill(host, pill))
                    handler?.postDelayed({ XServerDialogState.removeAchievementPill(pill.id) }, PILL_MS)
                }
            } catch (t: Throwable) {
                android.util.Log.w(TAG, "pill poll failed", t)
            } finally {
                handler?.postDelayed(this, 400L)
            }
        }
    }

    private fun makePill(host: LinearLayout, pill: XServerDialogState.AchievementPill): View {
        val card = LinearLayout(host.context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#E61B2838"))
                setStroke(dp(1), Color.parseColor("#66C0F4"))
            }
            tag = pill.id
        }
        card.addView(TextView(host.context).apply {
            text = "成就解锁"
            setTextColor(Color.parseColor("#E5A50A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            letterSpacing = 0.06f
        })
        card.addView(TextView(host.context).apply {
            text = pill.name
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        if (!pill.description.isNullOrEmpty()) {
            card.addView(TextView(host.context).apply {
                text = pill.description
                setTextColor(Color.parseColor("#B8C4D0"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            })
        }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        lp.topMargin = dp(6)
        card.layoutParams = lp
        return card
    }

    private fun dp(v: Int): Int =
        (v * (overlay?.resources?.displayMetrics?.density ?: 1f)).toInt()

    /** Adds the pill strip to the game activity's window (no SYSTEM_ALERT_WINDOW needed). */
    @JvmStatic
    fun attach(activity: Activity) {
        try {
            if (overlay != null) return
            val strip = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                setPadding(dp(16), dp(48), dp(16), dp(16))
            }
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END,
            )
            activity.addContentView(strip, lp)
            overlay = strip
            handler = Handler(Looper.getMainLooper()).also { it.postDelayed(poll, 600L) }
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "overlay attach failed", t)
        }
    }

    /** Arms the watcher when the launched shortcut belongs to Steam and we know its app id. */
    @JvmStatic
    fun start(activity: Activity, shortcut: Shortcut?, container: Container?) {
        try {
            stopWatcherOnly()
            if (shortcut == null || container == null) return
            val appId = appIdOf(shortcut)
            if (appId <= 0) return
            val root = container.rootDir ?: return
            val w = AchievementWatcher()
            w.start(activity.applicationContext, appId, root)
            watcher = w
            startedAppId = appId
            android.util.Log.i(TAG, "watcher armed for appId=$appId root=$root")
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "watcher start failed", t)
        }
    }

    private fun appIdOf(shortcut: Shortcut): Int {
        val extra = runCatching { shortcut.getExtra("steam_appid", "") }.getOrNull()
        extra?.trim()?.toIntOrNull()?.let { return it }
        val name = runCatching { shortcut.name }.getOrNull()
        return name?.trim()?.toIntOrNull() ?: -1
    }

    private fun stopWatcherOnly() {
        try {
            watcher?.stop()
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "watcher stop failed", t)
        }
        watcher = null
        startedAppId = -1
    }

    @JvmStatic
    fun stop() {
        stopWatcherOnly()
        try {
            handler?.removeCallbacksAndMessages(null)
        } catch (_: Throwable) {
        }
        handler = null
        val host = overlay
        overlay = null
        shown.clear()
        if (host != null) {
            try {
                (host.parent as? android.view.ViewGroup)?.removeView(host)
            } catch (_: Throwable) {
            }
        }
    }
}
