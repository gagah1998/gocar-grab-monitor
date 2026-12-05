package id.gagah.gocargrabmonitor

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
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
    private var statusDot: TextView? = null
    private var offerDismissed = false
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val screenText = StringBuilder()
    private var activePackage: String? = null
    private var pendingParse: Runnable? = null

    private val muted = Color.rgb(195, 208, 222)
    private val white = Color.WHITE
    private val green = Color.rgb(76, 235, 170)
    private val red = Color.rgb(255, 119, 132)
    private val gold = Color.rgb(255, 211, 133)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showStatusDot()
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

    // A tiny green dot means the accessibility service is connected and running.
    // Android removes this overlay automatically if the service is disabled.
    private fun showStatusDot() {
        if (!::wm.isInitialized || statusDot != null ||
            !android.provider.Settings.canDrawOverlays(this)) return
        val dot = TextView(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(44, 220, 130))
                setStroke(dp(2), Color.argb(220, 235, 255, 245))
            }
            elevation = dp(8).toFloat()
        }
        val params = WindowManager.LayoutParams(
            dp(17), dp(17),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(8); y = dp(190) }
        try {
            wm.addView(dot, params)
            statusDot = dot
        } catch (_: Exception) { statusDot = null }
    }

    private fun hideOverlay() {
        try { overlay?.let { if (::wm.isInitialized) wm.removeView(it) } } catch (_: Exception) { }
        overlay = null
    }

    private fun hideStatusDot() {
        try { statusDot?.let { if (::wm.isInitialized) wm.removeView(it) } } catch (_: Exception) { }
        statusDot = null
    }

    private fun showOffer(source: String, fare: Long, tripKm: Double) {
        if (!::wm.isInitialized || !android.provider.Settings.canDrawOverlays(this)) return
        val perKm = fare / tripKm
        val good = perKm >= 4000.0
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = rounded(Color.argb(218, 13, 25, 43), 24, Color.argb(155, 180, 210, 240))
            elevation = dp(20).toFloat()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(label("SR JOSS  •  ORDER MONITOR", 12f, muted, true),
            LinearLayout.LayoutParams(0, dp(26), 1f))
        header.addView(label(source, 12f, gold, true).apply {
            setPadding(dp(11), dp(7), dp(11), dp(7))
            background = rounded(Color.argb(175, 255, 255, 255), 30)
        })
        val closeButton = TextView(this).apply {
            text = "×"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(white)
            setPadding(dp(10), 0, dp(10), dp(2))
            setOnClickListener {
                offerDismissed = true
                hideOverlay()
            }
        }
        header.addView(closeButton, LinearLayout.LayoutParams(dp(42), dp(34)))
        card.addView(header)
        card.addView(label("TARIF BERSIH / KM", 12f, muted, true).apply {
            letterSpacing = 0.08f
            setPadding(0, dp(14), 0, dp(5))
        })
        card.addView(label("Rp" + NumberFormat.getNumberInstance(Locale("in", "ID")).format(perKm.toLong()),
            38f, white, true))
        card.addView(label(if (good) "●  BAGUS" else "●  JELEK", 16f, if (good) green else red, true).apply {
            setPadding(0, dp(8), 0, dp(13))
        })
        card.addView(LinearLayout(this).apply {
            setBackgroundColor(Color.argb(105, 220, 235, 255))
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))

        val details = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(13), 0, 0)
        }
        val fareCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fareCol.addView(label("ARGO BERSIH", 11f, muted, true))
        fareCol.addView(label("Rp" + NumberFormat.getNumberInstance(Locale("in", "ID")).format(fare),
            17f, white, true).apply { setPadding(0, dp(5), 0, 0) })
        val distCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        distCol.addView(label("JARAK PENUMPANG", 11f, muted, true))
        distCol.addView(label(String.format(Locale.US, "%.2f km", tripKm),
            17f, white, true).apply { setPadding(0, dp(5), 0, 0) })
        details.addView(fareCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        details.addView(distCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(details)

        val params = WindowManager.LayoutParams(
            dp(360), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = dp(8); y = dp(145) }
        hideOverlay()
        try {
            wm.addView(card, params)
            overlay = card
        } catch (_: Exception) { overlay = null }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!getSharedPreferences("privacy_consent", MODE_PRIVATE)
                .getBoolean("accessibility_disclosure_accepted", false)) {
            resetScreen()
            return
        }
        val pkg = event?.packageName?.toString() ?: return
        showStatusDot()
        if (pkg !in setOf("com.grabtaxi.driver2", "com.gojek.partner")) {
            if (activePackage != null) { resetScreen(); activePackage = null; offerDismissed = false }
            return
        }

        if (activePackage != pkg) {
            offerDismissed = false
            screenText.clear()
            activePackage = pkg
            hideOverlay()
        }

        val parts = mutableListOf<String>()
        event.text?.forEach { it?.toString()?.takeIf { s -> s.isNotBlank() }?.let(parts::add) }
        collectText(rootInActiveWindow, parts)
        val fresh = parts.distinct().joinToString(" ").replace("\\n", " ").trim()
        if (fresh.isNotBlank()) {
            // Keep text from adjacent accessibility events; fare and route labels may
            // arrive in separate events during animated offer-card updates.
            if (screenText.length > 6000) screenText.delete(0, screenText.length - 3000)
            screenText.append(' ').append(fresh)
        }

        val combined = screenText.toString()
        val normalized = combined.lowercase(Locale.ROOT)

        // Accepted/in-progress order screens can still show fare and navigation distance.
        // These state markers take priority over all fare/km matches.
        val activeTrip = listOf(
            "pick up passenger", "sudah sampai", "fare includes pickup journey",
            "drop off passenger", "selesaikan perjalanan", "mulai perjalanan",
            "ubah di titik jemput", "ubah titik jemput", "sudah di titik jemput",
            "sampai di titik jemput", "udah di titik jemput", "udah sampai di titik jemput", "jemput penumpang", "antar penumpang",
            "tiba di tujuan", "sampai tujuan", "selesaikan order", "menuju titik jemput",
            "ingatkan penumpang", "cek barang bawaan", "sebelum nanti turun"
        ).any { normalized.contains(it) }
        if (activeTrip) {
            resetScreen()
            activePackage = pkg
            return
        }

        pendingParse?.let(handler::removeCallbacks)
        val task = Runnable { parseAndRender(pkg, combined) }
        pendingParse = task
        handler.postDelayed(task, 300)
    }

    private fun parseAndRender(pkg: String, all: String) {
        val normalized = all.lowercase(Locale.ROOT)
        val grab = pkg == "com.grabtaxi.driver2"

        // Indonesian fares: Rp12.800, Rp12.800,00, or Rp 12.800.
        val fareRaw = Regex("""(?:rp\s*|idr\s*)([0-9][0-9.,]*)""", RegexOption.IGNORE_CASE)
            .find(all)?.groupValues?.get(1)
        val fare = fareRaw?.let { raw ->
            val cleaned = raw.replace(Regex("""[,\.]00$"""), "").filter { it.isDigit() }
            cleaned.toLongOrNull()
        }

        val kmValues = Regex("""([0-9]+(?:[.,][0-9]+)?)\s*km""", RegexOption.IGNORE_CASE)
            .findAll(all).mapNotNull { it.groupValues[1].replace(",", ".").toDoubleOrNull() }
            .filter { it > 0.0 }.toList()

        val grabOfferMarker = listOf("orderan turbo", "lanjutkan", "batalkan", "total", "mnt")
            .any { normalized.contains(it) }
        val grabTripKm = if (kmValues.size >= 2) kmValues.lastOrNull() else null

        val goCarLegacyDistance = Regex(
            """([0-9]+(?:[.,][0-9]+)?)\s*km\s*dari\s+lokasi\s+jemput""",
            RegexOption.IGNORE_CASE
        ).find(all)?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        val tripKm = if (grab) grabTripKm else goCarLegacyDistance ?: kmValues.lastOrNull()
        val valid = fare != null && fare > 0L && tripKm != null && tripKm > 0.0 &&
            (!grab || grabOfferMarker)

        if (valid && !offerDismissed) {
            showOffer(if (grab) "GRAB" else "GOCAR", fare!!, tripKm!!)
        } else {
            hideOverlay()
        }
    }

    private fun resetScreen() {
        pendingParse?.let(handler::removeCallbacks)
        pendingParse = null
        screenText.clear()
        hideOverlay()
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
        for (i in 0 until node.childCount) collectText(node.getChild(i), out)
    }

    override fun onInterrupt() { resetScreen() }

    override fun onDestroy() {
        resetScreen()
        hideStatusDot()
        super.onDestroy()
    }
}
