package com.kulim.hroscc

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** One-hand VRChat movement pad. Left and right arrangements are stored apart. */
class MoveActivity : Activity() {

    private lateinit var pad: MovePadView
    private lateinit var sender: MoveSender
    private lateinit var sizeRow: LinearLayout
    private lateinit var buttonPanel: LinearLayout
    private lateinit var customList: LinearLayout
    private lateinit var chatRow: LinearLayout
    private lateinit var chatInput: EditText
    private lateinit var nameInput: EditText
    private lateinit var pathInput: EditText
    private var customType = "i"
    private var hand = "right"
    private val customs = mutableListOf<CustomButton>()
    private val enabled = mutableSetOf("jump", "run", "left", "right", "voice", "chat")

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        sender = MoveSender(this)
        hand = prefs().getString("move_hand", "right") ?: "right"
        loadButtons()
        loadCustoms()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF14161A.toInt())
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        root.addView(bar(
            chip(R.string.btn_back) { finish() },
            title(getString(R.string.move_title)),
            chip(R.string.move_arrange) { toggleArrange(it) },
        ))
        root.addView(bar(
            chip(R.string.move_hand_left) { switchHand("left") },
            chip(R.string.move_hand_right) { switchHand("right") },
        ))
        root.addView(bar(
            chip(R.string.move_turn_buttons) { setTurn("buttons") },
            chip(R.string.move_turn_axis) { setTurn("axis") },
            chip(R.string.move_display) { openOnSecondDisplay() },
        ))
        sizeRow = bar(
            chip(R.string.move_smaller) { resize(-0.02f) },
            chip(R.string.move_larger) { resize(0.02f) },
            chip(R.string.move_span_tighter) { span(-0.04f) },
            chip(R.string.move_span_wider) { span(0.04f) },
        )
        sizeRow.visibility = View.GONE
        root.addView(sizeRow)
        root.addView(fullChip(R.string.move_buttons) { toggleButtons(it) })
        buttonPanel = buildButtonPanel()
        buttonPanel.visibility = View.GONE
        root.addView(buttonPanel)
        chatRow = buildChatRow()
        root.addView(chatRow)

        pad = MovePadView(this)
        pad.labels = mapOf(
            "jump" to getString(R.string.move_jump),
            "run" to getString(R.string.move_run),
            "left" to getString(R.string.move_left),
            "right" to getString(R.string.move_right),
            "voice" to getString(R.string.move_voice),
        )
        pad.model = load(hand) ?: HandLayout.preset(hand)
        pad.enabled = enabled
        pad.customs = customs
        pad.onStick = { h, v -> sender.stick(h, v) }
        pad.onLook = { v -> sender.look(v) }
        pad.onVoice = { sender.voice() }
        pad.isToggle = { id -> id == "run" || customs.any { it.id == id && it.type == "t" } }
        pad.onButton = { id, down -> dispatchButton(id, down) }
        pad.onLaidOut = { save() }
        applyVisibility()
        root.addView(pad, LinearLayout.LayoutParams(-1, 0, 1f))
        pad.minimumHeight = dp(280)
        setContentView(root)
        chatInput.clearFocus()
        Logger.log("move screen hand=$hand")
    }

    private fun prefs() = getSharedPreferences("config", MODE_PRIVATE)

    private fun bar(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(4), 0, dp(4))
        for (v in views) addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginEnd = dp(6)
        })
    }

    private fun title(text: String) = TextView(this).apply {
        this.text = text
        textSize = 18f
        setTextColor(0xFFF3F1EB.toInt())
        gravity = Gravity.CENTER
    }

    private fun chip(label: Int, click: (Button) -> Unit) = Button(this).apply {
        text = getString(label)
        textSize = 13f
        setTextColor(0xFFF3F1EB.toInt())
        setBackgroundColor(0xFF1E2126.toInt())
        stateListAnimator = null
        minimumHeight = dp(44)
        isAllCaps = false
        setOnClickListener { click(this) }
    }

    private fun fullChip(label: Int, click: (Button) -> Unit) = chip(label, click).apply {
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(4)
            bottomMargin = dp(4)
        }
    }

    private fun field(hint: Int): EditText = EditText(this).apply {
        this.hint = getString(hint)
        setHintTextColor(0xFF8E8B84.toInt())
        setTextColor(0xFFF3F1EB.toInt())
        setBackgroundColor(0xFF1E2126.toInt())
        textSize = 15f
        minimumHeight = dp(44)
        setPadding(dp(10), dp(8), dp(10), dp(8))
    }

    private fun buildChatRow(): LinearLayout {
        chatInput = field(R.string.move_chat_hint).apply {
            filters = arrayOf(InputFilter.LengthFilter(144))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { sendChat(); true } else false
            }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(chatInput, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(chip(R.string.move_send) { sendChat() }, LinearLayout.LayoutParams(-2, -2).apply {
            marginStart = dp(6)
        })
        return row
    }

    private fun sendChat() {
        val text = chatInput.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        sender.chat(text)
        chatInput.setText("")
    }

    private fun buildButtonPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        listOf(
            "jump" to R.string.move_jump,
            "run" to R.string.move_run,
            "left" to R.string.move_left,
            "right" to R.string.move_right,
            "voice" to R.string.move_voice,
            "chat" to R.string.move_chat,
        ).forEach { (id, label) ->
            panel.addView(CheckBox(this).apply {
                text = getString(label)
                setTextColor(0xFFF3F1EB.toInt())
                isChecked = id in enabled
                setOnCheckedChangeListener { _, on ->
                    if (on) enabled.add(id) else enabled.remove(id)
                    saveButtons()
                    applyVisibility()
                }
            })
        }
        panel.addView(TextView(this).apply {
            text = getString(R.string.move_custom)
            setTextColor(0xFFE2A23B.toInt())
            setPadding(0, dp(8), 0, dp(4))
        })
        nameInput = field(R.string.move_custom_name)
        pathInput = field(R.string.move_custom_path)
        panel.addView(nameInput)
        panel.addView(pathInput)
        val addRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val typeButton = chip(R.string.move_type_i) { cycleType(it) }
        addRow.addView(typeButton, LinearLayout.LayoutParams(0, -2, 1f))
        addRow.addView(chip(R.string.move_custom_add) { addCustom() }, LinearLayout.LayoutParams(0, -2, 1f))
        panel.addView(addRow)
        customList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(customList)
        refreshCustomList()
        return panel
    }

    private fun cycleType(button: Button) {
        customType = when (customType) {
            "i" -> "f"
            "f" -> "b"
            "b" -> "t"
            else -> "i"
        }
        button.text = getString(when (customType) {
            "f" -> R.string.move_type_f
            "b" -> R.string.move_type_b
            "t" -> R.string.move_type_t
            else -> R.string.move_type_i
        })
    }

    private fun addCustom() {
        val label = nameInput.text?.toString()?.trim().orEmpty()
        val path = pathInput.text?.toString()?.trim().orEmpty()
        if (label.isEmpty() || !path.matches(Regex("^/[A-Za-z0-9_./-]+$"))) {
            Toast.makeText(this, R.string.move_custom_bad, Toast.LENGTH_SHORT).show()
            return
        }
        if (customs.size >= 12) return
        val id = "u" + System.currentTimeMillis().toString(36)
        customs.add(CustomButton(id, label, path, customType))
        enabled.add(id)
        pad.model.extra.getOrPut(id) { Widget(0.34f, 0.28f + customs.size * 0.08f, 0.13f) }
        nameInput.setText("")
        pathInput.setText("")
        saveCustoms()
        saveButtons()
        save()
        refreshCustomList()
        applyVisibility()
    }

    private fun refreshCustomList() {
        if (!::customList.isInitialized) return
        customList.removeAllViews()
        customs.forEach { button ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(TextView(this).apply {
                text = "${button.label}  ${button.path}  ${typeName(button.type)}"
                setTextColor(0xFFF3F1EB.toInt())
                textSize = 13f
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(chip(R.string.btn_stop) {
                if (pad.unlatch(button.id)) sender.custom(button.path, button.type, false)
                customs.removeAll { it.id == button.id }
                enabled.remove(button.id)
                pad.model.extra.remove(button.id)
                saveCustoms()
                saveButtons()
                save()
                refreshCustomList()
                applyVisibility()
            })
            customList.addView(row)
        }
    }

    private fun typeName(type: String) = getString(when (type) {
        "f" -> R.string.move_type_f
        "b" -> R.string.move_type_b
        "t" -> R.string.move_type_t
        else -> R.string.move_type_i
    })

    private fun toggleButtons(button: Button) {
        val open = buttonPanel.visibility != View.VISIBLE
        buttonPanel.visibility = if (open) View.VISIBLE else View.GONE
        button.text = getString(if (open) R.string.move_done else R.string.move_buttons)
    }

    private fun applyVisibility() {
        if (!::pad.isInitialized) return
        pad.enabled = enabled
        pad.customs = customs
        pad.labels = pad.labels + customs.associate { it.id to it.label }
        chatRow.visibility = if ("chat" in enabled) View.VISIBLE else View.GONE
        pad.invalidate()
    }

    private fun dispatchButton(id: String, down: Boolean) {
        val custom = customs.find { it.id == id }
        if (custom != null) sender.custom(custom.path, custom.type, down)
        else sender.button(id, down)
    }

    private fun loadButtons() {
        val raw = prefs().getString("move_buttons", null) ?: return
        enabled.clear()
        enabled.addAll(raw.split(',').filter { it.isNotBlank() })
    }

    private fun saveButtons() {
        prefs().edit().putString("move_buttons", enabled.joinToString(",")).apply()
    }

    private fun loadCustoms() {
        customs.clear()
        val raw = prefs().getString("move_custom", null) ?: return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                customs.add(CustomButton(
                    o.getString("id"),
                    o.getString("label"),
                    o.getString("path"),
                    o.optString("type", "i"),
                ))
            }
        } catch (e: Exception) {
            Logger.log("ERROR: move custom list unreadable: ${e.javaClass.simpleName}")
        }
    }

    private fun saveCustoms() {
        val arr = JSONArray()
        customs.forEach {
            arr.put(JSONObject()
                .put("id", it.id)
                .put("label", it.label)
                .put("path", it.path)
                .put("type", it.type))
        }
        prefs().edit().putString("move_custom", arr.toString()).apply()
    }

    private fun toggleArrange(button: Button) {
        pad.arranging = !pad.arranging
        button.text = getString(if (pad.arranging) R.string.move_done else R.string.move_arrange)
        sizeRow.visibility = if (pad.arranging) View.VISIBLE else View.GONE
        if (!pad.arranging) save()
        pad.invalidate()
    }

    private fun switchHand(next: String) {
        if (next == hand) return
        pad.releaseAll()
        save()
        hand = next
        prefs().edit().putString("move_hand", hand).apply()
        pad.model = load(hand) ?: HandLayout.preset(hand)
        pad.invalidate()
        Logger.log("move hand=$hand")
    }

    private fun setTurn(mode: String) {
        pad.releaseAll()
        pad.model.turn = mode
        save()
        pad.invalidate()
    }

    private fun resize(delta: Float) {
        val w = pad.model.get(pad.model.selected)
        w.s = (w.s + delta).coerceIn(0.10f, 0.46f)
        if (pad.model.selected == "look") {
            w.h = w.s * 0.8f
            w.w = w.s * 3f
        }
        save()
        pad.invalidate()
    }

    private fun span(delta: Float) {
        pad.model.span = (pad.model.span + delta).coerceIn(0.32f, 0.75f)
        save()
        pad.invalidate()
    }

    private fun openOnSecondDisplay() {
        val dm = getSystemService(DisplayManager::class.java)
        val other = dm.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        if (other == null) {
            Toast.makeText(this, R.string.move_no_display, Toast.LENGTH_SHORT).show()
            return
        }
        save()
        pad.releaseAll()
        val opts = ActivityOptions.makeBasic().apply { launchDisplayId = other.displayId }
        startActivity(intent, opts.toBundle())
        finish()
    }

    private fun key(which: String) = "move_layout_$which"

    private fun load(which: String): HandLayout? {
        val raw = prefs().getString(key(which), null) ?: return null
        return HandLayout.fromJson(raw)
    }

    private fun save() {
        val keep = customs.map { it.id }.toSet()
        pad.model.extra.keys.retainAll(keep)
        prefs().edit().putString(key(hand), pad.model.toJson()).apply()
    }

    override fun onPause() {
        if (::pad.isInitialized) {
            pad.releaseAll()
            save()
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (::sender.isInitialized) sender.close()
        super.onDestroy()
    }
}

