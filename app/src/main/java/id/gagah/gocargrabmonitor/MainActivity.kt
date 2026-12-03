package id.gagah.gocargrabmonitor

import android.app.Activity
import android.app.AlertDialog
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
    private val prefs by lazy { getSharedPreferences("privacy_consent", MODE_PRIVATE) }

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
        root.addView(label("PEMBERITAHUAN AKSESIBILITAS", 15f, 0xFFFFD28A.toInt(), true))
        root.addView(label(
            "Jika Anda mengaktifkan layanan Aksesibilitas, aplikasi akan membaca teks dan deskripsi teks yang tampil pada jendela aplikasi Grab Driver (com.grabtaxi.driver2) dan Gojek Driver / GoPartner (com.gojek.partner), termasuk informasi argo bersih dan jarak perjalanan, untuk menghitung tarif bersih per kilometer dan menampilkannya sebagai overlay. " +
            "Informasi layar diproses di perangkat ini; versi ini tidak memiliki izin INTERNET dan tidak mengirim atau menyimpan isi layar ke server. " +
            "Aplikasi hanya membaca dua aplikasi driver tersebut, tidak mengambil keputusan menerima order, dan tidak menekan tombol Grab maupun Gojek.",
            14f, 0xFFFFFFFF.toInt()
        ))
        root.addView(label(
            "PERHITUNGAN\nArgo bersih ÷ jarak perjalanan penumpang = tarif bersih/km\n" +
            "Jarak posisi driver ke titik jemput tidak dihitung.\n" +
            "Di bawah Rp4.000/km: JELEK\nRp4.000/km atau lebih: BAGUS",
            16f, 0xFFFFFFFF.toInt(), true
        ))
        root.addView(label(
            "Akses ini bersifat opsional. Anda dapat menolak atau menonaktifkannya kapan saja melalui Pengaturan Android > Aksesibilitas. " +
            "GoCar Grab Monitor adalah aplikasi independen dan bukan aplikasi resmi Grab.",
            13f, 0xFFB8C4CE.toInt()
        ))
        root.addView(Button(this).apply {
            text = "SAYA MEMAHAMI & SETUJU — LANJUTKAN"
            setOnClickListener { showConsentDialog() }
        })
        root.addView(Button(this).apply {
            text = "TIDAK SETUJU / TUTUP"
            setOnClickListener { finish() }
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
        setContentView(root)
    }

    private fun showConsentDialog() {
        AlertDialog.Builder(this)
            .setTitle("Persetujuan akses layar GrabCar & GoCar")
            .setMessage(
                "Saya memahami bahwa GoCar Grab Monitor akan membaca teks dan deskripsi teks pada layar Grab Driver dan Gojek Driver / GoPartner untuk menghitung tarif bersih per kilometer. " +
                "Data diproses di perangkat dan tidak dikirim ke server oleh versi ini. Saya dapat menolak atau mencabut izin kapan saja."
            )
            .setPositiveButton("Saya setuju") { _, _ ->
                prefs.edit().putBoolean("accessibility_disclosure_accepted", true).apply()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
