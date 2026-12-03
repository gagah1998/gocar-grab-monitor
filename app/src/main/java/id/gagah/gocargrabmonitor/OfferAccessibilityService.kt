package id.gagah.gocargrabmonitor

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import java.text.NumberFormat
import java.util.Locale

class OfferAccessibilityService : AccessibilityService() {
    private var overlay: TextView? = null
    private lateinit var wm: WindowManager

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        ensureOverlay()
    }

    // Re-check permission whenever driver app events arrive. This handles the
    // case where overlay permission was granted after Accessibility connected.
    private fun ensureOverlay() {
        if (!::wm.isInitialized || overlay != null ||
            !android.provider.Settings.canDrawOverlays(this)) return

        val view = TextView(this).apply {
            text = "GoCar Grab Monitor\\nMenunggu penawaran…"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 13f
            setPadding(24, 16, 24, 16)
            setBackgroundColor(0xEE14212B.toInt())
            elevation = 12f
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 12; y = 180 }
        try {
            wm.addView(view, params)
            overlay = view
        } catch (_: Exception) {
            overlay = null
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!getSharedPreferences("privacy_consent", MODE_PRIVATE)
                .getBoolean("accessibility_disclosure_accepted", false)) return
        if (event == null || event.packageName?.toString() !in setOf("com.grabtaxi.driver2", "com.gojek.partner")) return
        ensureOverlay()

        val parts = mutableListOf<String>()
        event.text?.forEach { value ->
            value?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        }
        collectText(rootInActiveWindow, parts)
        val all = parts.distinct().joinToString(" ").replace('\n', ' ')

        val fare = Regex("""(?:Rp\s*|IDR\s*)([0-9][0-9.,]*)""", RegexOption.IGNORE_CASE)
            .find(all)?.groupValues?.get(1)
            ?.replace(".", "")?.replace(",", "")?.toLongOrNull()

        // In this Grab offer format, "X km dari lokasi jemput" is the
        // passenger trip distance from pickup point to destination.
        val tripMatch = Regex(
            """([0-9]+(?:[.,][0-9]+)?)\s*km\s*dari\s+lokasi\s+jemput""",
            RegexOption.IGNORE_CASE
        ).find(all)
        val tripKm = tripMatch?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        if (fare != null || tripKm != null) {
            val fareText = fare?.let {
                NumberFormat.getCurrencyInstance(Locale("in", "ID")).format(it)
            } ?: "Tarif belum terbaca"
            val tripText = tripKm?.let {
                String.format(Locale.US, "%.1f", it) + " km (jemput → tujuan)"
            } ?: "Jarak perjalanan belum terbaca"

            val analysis = if (fare != null && tripKm != null && tripKm > 0.0) {
                val perKm = fare / tripKm
                val verdict = if (perKm >= 4000.0) "BAGUS" else "JELEK"
                "Rp" + perKm.toLong() + "/km • " + verdict
            } else {
                "Menunggu tarif dan jarak perjalanan"
            }
            overlay?.text = "GoCar Grab Monitor\n$fareText\nJarak perjalanan: $tripText\n$analysis"
        } else {
            overlay?.text = "GoCar Grab Monitor\nLayar Grab terdeteksi\nMencari tarif dan jarak perjalanan…"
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
