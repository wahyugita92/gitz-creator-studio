package com.gitz.creatorstudio

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val bg = Color.rgb(16, 19, 24)
    private val panel = Color.rgb(29, 35, 43)
    private val muted = Color.rgb(164, 174, 187)
    private val white = Color.WHITE
    private val red = Color.rgb(229, 57, 53)
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showDashboard()
    }

    private fun baseLayout(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(18), dp(20), dp(18), dp(12))
        }
    }

    private fun showDashboard() {
        val root = baseLayout()
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        content.addView(text("GITZ CREATOR STUDIO", 12, red, true).apply {
            letterSpacing = 0.12f
        })
        content.addView(text("Dashboard", 28, white, true).apply {
            setPadding(0, dp(7), 0, dp(4))
        })
        content.addView(text("Ringkasan channel YouTube kamu", 14, muted, false))
        content.addView(space(18))

        val login = Button(this).apply {
            text = "Hubungkan channel YouTube"
            setTextColor(white)
            setBackgroundColor(red)
            textSize = 14f
            setOnClickListener {
                showMessage("Login Google dan koneksi YouTube API akan ditambahkan pada tahap integrasi berikutnya.")
            }
        }
        content.addView(login, LinearLayout.LayoutParams(-1, dp(50)))
        content.addView(space(18))

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(metricCard("Subscribers", "—", "Menunggu koneksi"), LinearLayout.LayoutParams(0, dp(112), 1f))
        row1.addView(spaceWidth(10))
        row1.addView(metricCard("Views", "—", "28 hari terakhir"), LinearLayout.LayoutParams(0, dp(112), 1f))
        content.addView(row1)
        content.addView(space(10))

        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(metricCard("Watch time", "—", "Jam"), LinearLayout.LayoutParams(0, dp(112), 1f))
        row2.addView(spaceWidth(10))
        row2.addView(metricCard("Video", "—", "Total konten"), LinearLayout.LayoutParams(0, dp(112), 1f))
        content.addView(row2)
        content.addView(space(20))

        content.addView(text("Aktivitas channel", 18, white, true))
        content.addView(space(8))
        val empty = TextView(this).apply {
            text = "Belum ada data. Hubungkan channel untuk mulai melihat statistik."
            textSize = 14f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(28), dp(18), dp(28))
            setBackgroundColor(panel)
        }
        content.addView(empty)
        content.addView(space(20))
        content.addView(text("Gitz Creator Studio  •  v0.1.0", 12, muted, false))

        root.addView(bottomNav(), LinearLayout.LayoutParams(-1, dp(58)))
        setContentView(root)
    }

    private fun metricCard(title: String, value: String, subtitle: String): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(10), dp(10))
            setBackgroundColor(panel)
            addView(text(title, 13, muted, false))
            addView(text(value, 25, white, true).apply { setPadding(0, dp(5), 0, dp(1)) })
            addView(text(subtitle, 11, muted, false))
        }
    }

    private fun bottomNav(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(panel)
            listOf("Home", "Content", "Analytics", "Comments").forEachIndexed { index, label ->
                val b = Button(this@MainActivity).apply {
                    text = label
                    textSize = 10f
                    isAllCaps = false
                    setTextColor(if (index == 0) red else muted)
                    setBackgroundColor(Color.TRANSPARENT)
                    setOnClickListener {
                        showMessage("$label akan tersedia setelah modul fitur tersebut dibuat.")
                    }
                }
                addView(b, LinearLayout.LayoutParams(0, -1, 1f))
            }
        }
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun spaceWidth(width: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(width), 1)
    }

    private fun showMessage(message: String) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
