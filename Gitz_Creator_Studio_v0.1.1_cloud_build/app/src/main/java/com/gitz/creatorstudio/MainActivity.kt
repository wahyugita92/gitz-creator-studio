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
    private val bg = Color.rgb(16, 19, 26)
    private val panel = Color.rgb(29, 34, 44)
    private val mint = Color.rgb(85, 214, 190)
    private val muted = Color.rgb(159, 169, 184)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(24))
        }

        content.addView(label("GITZ CREATOR STUDIO", 13, mint, true))
        content.addView(space(10))
        content.addView(label("Your creator
command center.", 30, Color.WHITE, true))
        content.addView(space(8))
        content.addView(label("Kelola perjalanan channel YouTube-mu dari satu tempat.", 14, muted, false))
        content.addView(space(24))

        val status = card()
        status.addView(label("CHANNEL OVERVIEW", 12, muted, true))
        status.addView(space(12))
        status.addView(label("Belum terhubung ke YouTube", 18, Color.WHITE, true))
        status.addView(space(6))
        status.addView(label("Hubungkan akun Google nantinya untuk melihat data channel secara langsung.", 13, muted, false))
        content.addView(status)
        content.addView(space(16))

        content.addView(label("CREATOR TOOLS", 12, mint, true))
        content.addView(space(10))
        content.addView(toolCard("Analytics", "Pantau views, subscriber, dan performa konten.", "Segera hadir"))
        content.addView(space(10))
        content.addView(toolCard("Video Manager", "Lihat dan kelola daftar video channel.", "Segera hadir"))
        content.addView(space(10))
        content.addView(toolCard("Ideas & Planning", "Simpan ide dan rencanakan konten berikutnya.", "Segera hadir"))
        content.addView(space(22))
        content.addView(label("Gitz Creator Studio • Open source", 12, muted, false).apply {
            gravity = Gravity.CENTER
        })

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(10), dp(8), dp(10))
            setBackgroundColor(Color.rgb(22, 26, 35))
        }
        listOf("Home", "Videos", "Ideas", "Settings").forEach {
            val b = Button(this).apply {
                text = it
                textSize = 11f
                setTextColor(if (it == "Home") mint else muted)
                isAllCaps = false
                setBackgroundColor(Color.TRANSPARENT)
                isEnabled = false
            }
            nav.addView(b, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
        root.addView(nav)
        setContentView(root)
    }

    private fun toolCard(title: String, desc: String, status: String): LinearLayout {
        val box = card()
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(label(title, 17, Color.WHITE, true))
        left.addView(space(5))
        left.addView(label(desc, 12, muted, false))
        line.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(label(status, 10, mint, true))
        box.addView(line)
        return box
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        setBackgroundColor(panel)
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean) =
        TextView(this).apply {
            this.text = text
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
