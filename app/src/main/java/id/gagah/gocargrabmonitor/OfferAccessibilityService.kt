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
        if (android.provider.Settings.canDrawOverlays(this)) {
            overlay = TextView(this).apply {
                text = "GoCar Grab Monitor\nMenunggu layar Grab Driver…"
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 13f
                setPadding(24, 16, 24, 16)
                setBackgroundColor(0xEE14212B.toInt())
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.TOP or Gravity.END; x = 12; y = 180 }
            try { wm.addView(overlay, params) } catch (_: Exception) { }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!getSharedPreferences("privacy_consent", MODE_PRIVATE)
                .getBoolean("accessibility_disclosure_accepted", false)) return
        if (event == null || event.packageName?.toString() != "com.grabtaxi.driver2") return

        val parts = mutableListOf<String>()
        event.text?.forEach { value ->
            value?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        }
        val root = rootInActiveWindow
        collectText(root, parts)

        // Deduplicate text from event payload and active window tree.
        val all = parts.distinct().joinToString(" ").replace('\n', ' ')
        val fare = Regex("""(?:Rp\s*|IDR\s*)([0-9][0-9.,]*)""", RegexOption.IGNORE_CASE)
            .find(all)?.groupValues?.get(1)
            ?.replace(".", "")?.replace(",", "")?.toLongOrNull()

        // Identify the explicit driver-to-pickup distance label. It is NOT the trip distance.
        val pickupMatch = Regex(
            """([0-9]+(?:[.,][0-9]+)?)\s*km\s*(?:dari\s+)?(?:lokasi\s+)?jemput""",
            RegexOption.IGNORE_CASE
        ).find(all)
        val pickupKm = pickupMatch?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        // Only count other km values as trip distance when they are not part of the pickup label.
        val tripMatches = Regex("""([0-9]+(?:[.,][0-9]+)?)\s*km""", RegexOption.IGNORE_CASE)
            .findAll(all)
            .filterNot { pickupMatch != null && it.range.first == pickupMatch.range.first }
            .mapNotNull { it.groupValues[1].replace(",", ".").toDoubleOrNull() }
            .toList()
        val tripKm = tripMatches.firstOrNull()

        if (fare != null) {
            val rupiah = NumberFormat.getCurrencyInstance(Locale("in", "ID")).format(fare)
            val pickupText = pickupKm?.let { "Jemput: " + String.format(Locale.US, "%.1f", it) + " km" }
                ?: "Jarak jemput: belum terbaca"
            val tripText = tripKm?.let { "Perjalanan: " + String.format(Locale.US, "%.1f", it) + " km" }
                ?: "Jarak perjalanan: belum terbaca"
            val result = if (tripKm != null) {
                val total = (pickupKm ?: 0.0) + tripKm
                val perKm = if (total > 0.0) fare / total else 0.0
                val verdict = if (perKm >= 4000.0) "BAGUS" else "JELEK"
                "Total jarak terdeteksi: " + String.format(Locale.US, "%.1f", total) +
                    " km\nRp" + perKm.toLong() + "/km • " + verdict
            } else {
                "Menunggu jarak perjalanan dari layar Grab"
            }
            overlay?.text = "GoCar Grab Monitor\n$rupiah\n$pickupText\n$tripText\n$result"
        } else {
            overlay?.text = "GoCar Grab Monitor\nLayar Grab terdeteksi\nMencari nominal tarif…"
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
