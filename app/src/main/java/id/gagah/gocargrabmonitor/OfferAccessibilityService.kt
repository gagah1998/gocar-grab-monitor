package id.gagah.gocargrabmonitor

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import java.text.NumberFormat
import java.util.Locale

class OfferAccessibilityService : AccessibilityService() {
    private var overlay: LinearLayout? = null
    private var metricText: TextView? = null
    private var statusText: TextView? = null
    private var fareText: TextView? = null
    private var distanceText: TextView? = null
    private var sourceText: TextView? = null
    private lateinit var wm: WindowManager

    private val bgColor = Color.rgb(16, 27, 42)
    private val muted = Color.rgb(165, 181, 197)
    private val white = Color.rgb(247, 250, 252)
    private val green = Color.rgb(53, 208, 142)
    private val red = Color.rgb(255, 105, 105)
    private val gold = Color.rgb(232, 190, 112)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        ensureOverlay()
    }

    private fun rounded(color: Int, radius: Int, strokeColor: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (strokeColor != Color.TRANSPARENT) setStroke(dp(1), strokeColor)
        }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            includeFontPadding = false
        }

    private fun ensureOverlay() {
        if (!::wm.isInitialized || overlay != null ||
            !android.provider.Settings.canDrawOverlays(this)) return

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(bgColor, 20, Color.rgb(63, 84, 105))
            elevation = dp(12).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = text("GO•CAR  /  GRAB CAR", 11f, muted, true)
        brand.letterSpacing = 0.08f
        header.addView(brand, LinearLayout.LayoutParams(0, dp(20), 1f))
        sourceText = text("LIVE", 9f, gold, true).apply {
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = rounded(Color.rgb(49, 48, 42), 30)
        }
        header.addView(sourceText)

        val metricLabel = text("TARIF BERSIH PER KM", 9f, muted, true).apply {
            letterSpacing = 0.10f
            setPadding(0, dp(14), 0, dp(4))
        }
        metricText = text("--", 30f, white, true).apply {
            letterSpacing = -0.03f
        }
        statusText = text("MENUNGGU PENAWARAN", 10f, gold, true).apply {
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(Color.rgb(54, 48, 36), 8)
        }

        val divider = View(this).apply {
            setBackgroundColor(Color.rgb(55, 72, 90))
        }
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, 0)
        }
        val fareCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fareCol.addView(text("ARGO BERSIH", 9f, muted, true))
        fareText = text("Menunggu data", 13f, white, true).apply { setPadding(0, dp(5), 0, 0) }
        fareCol.addView(fareText)
        val distanceCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        distanceCol.addView(text("JARAK PERJALANAN", 9f, muted, true))
        distanceText = text("Menunggu data", 13f, white, true).apply { setPadding(0, dp(5), 0, 0) }
        distanceCol.addView(distanceText)
        details.addView(fareCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        details.addView(distanceCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        card.addView(header)
        card.addView(metricLabel)
        card.addView(metricText)
        val statusWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(12))
            addView(statusText)
        }
        card.addView(statusWrap)
        card.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        card.addView(details)

        val params = WindowManager.LayoutParams(
            dp(292),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(10)
            y = dp(170)
        }
        try {
            wm.addView(card, params)
            overlay = card
            updateWaiting()
        } catch (_: Exception) {
            overlay = null
        }
    }

    private fun updateWaiting() {
        metricText?.text = "--"
        statusText?.text = "MENUNGGU PENAWARAN"
        statusText?.setTextColor(gold)
        statusText?.background = rounded(Color.rgb(54, 48, 36), 8)
        fareText?.text = "Menunggu data"
        distanceText?.text = "Menunggu data"
        sourceText?.text = "LIVE"
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!getSharedPreferences("privacy_consent", MODE_PRIVATE)
                .getBoolean("accessibility_disclosure_accepted", false)) return
        if (event == null || event.packageName?.toString() !in setOf("com.grabtaxi.driver2", "com.gojek.partner")) return
        ensureOverlay()

        val pkg = event.packageName?.toString().orEmpty()
        sourceText?.text = if (pkg == "com.grabtaxi.driver2") "GRAB" else "GOCAR"

        val parts = mutableListOf<String>()
        event.text?.forEach { value ->
            value?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        }
        collectText(rootInActiveWindow, parts)
        val all = parts.distinct().joinToString(" ").replace('\\n', ' ')

        val fare = Regex("""(?:Rp\\s*|IDR\\s*)([0-9][0-9.,]*)""", RegexOption.IGNORE_CASE)
            .find(all)?.groupValues?.get(1)
            ?.replace(".", "")?.replace(",", "")?.toLongOrNull()

        val tripMatch = Regex(
            """([0-9]+(?:[.,][0-9]+)?)\\s*km\\s*dari\\s+lokasi\\s+jemput""",
            RegexOption.IGNORE_CASE
        ).find(all)
        val tripKm = tripMatch?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        if (fare != null) {
            fareText?.text = NumberFormat.getCurrencyInstance(Locale("in", "ID")).format(fare)
                .replace(",00", "")
        }
        if (tripKm != null) {
            distanceText?.text = String.format(Locale.US, "%.1f km", tripKm)
        }

        if (fare != null && tripKm != null && tripKm > 0.0) {
            val perKm = fare / tripKm
            val bagus = perKm >= 4000.0
            metricText?.text = "Rp" + NumberFormat.getNumberInstance(Locale("in", "ID")).format(perKm.toLong()) + "/km"
            statusText?.text = if (bagus) "BAGUS  •  ≥ Rp4.000/km" else "JELEK  •  < Rp4.000/km"
            statusText?.setTextColor(if (bagus) green else red)
            statusText?.background = rounded(
                if (bagus) Color.rgb(24, 66, 55) else Color.rgb(75, 43, 49), 8
            )
        } else if (fare != null || tripKm != null) {
            metricText?.text = "--"
            statusText?.text = "DATA BELUM LENGKAP"
            statusText?.setTextColor(gold)
            statusText?.background = rounded(Color.rgb(54, 48, 36), 8)
        } else {
            metricText?.text = "--"
            statusText?.text = "MENCARI DETAIL ORDER…"
            statusText?.setTextColor(gold)
            statusText?.background = rounded(Color.rgb(54, 48, 36), 8)
        }
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        for (i in 0 until node.childCount) collectText(node.getChild(i), out)
    }

    override fun onInterrupt() { }

    override fun onDestroy() {
        try { overlay?.let { wm.removeView(it) } } catch (_: Exception) { }
        overlay = null
        super.onDestroy()
    }
}
