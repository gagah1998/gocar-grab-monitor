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
import android.widget.Toast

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
        root.addView(label("PRIVASI & IZIN", 14f, 0xFF82D9A0.toInt(), true))
        root.addView(label(
            "Aplikasi ini memproses teks penawaran Grab Driver di perangkat untuk menghitung estimasi tarif per kilometer. " +
            "Aplikasi tidak meminta izin internet dan tidak mengirim isi layar atau data order ke server. " +
            "Aksesibilitas hanya digunakan setelah Anda mengaktifkannya sendiri dan dibatasi ke aplikasi Grab Driver.",
            14f, 0xFFFFFFFF.toInt()
        ))
        root.addView(label(
            "PERHITUNGAN AWAL\nJarak jemput + jarak perjalanan = total jarak\n" +
            "Di bawah Rp4.000/km: JELEK\nRp4.000/km atau lebih: BAGUS",
            16f, 0xFFFFFFFF.toInt(), true
        ))
        root.addView(label(
            "Aksesibilitas dapat membaca teks yang tampil pada layar Grab Driver. Aktifkan hanya jika Anda memahami dan menyetujui fungsi ini. " +
            "Izin tampil di atas aplikasi diperlukan untuk menampilkan ringkasan order.",
            13f, 0xFFFFD28A.toInt()
        ))
        root.addView(Button(this).apply {
            text = "BUKA PENGATURAN AKSESIBILITAS"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "IZINKAN TAMPIL DI ATAS APLIKASI"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    Toast.makeText(this@MainActivity, "Izin overlay sudah aktif", Toast.LENGTH_SHORT).show()
                }
            }
        })
        root.addView(label(
            "Penting: aplikasi ini prototipe independen, bukan aplikasi resmi Grab. Hasil pembacaan dan perhitungan wajib diperiksa sebelum digunakan mengambil keputusan.",
            12f, 0xFFB8C4CE.toInt()
        ))
        setContentView(root)
    }
}
