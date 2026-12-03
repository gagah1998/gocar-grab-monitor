package id.gagah.gocargrabmonitor

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(0xFF101820.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(0, pad / 3, 0, pad / 3)
            }
        root.addView(label("GoCar Grab Monitor", 26f, 0xFFFFFFFF.toInt(), true))
        root.addView(label("Asisten penilaian order GoCar / GrabCar", 15f, 0xFFB8C4CE.toInt()))
        root.addView(label("STANDAR PENILAIAN\nDi bawah Rp4.000/km • JELEK\nRp4.000/km atau lebih • BAGUS", 17f, 0xFFFFFFFF.toInt(), true))
        root.addView(label("Aplikasi membaca teks penawaran pada layar Grab Driver. Jarak jemput dan jarak perjalanan dianalisis terpisah.", 14f, 0xFFB8C4CE.toInt()))
        root.addView(Button(this).apply {
            text = "AKTIFKAN AKSESIBILITAS"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "IZINKAN TAMPIL DI ATAS APLIKASI"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
            }
        })
        root.addView(label("Status: siap dikonfigurasi. Aktifkan kedua izin, lalu buka Grab Driver.", 13f, 0xFF82D9A0.toInt()))
        setContentView(root)
    }
}
