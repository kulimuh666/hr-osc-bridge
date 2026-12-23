package com.kulim.hroscc

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Lokalisierter Hilfe-/Setup-Screen (Dark-Neon-Look). */
class HelpActivity : Activity() {

    private val C_BG = 0xFF1A0A2E.toInt()
    private val C_CARD = 0xFF2A1B54.toInt()
 private val C_TEXT = 0xFFF5F0E8.toInt()
    private val C_MAGENTA = 0xFFD946EF.toInt()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = 10f * resources.displayMetrics.density
        return d
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            setBackgroundColor(C_BG)
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.help_title)
            textSize = 20f
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(C_MAGENTA)
            setPadding(0, 0, 0, dp(16))
        })

        val tv = TextView(this).apply {
            text = getString(R.string.help_text)
            textSize = 13f
            setTextColor(C_TEXT)
        }
        root.addView(tv, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))

        val watches = Button(this).apply {
            text = getString(R.string.btn_watches)
            background = rounded(C_CARD)
            setTextColor(C_MAGENTA)
            stateListAnimator = null
            val p = dp(12); setPadding(p, p, p, p)
            setOnClickListener {
                startActivity(Intent(this@HelpActivity, WatchHelpActivity::class.java))
            }
        }
        root.addView(watches, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setMargins(0, dp(16), 0, 0)
        })

        val back = Button(this).apply {
            text = getString(R.string.btn_back)
            background = rounded(C_CARD)
            setTextColor(C_MAGENTA)
            stateListAnimator = null
            val p = dp(12); setPadding(p, p, p, p)
            setOnClickListener { finish() }
        }
        root.addView(back, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setMargins(0, dp(16), 0, 0)
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(C_BG)
            fitsSystemWindows = true
            addView(root)
        })
    }
}