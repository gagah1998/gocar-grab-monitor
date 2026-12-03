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
                text = "GoCar Grab Monitor\nMenunggu penawaran…"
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
        collectText(rootInActiveWindow, parts)
        val all = parts.distinct().joinToString(" ").replace('\n', ' ')

        val fare = Regex("""(?:Rp\s*|IDR\s*)([0-9][0-9.,]*)""", RegexOption.IGNORE_CASE)
            .find(all)?.groupValues?.get(1)
            ?.replace(".", "")?.replace(",", "")?.toLongOrNull()

        // In the Grab offer card, "X km dari lokasi jemput" describes the passenger trip
        // from pickup point to destination, not the driver's approach distance.
        val tripMatch = Regex(
            """([0-9]+(?:[.,][0-9]+)?)\s*km\s*dari\s+lokasi\s+jemput""",
            RegexOption.IGNORE_CASE
        ).find(all)
        val tripKm = tripMatch?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        // Driver approach distance is only accepted when Grab explicitly labels it as
        // distance to pickup; never infer it from "dari lokasi jemput".
        val pickupMatch = Regex(
            """([0-9]+(?:[.,][0-9]+)?)\s*km\s*(?:ke|menuju|dari posisi driver ke)\s*(?:lokasi\s+)?jemput""",
            RegexOption.IGNORE_CASE
        ).find(all)
        val pickupKm = pickupMatch?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        if (fare != null || tripKm != null) {
            val fareText = fare?.let {
                NumberFormat.getCurrencyInstance(Locale("in", "ID")).format(it)
            } ?: "Tarif belum terbaca"
            val tripText = tripKm?.let {
                "Jemput → tujuan: " + String.format(Locale.US, "%.1f", it) + " km"
            } ?: "Jarak jemput → tujuan belum terbaca"
            val pickupText = pickupKm?.let {
                "Posisi driver → jemput: " + String.format(Locale.US, "%.1f", it) + " km"
            } ?: "Posisi driver → jemput: belum terbaca"

            val analysis = if (fare != null && tripKm != null && pickupKm != null) {
                val total = tripKm + pickupKm
                val perKm = if (total > 0.0) fare / total else 0.0
                val verdict = if (perKm >= 4000.0) "BAGUS" else "JELEK"
                "Total operasional: " + String.format(Locale.US, "%.1f", total) +
                    " km\nRp" + perKm.toLong() + "/km • " + verdict
            } else if (fare != null && tripKm != null) {
                "Tarif ÷ jarak perjalanan: Rp" +
                    (if (tripKm > 0) (fare / tripKm).toLong() else 0L) +
                    "/km\nPenilaian total menunggu jarak jemput driver"
            } else {
                "Menunggu data order lengkap"
            }
            overlay?.text = "GoCar Grab Monitor\n$fareText\n$tripText\n$pickupText\n$analysis"
        } else {
            overlay?.text = "GoCar Grab Monitor\nLayar Grab terdeteksi\nMencari tarif dan jarak…"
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