private class CustomButton(val id: String, val label: String, val path: String, val type: String)

private class Widget(
    var x: Float,
    var y: Float,
    var s: Float,
    var w: Float = 0f,
    var h: Float = 0f,
)

private class HandLayout(
    var span: Float,
    var turn: String,
    var selected: String,
    val stick: Widget,
    val jump: Widget,
    val run: Widget,
    val left: Widget,
    val right: Widget,
    val look: Widget,
    val voice: Widget,
    val extra: MutableMap<String, Widget> = mutableMapOf(),
) {
    fun get(id: String): Widget = when (id) {
        "stick" -> stick
        "jump" -> jump
        "run" -> run
        "left" -> left
        "right" -> right
        "voice" -> voice
        "look" -> look
        else -> extra.getOrPut(id) { Widget(0.30f, 0.36f, 0.13f) }
    }

    fun visible(): List<String> {
        val ids = mutableListOf("stick", "jump", "run")
        if (turn == "axis") ids.add("look") else {
            ids.add("left")
            ids.add("right")
        }
        return ids
    }

    fun toJson(): String {
        val o = JSONObject()
        o.put("span", span.toDouble())
        o.put("turn", turn)
        o.put("selected", selected)
        for (id in listOf("stick", "jump", "run", "left", "right", "look", "voice")) {
            val w = get(id)
            o.put(id, widgetJson(w))
        }
        val extras = JSONObject()
        extra.forEach { (id, w) -> extras.put(id, widgetJson(w)) }
        o.put("extra", extras)
        return o.toString()
    }

    private fun widgetJson(w: Widget) = JSONObject()
        .put("x", w.x.toDouble())
        .put("y", w.y.toDouble())
        .put("s", w.s.toDouble())
        .put("w", w.w.toDouble())
        .put("h", w.h.toDouble())

    companion object {
        fun preset(hand: String): HandLayout {
            val right = hand != "left"
            fun x(v: Float) = if (right) v else 1f - v
            return HandLayout(
                span = 0.52f,
                turn = "buttons",
                selected = "stick",
                stick = Widget(x(0.68f), 0.70f, 0.32f),
                jump = Widget(x(0.68f), 0.42f, 0.16f),
                run = Widget(x(0.50f), 0.78f, 0.15f),
                left = Widget(x(0.48f), 0.54f, 0.15f),
                right = Widget(x(0.84f), 0.60f, 0.14f),
                look = Widget(x(0.66f), 0.48f, 0.16f, 0.46f, 0.13f),
                voice = Widget(x(0.86f), 0.38f, 0.14f),
            )
        }

        fun fromJson(raw: String): HandLayout? = try {
            val o = JSONObject(raw)
            fun w(name: String): Widget {
                val j = o.getJSONObject(name)
                return Widget(
                    j.getDouble("x").toFloat(),
                    j.getDouble("y").toFloat(),
                    j.getDouble("s").toFloat(),
                    j.optDouble("w", 0.0).toFloat(),
                    j.optDouble("h", 0.0).toFloat(),
                )
            }
            fun optW(name: String, fallback: Widget): Widget =
                if (o.has(name)) w(name) else fallback
            val extra = mutableMapOf<String, Widget>()
            val ex = o.optJSONObject("extra")
            if (ex != null) {
                val keys = ex.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val j = ex.getJSONObject(k)
                    extra[k] = Widget(
                        j.getDouble("x").toFloat(),
                        j.getDouble("y").toFloat(),
                        j.getDouble("s").toFloat(),
                        j.optDouble("w", 0.0).toFloat(),
                        j.optDouble("h", 0.0).toFloat(),
                    )
                }
            }
            HandLayout(
                o.optDouble("span", 0.52).toFloat(),
                o.optString("turn", "buttons"),
                o.optString("selected", "stick"),
                w("stick"), w("jump"), w("run"), w("left"), w("right"),
                optW("look", Widget(0.66f, 0.48f, 0.16f, 0.46f, 0.13f)),
                optW("voice", Widget(0.86f, 0.38f, 0.14f)),
                extra,
            )
        } catch (e: Exception) {
            Logger.log("ERROR: move layout unreadable: ${e.javaClass.simpleName}")
            null
        }
    }
}

