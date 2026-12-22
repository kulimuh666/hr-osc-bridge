package com.kulim.hroscc

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Splash screen: animated WebP (res/raw/splash.webp) via ImageDecoder — no MediaPlayer,
 * so background music keeps playing. Language flags sit at the top, "Let's go" at the bottom.
 * Artwork is full width and vertically centred; tapping it also skips ahead.
 */
class WelcomeActivity : Activity() {

    // Neon-Noir palette (matched to the key art / menu)
    private val C_BG = 0xFF1A0A2E.toInt()
    private val C_CARD = 0xFF2A1B54.toInt()
    private val C_TEXT = 0xFFF5F0E8.toInt()
    private val C_MAGENTA = 0xFFD946EF.toInt()

    private var advanced = false
    private lateinit var splashView: ImageView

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
        Logger.init(filesDir)
        val dm = resources.displayMetrics

        val root = FrameLayout(this).apply { setBackgroundColor(C_BG) }

        // ---- animated splash: full width, vertically centred (equal strips top/bottom) ----
        // ImageDecoder + AnimatedImageDrawable, NOT MediaPlayer — music stays running.
        val vw = dm.widthPixels
        val vh = (vw * 752f / 416f).toInt()
        val splash = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnClickListener { goMain() }
            loadSplash(this)
        }
        splashView = splash
        root.addView(splash, FrameLayout.LayoutParams(vw, vh).apply {
            gravity = Gravity.CENTER
        })

        // ---- language buttons at the very top ----
        val langRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(0xCC12081F.toInt()) // dark, slightly translucent
        }
        val current = LocaleHelper.savedLanguage(this) ?: java.util.Locale.getDefault().language
        addLangButton(langRow, "\uD83C\uDDE6\uD83C\uDDF9", "An Baun?", "de", current)        // 🇦🇹
        addLangButton(langRow, "\uD83C\uDDEC\uD83C\uDDE7", "Smoke up?", "en", current)         // 🇬🇧
        addLangButton(langRow, "\uD83C\uDDEB\uD83C\uDDF7", "On fume un pète ?", "fr", current) // 🇫🇷
        root.addView(langRow, FrameLayout.LayoutParams(-1, -2).apply {
            gravity = Gravity.TOP
            topMargin = dm.widthPixels / 6 // ~half a button width down
        })

        val go = Button(this).apply {
            text = getString(R.string.welcome_button)
            background = rounded(C_MAGENTA)
            setTextColor(C_TEXT)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            stateListAnimator = null
            val p = dp(14); setPadding(p, p, p, p)
            setOnClickListener { goMain() }
        }
        root.addView(go, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            bottomMargin = dm.widthPixels / 6 // ~half a button width up
            marginEnd = dp(18)
        })

        setContentView(root)
        splashView.post { startSplash() }
    }

    private fun loadSplash(into: ImageView) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(resources, R.raw.splash)
                into.setImageDrawable(ImageDecoder.decodeDrawable(src))
            } else {
                resources.openRawResource(R.raw.splash).use {
                    into.setImageBitmap(BitmapFactory.decodeStream(it))
                }
            }
        } catch (e: Exception) {
            Logger.log("ERROR: splash ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun startSplash() {
        val d = splashView.drawable
        if (d is AnimatedImageDrawable) {
            d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            d.start()
        } else if (d is Animatable) {
            d.start()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::splashView.isInitialized) startSplash()
    }

    private fun addLangButton(row: LinearLayout, flag: String, name: String, lang: String, current: String) {
        val selected = current == lang
        val b = Button(this).apply {
            text = "$flag\n$name"
            background = rounded(if (selected) C_MAGENTA else C_CARD)
            setTextColor(C_TEXT)
            textSize = 11f
            isAllCaps = false
            stateListAnimator = null
            val p = dp(8); setPadding(p, p, p, p)
            setOnClickListener {
                if (LocaleHelper.savedLanguage(this@WelcomeActivity) != lang) {
                    LocaleHelper.save(this@WelcomeActivity, lang)
                    recreate() // rebuild splash + labels in the new language
                }
            }
        }
        val lp = LinearLayout.LayoutParams(0, -2, 1f)
        lp.leftMargin = dp(4); lp.rightMargin = dp(4)
        row.addView(b, lp)
    }

    private fun goMain() {
        if (advanced) return
        advanced = true
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}