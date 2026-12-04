package id.gagah.gocargrabmonitor

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import java.text.NumberFormat
import java.util.Locale

class OfferAccessibilityService : AccessibilityService() {
    private var overlay: LinearLayout? = null
    private lateinit var wm: WindowManager
    private val muted = Color.rgb(195, 208, 222)
    private val white = Color.rgb(255, 255, 255)
    private val green = Color.rgb(76, 235, 170)
    private val red = Color.rgb(255, 119, 132)
    private val gold = Color.rgb(255, 211, 133)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        // Intentionally do not show an idle card. The overlay appears only for a valid offer.
    }

    private fun rounded(color: Int, radius: Int, stroke: Int = Color.TRANSPARENT) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            includeFontPadding = false
        }

    private fun hideOverlay() {
        try { overlay?.let { wm.removeView(it) } } catch (_: Exception) { }
        overlay = null
    }

    private fun showOffer(source: String, fare: Long, tripKm: Double) {
        if (!::wm.isInitialized || !android.provider.Settings.canDrawOverlays(this)) return
        val perKm = fare / tripKm
        val good = perKm >= 4000.0
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(19), dp(17), dp(19), dp(17))
            // Semi-transparent glass-like navy with a subtle bright edge.
            background = rounded(Color.argb(218, 13, 25, 43), 22, Color.argb(145, 160, 190, 220))
            elevation = dp(18).toFloat()
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(label("SR JOSS  •  ORDER MONITOR", 11f, muted, true),
            LinearLayout.LayoutParams(0, dp(24), 1f))
        header.addView(label(source, 11f, gold, true).apply {
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = rounded(Color.argb(170, 255, 255, 255), 30)
        })

        card.addView(header)
        card.addView(label("TARIF BERSIH / KM", 11f, muted, true).apply {
            letterSpacing = 0.08f
            setPadding(0, dp(13), 0, dp(5))
        })
        card.addView(label("Rp" + NumberFormat.getNumberInstance(Locale("in", "ID")).format(perKm.toLong()),
            36f, white, true))
        card.addView(label(if (good) "●  BAGUS" else "●  JELEK", 15f, if (good) green else red, true).apply {
            setPadding(0, dp(7), 0, dp(12))
        })

        val divider = label("", 1f, muted).apply { setBackgroundColor(Color.argb(100, 220, 235, 255)) }
        card.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))

        val details = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, 0)
        }
        val fareCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fareCol.addView(label("ARGO BERSIH", 10f, muted, true))
        fareCol.addView(label("Rp" + NumberFormat.getNumberInstance(Locale("in", "ID")).format(fare),
            16f, white, true).apply { setPadding(0, dp(5), 0, 0) })
        val distCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        distCol.addView(label("JARAK PENUMPANG", 10f, muted, true))
        distCol.addView(label(String.format(Locale.US, "%.2f km", tripKm),
            16f, white, true).apply { setPadding(0, dp(5), 0, 0) })
        details.addView(fareCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        details.addView(distCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(details)

        val params = WindowManager.LayoutParams(
            dp(340), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = dp(10); y = dp(150) }

        hideOverlay()
        try {
            wm.addView(card, params)
            overlay = card
        } catch (_: Exception) { overlay = null }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!getSharedPreferences("privacy_consent", MODE_PRIVATE)
                .getBoolean("accessibility_disclosure_accepted", false)) {
            hideOverlay()
            return
        }
        val pkg = event?.packageName?.toString()
        if (pkg !in setOf("com.grabtaxi.driver2", "com.gojek.partner")) return

        val parts = mutableListOf<String>()
        event?.text?.forEach { it?.toString()?.takeIf(String::isNotBlank)?.let(parts::add) }
        collectText(rootInActiveWindow, parts)
        val all = parts.distinct().joinToString(" ").replace("\\n", " ")
        val normalized = all.lowercase(Locale.ROOT)

        // A completed/accepted trip is not an offer. Hide immediately, especially on
        // Grab's active navigation screen ("Pick up Passenger", "Sudah sampai", fare details).
        val activeTrip = listOf(
            "pick up passenger", "sudah sampai", "fare includes pickup journey",
            "drop off passenger", "selesaikan perjalanan", "mulai perjalanan"
        ).any { normalized.contains(it) }
        if (activeTrip) {
            hideOverlay()
            return
        }

        // Grab's offer card lists pickup distance first and passenger route distance
        // second (e.g. 0.81 km, then 3.09 km). Use the final km value, never the pickup leg.
        val grabOffer = pkg == "com.grabtaxi.driver2" &&
            (normalized.contains("orderan turbo") || normalized.contains("lanjutkan") ||
             (normalized.contains("batalkan") && normalized.contains("total") && normalized.contains("mnt")))
        val fareMatch = Regex("""(?:rp\\s*|idr\\s*)([0-9][0-9.,]*)""", RegexOption.IGNORE_CASE)
            .find(all)
        val fare = fareMatch?.groupValues?.get(1)
            ?.filter { it.isDigit() }?.toLongOrNull()

        val kmMatches = Regex("""([0-9]+(?:[.,][0-9]+)?)\\s*km""", RegexOption.IGNORE_CASE)
            .findAll(all).mapNotNull { it.groupValues[1].replace(",", ".").toDoubleOrNull() }
            .filter { it > 0.0 }.toList()

        val legacyGoCarTrip = Regex(
            """([0-9]+(?:[.,][0-9]+)?)\\s*km\\s*dari\\s+lokasi\\s+jemput""",
            RegexOption.IGNORE_CASE
        ).find(all)?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        val tripKm = when {
            pkg == "com.grabtaxi.driver2" -> if (grabOffer && kmMatches.size >= 2) kmMatches.last() else null
            else -> legacyGoCarTrip ?: kmMatches.lastOrNull()
        }

        // GoCar offers are accepted only when fare and passenger distance are both
        // present; a balance-only screen or unrelated numeric screen is ignored.
        val validOffer = fare != null && fare > 0 && tripKm != null && tripKm > 0.0 &&
            (pkg != "com.grabtaxi.driver2" || grabOffer)

        if (validOffer) {
            showOffer(if (pkg == "com.grabtaxi.driver2") "GRAB" else "GOCAR", fare!!, tripKm!!)
        } else {
            hideOverlay()
        }
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
        for (i in 0 until node.childCount) collectText(node.getChild(i), out)
    }

    override fun onInterrupt() { hideOverlay() }

    override fun onDestroy() {
        hideOverlay()
        super.onDestroy()
    }
}