private class MovePadView(context: Context) : View(context) {
    lateinit var model: HandLayout
    var arranging = false
    var enabled: Set<String> = emptySet()
    var customs: List<CustomButton> = emptyList()
    var labels: Map<String, String> = emptyMap()
    var onStick: (Float, Float) -> Unit = { _, _ -> }
    var onLook: (Float) -> Unit = {}
    var onVoice: () -> Unit = {}
    var isToggle: (String) -> Boolean = { false }
    var onButton: (String, Boolean) -> Unit = { _, _ -> }
    var onLaidOut: () -> Unit = {}

    private var active: String? = null
    private var pointer = -1
    private var grabX = 0f
    private var grabY = 0f
    private var knobX = 0f
    private var knobY = 0f
    private var lookX = 0f
    private val down = mutableSetOf<String>()
    private val latched = mutableSetOf<String>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E2126.toInt() }
    private val well = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0D0F12.toInt() }
    private val bone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF3F0E8.toInt() }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3F1EB.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val reach = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6D6248.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2f
        pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
    }
    private val hot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2A23B.toInt() }
    private val warn = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD26A4A.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private fun shown(): List<String> {
        val ids = mutableListOf("stick")
        if ("jump" in enabled) ids.add("jump")
        if ("run" in enabled) ids.add("run")
        if (model.turn == "axis") ids.add("look") else {
            if ("left" in enabled) ids.add("left")
            if ("right" in enabled) ids.add("right")
        }
        if ("voice" in enabled) ids.add("voice")
        customs.forEach { if (it.id in enabled) ids.add(it.id) }
        return ids
    }

    private fun m() = min(width, height).toFloat()

    private fun box(id: String): RectF {
        val w = model.get(id)
        val ww = (if (w.w > 0f) w.w else w.s) * m()
        val hh = (if (w.h > 0f) w.h else w.s) * m()
        val cx = w.x * width
        val cy = w.y * height
        return RectF(cx - ww / 2f, cy - hh / 2f, cx + ww / 2f, cy + hh / 2f)
    }

    private fun hit(x: Float, y: Float): String? {
        for (id in shown().asReversed()) {
            val b = box(id)
            val ok = if (id == "stick") {
                hypot(x - b.centerX(), y - b.centerY()) <= b.width() / 2f
            } else b.contains(x, y)
            if (ok) return id
        }
        return null
    }

    private fun outside(id: String): Boolean {
        if (id == "stick") return false
        val a = box("stick")
        val b = box(id)
        val d = hypot(a.centerX() - b.centerX(), a.centerY() - b.centerY())
        return d > model.span * m()
    }

    override fun onDraw(canvas: Canvas) {
        if (!::model.isInitialized || width == 0) return
        reach.style = Paint.Style.STROKE
        hot.style = Paint.Style.FILL
        warn.style = Paint.Style.STROKE
        val st = box("stick")
        val rad = model.span * m()
        canvas.drawCircle(st.centerX(), st.centerY(), rad, reach)
        for (id in shown()) {
            val b = box(id)
            if (id == "stick") {
                canvas.drawCircle(b.centerX(), b.centerY(), b.width() / 2f, well)
                canvas.drawCircle(b.centerX() + knobX, b.centerY() + knobY, b.width() * 0.21f, bone)
            } else if (id == "look") {
                canvas.drawRoundRect(b, b.height() / 2f, b.height() / 2f, well)
                val pip = b.width() * 0.12f
                canvas.drawRoundRect(
                    RectF(b.centerX() + lookX - pip, b.top + 8f, b.centerX() + lookX + pip, b.bottom - 8f),
                    pip, pip, bone,
                )
            } else {
                val on = id in down || id in latched
                canvas.drawRoundRect(b, 28f, 28f, if (on) hot else fill)
                ink.color = if (on) 0xFF1A1408.toInt() else 0xFFF3F1EB.toInt()
                ink.textSize = b.height() * 0.28f
                val label = labels[id] ?: id
                canvas.drawText(label, b.centerX(), b.centerY() + ink.textSize * 0.35f, ink)
            }
            if (arranging) {
                val stroke = if (id == model.selected) hot else if (outside(id)) warn else reach
                val prev = stroke.style
                stroke.style = Paint.Style.STROKE
                if (id == "stick") canvas.drawCircle(b.centerX(), b.centerY(), b.width() / 2f, stroke)
                else canvas.drawRoundRect(b, 28f, 28f, stroke)
                stroke.style = prev
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!::model.isInitialized) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val id = hit(event.x, event.y) ?: return false
                active = id
                pointer = event.getPointerId(0)
                if (arranging) {
                    model.selected = id
                    val b = box(id)
                    grabX = event.x - b.centerX()
                    grabY = event.y - b.centerY()
                } else {
                    drive(id, event.x, event.y, true)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val id = active ?: return false
                val idx = event.findPointerIndex(pointer)
                if (idx < 0) return false
                if (arranging) {
                    val w = model.get(id)
                    w.x = ((event.getX(idx) - grabX) / width).coerceIn(0.08f, 0.92f)
                    w.y = ((event.getY(idx) - grabY) / height).coerceIn(0.10f, 0.92f)
                } else {
                    drive(id, event.getX(idx), event.getY(idx), false)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (arranging) onLaidOut()
                else releaseAll()
                active = null
                invalidate()
                return true
            }
        }
        return false
    }

    private fun drive(id: String, x: Float, y: Float, first: Boolean) {
        when (id) {
            "stick" -> {
                val b = box(id)
                val r = b.width() / 2f
                var dx = x - b.centerX()
                var dy = y - b.centerY()
                val mag = hypot(dx, dy)
                if (mag > r && mag > 0f) {
                    dx *= r / mag
                    dy *= r / mag
                }
                knobX = dx * 0.55f
                knobY = dy * 0.55f
                var nx = dx / r
                var ny = -dy / r
                if (abs(nx) < 0.08f) nx = 0f
                if (abs(ny) < 0.08f) ny = 0f
                onStick(nx, ny)
            }
            "look" -> {
                val b = box(id)
                val half = b.width() / 2f
                var nx = ((x - b.centerX()) / half).coerceIn(-1f, 1f)
                if (abs(nx) < 0.06f) nx = 0f
                lookX = nx * half * 0.72f
                onLook(nx)
            }
            "voice" -> if (first) onVoice()
            else -> if (first && isToggle(id)) {
                val on = if (id in latched) {
                    latched.remove(id)
                    false
                } else {
                    latched.add(id)
                    true
                }
                onButton(id, on)
            } else if (first && id !in down) {
                down.add(id)
                onButton(id, true)
            }
        }
    }

    fun releaseAll() {
        if (active == "stick" || knobX != 0f || knobY != 0f) {
            knobX = 0f
            knobY = 0f
            onStick(0f, 0f)
        }
        if (active == "look" || lookX != 0f) {
            lookX = 0f
            onLook(0f)
        }
        for (id in down.toList()) onButton(id, false)
        down.clear()
        active = null
        invalidate()
    }

    fun unlatch(id: String): Boolean {
        val was = latched.remove(id)
        if (was) invalidate()
        return was
    }
}

private class MoveSender(context: Context) {
    private val app = context.applicationContext
    private val thread = HandlerThread("move-osc").apply { start() }
    private val handler = Handler(thread.looper)
    private val socket = DatagramSocket()
    private var lastH = Float.NaN
    private var lastV = Float.NaN
    private var lastLook = Float.NaN
    private var lastStickAt = 0L
    private var closed = false

    fun stick(h: Float, v: Float) {
        val now = SystemClock.uptimeMillis()
        val zero = h == 0f && v == 0f
        if (!zero && now - lastStickAt < 33L && abs(h - lastH) < 0.02f && abs(v - lastV) < 0.02f) return
        lastStickAt = now
        lastH = h
        lastV = v
        send(Osc.float("/input/Horizontal", h))
        send(Osc.float("/input/Vertical", v))
    }

    fun look(v: Float) {
        if (v == lastLook) return
        lastLook = v
        send(Osc.float("/input/LookHorizontal", v))
    }

    fun button(id: String, down: Boolean) {
        val addr = when (id) {
            "jump" -> "/input/Jump"
            "run" -> "/input/Run"
            "left" -> "/input/ComfortLeft"
            "right" -> "/input/ComfortRight"
            else -> return
        }
        send(Osc.int(addr, if (down) 1 else 0))
    }

    fun voice() {
        send(Osc.int("/input/Voice", 1))
        handler.postDelayed({
            if (!closed) send(Osc.int("/input/Voice", 0))
        }, 80)
    }

    fun chat(text: String) {
        val clipped = text.trim().take(144)
        if (clipped.isEmpty()) return
        send(Osc.chatbox(clipped, sendNow = true, notify = true))
        Logger.log("move chatbox ${clipped.length} chars")
    }

    fun custom(path: String, type: String, down: Boolean) {
        if (!path.matches(Regex("^/[A-Za-z0-9_./-]+$"))) {
            Logger.log("ERROR: move custom path rejected")
            return
        }
        val packet = when (type) {
            "f" -> Osc.float(path, if (down) 1f else 0f)
            "b" -> Osc.bool(path, down)
            "t" -> Osc.int(path, if (down) 1 else 0)
            else -> Osc.int(path, if (down) 1 else 0)
        }
        send(packet)
    }

    private fun send(packet: ByteArray) {
        if (closed) return
        handler.post {
            if (closed) return@post
            try {
                val p = app.getSharedPreferences("config", Context.MODE_PRIVATE)
                val ip = p.getString("ip", null)
                if (ip.isNullOrBlank()) {
                    Logger.log("ERROR: move OSC skipped, no target IP")
                    return@post
                }
                val port = p.getInt("port", 9000)
                socket.send(DatagramPacket(packet, packet.size, InetAddress.getByName(ip), port))
            } catch (e: Exception) {
                Logger.log("ERROR: move OSC send failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }

    fun close() {
        closed = true
        handler.post {
            try { socket.close() } catch (_: Exception) {}
            thread.quitSafely()
        }
    }
}
