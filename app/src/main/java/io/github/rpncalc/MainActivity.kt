/*
 * Copyright (C) 2026 RPN Calculator contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.rpncalc

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var engine: RpnEngine
    private lateinit var tvDisplay: TextView
    private lateinit var tvStack: TextView
    private lateinit var tvFlags: TextView

    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine = RpnEngine()

        val root = buildUi()
        setContentView(root)
        applyInsets(root)

        restoreState()
        refresh()
    }

    // -------------------------------------------------------------------- UI

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D1117"))
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        }

        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0A0E13"))
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        }

        tvFlags = TextView(this).apply {
            id = R.id.flags
            setTextColor(Color.parseColor("#5C7A94"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.START
        }

        tvStack = TextView(this).apply {
            id = R.id.stack_levels
            setTextColor(Color.parseColor("#4E6E88"))
            textSize = 14f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.END
            maxLines = 3
        }

        tvDisplay = TextView(this).apply {
            id = R.id.display
            setTextColor(Color.parseColor("#E8F1F8"))
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.END
            maxLines = 1
            if (Build.VERSION.SDK_INT >= 26) {
                setAutoSizeTextTypeUniformWithConfiguration(18, 52, 2, TypedValue.COMPLEX_UNIT_SP)
            } else {
                textSize = 36f
            }
            setOnLongClickListener {
                engine.clx()
                refresh()
                true
            }
        }

        screen.addView(tvFlags, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        screen.addView(tvStack, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        screen.addView(tvDisplay, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4f)
            bottomMargin = dp(6f)
        })

        root.addView(screen, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val grid = GridLayout(this).apply {
            columnCount = 5
            rowCount = KEY_ROWS.size
            setPadding(0, dp(6f), 0, 0)
        }

        KEY_ROWS.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { colIndex, key ->
                val b = makeButton(key)
                val colSpec = GridLayout.spec(colIndex, 1, 1f)
                val rowSpec = GridLayout.spec(rowIndex, key.rowSpan, 1f)
                grid.addView(b, GridLayout.LayoutParams(rowSpec, colSpec).apply {
                    width = 0
                    height = 0
                    setMargins(dp(3f), dp(3f), dp(3f), dp(3f))
                })
            }
        }

        root.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private fun makeButton(key: Key): Button = Button(this).apply {
        text = key.label
        isAllCaps = false
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = key.textSize
        setTextColor(Color.parseColor("#EAF2F8"))
        background = resources.getDrawable(key.backgroundRes, theme)
        backgroundTintList = ColorStateList.valueOf(Color.parseColor(key.color))
        minWidth = 0
        minHeight = 0
        minimumWidth = 0
        minimumHeight = 0
        setPadding(0, 0, 0, 0)
        stateListAnimator = null
        contentDescription = key.description ?: key.label
        setOnClickListener { onKey(key) }
        setOnLongClickListener {
            if (key.longAction == null) return@setOnLongClickListener false
            key.longAction()
            refresh()
            true
        }
    }

    private fun applyInsets(root: View) {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            root.setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(dp(8f) + bars.left, dp(8f) + bars.top, dp(8f) + bars.right, dp(8f) + bars.bottom)
                insets
            }
        }
        root.requestApplyInsets()
    }

    // ------------------------------------------------------------------ input

    private fun onKey(key: Key) {
        when (key.action) {
            Action.DIGIT -> engine.digit(key.digit)
            Action.DECIMAL -> engine.decimal()
            Action.ENTER -> engine.enter()
            Action.CHS -> engine.chs()
            Action.CLX -> engine.clx()
            Action.ADD -> engine.add()
            Action.SUBTRACT -> engine.subtract()
            Action.MULTIPLY -> engine.multiply()
            Action.DIVIDE -> engine.divide()
            Action.SQRT -> engine.sqrt()
            Action.RECIPROCAL -> engine.reciprocal()
            Action.POWER -> engine.power()
            Action.PERCENT -> engine.percent()
            Action.DELTA_PERCENT -> engine.deltaPercent()
            Action.ROLL_DOWN -> engine.rollDown()
            Action.SWAP -> engine.swap()
            Action.STORE -> engine.beginStore()
            Action.RECALL -> engine.beginRecall()
            Action.LAST_X -> engine.recallLastX()
            Action.TVM_N -> engine.tvm(RpnEngine.TvmKey.N)
            Action.TVM_I -> engine.tvm(RpnEngine.TvmKey.I)
            Action.TVM_PV -> engine.tvm(RpnEngine.TvmKey.PV)
            Action.TVM_PMT -> engine.tvm(RpnEngine.TvmKey.PMT)
            Action.TVM_FV -> engine.tvm(RpnEngine.TvmKey.FV)
        }
        refresh()
    }

    // ----------------------------------------------------------------- render

    private fun refresh() {
        val err = engine.error
        tvDisplay.text = if (err != null) "Error" else engine.display()
        tvDisplay.setTextColor(Color.parseColor(if (err != null) "#FF8A65" else "#E8F1F8"))

        val y = RpnEngine.format(engine.y())
        val z = RpnEngine.format(engine.z())
        val t = RpnEngine.format(engine.t())
        tvStack.text = getString(R.string.stack_levels, y, z, t)

        val flags = mutableListOf<String>()
        when (engine.pending) {
            RpnEngine.Pending.STO -> flags.add(getString(R.string.flag_store))
            RpnEngine.Pending.RCL -> flags.add(getString(R.string.flag_recall))
            RpnEngine.Pending.NONE -> Unit
        }
        if (engine.entering) flags.add(getString(R.string.flag_typing))
        if (engine.registers.any { it != 0.0 }) flags.add(getString(R.string.flag_registers))
        tvFlags.text = if (err != null) err else flags.joinToString(getString(R.string.flag_separator))
    }

    // ------------------------------------------------------------------ state

    override fun onPause() {
        super.onPause()
        saveState()
    }

    private fun saveState() {
        val snap = engine.snapshot()
        prefs.edit().putString(KEY_STATE, snap.joinToString(",")).apply()
    }

    private fun restoreState() {
        val raw = prefs.getString(KEY_STATE, null) ?: return
        val values = raw.split(',').mapNotNull { it.toDoubleOrNull() }
        if (values.size == engine.snapshot().size) engine.restore(values)
    }

    // ------------------------------------------------------------------ keys

    private enum class Action {
        DIGIT, DECIMAL, ENTER, CHS, CLX, ADD, SUBTRACT, MULTIPLY, DIVIDE,
        SQRT, RECIPROCAL, POWER, PERCENT, DELTA_PERCENT, ROLL_DOWN, SWAP,
        STORE, RECALL, LAST_X, TVM_N, TVM_I, TVM_PV, TVM_PMT, TVM_FV
    }

    private class Key(
        val label: String,
        val action: Action,
        val digit: Int = -1,
        val color: String = "#1C2733",
        val textSize: Float = 18f,
        val rowSpan: Int = 1,
        val description: String? = null,
        val longAction: (() -> Unit)? = null,
        val backgroundRes: Int = R.drawable.key_background
    )

    private val KEY_ROWS: List<List<Key>> = listOf(
        listOf(
            Key("STO", Action.STORE, color = "#243444", description = "Store"),
            Key("RCL", Action.RECALL, color = "#243444", description = "Recall"),
            Key("x⇄y", Action.SWAP, color = "#243444", description = "Swap X and Y"),
            Key("R↓", Action.ROLL_DOWN, color = "#243444", description = "Roll stack down"),
            Key("CLx", Action.CLX, color = "#3A2A2A", description = "Clear X")
        ),
        listOf(
            Key("√x", Action.SQRT, color = "#2A3A46"),
            Key("1/x", Action.RECIPROCAL, color = "#2A3A46"),
            Key("yˣ", Action.POWER, color = "#2A3A46", description = "Y to the power X"),
            Key("%", Action.PERCENT, color = "#2A3A46", longAction = { engine.percentTotal() }),
            Key("Δ%", Action.DELTA_PERCENT, color = "#2A3A46", description = "Percent change")
        ),
        listOf(
            Key("7", Action.DIGIT, 7, textSize = 22f),
            Key("8", Action.DIGIT, 8, textSize = 22f),
            Key("9", Action.DIGIT, 9, textSize = 22f),
            Key("÷", Action.DIVIDE, color = "#1F4E6B", textSize = 24f),
            Key("ENTER", Action.ENTER, color = "#8A5A12", textSize = 15f, rowSpan = 3, description = "Enter")
        ),
        listOf(
            Key("4", Action.DIGIT, 4, textSize = 22f),
            Key("5", Action.DIGIT, 5, textSize = 22f),
            Key("6", Action.DIGIT, 6, textSize = 22f),
            Key("×", Action.MULTIPLY, color = "#1F4E6B", textSize = 24f)
        ),
        listOf(
            Key("1", Action.DIGIT, 1, textSize = 22f),
            Key("2", Action.DIGIT, 2, textSize = 22f),
            Key("3", Action.DIGIT, 3, textSize = 22f),
            Key("−", Action.SUBTRACT, color = "#1F4E6B", textSize = 24f)
        ),
        listOf(
            Key("0", Action.DIGIT, 0, textSize = 22f),
            Key(".", Action.DECIMAL, textSize = 22f),
            Key("CHS", Action.CHS, color = "#2A3A46", description = "Change sign"),
            Key("+", Action.ADD, color = "#1F4E6B", textSize = 24f),
            Key("LSTx", Action.LAST_X, color = "#243444", textSize = 14f, description = "Last X")
        ),
        listOf(
            Key("n", Action.TVM_N, color = "#4A3A66", textSize = 20f, description = "Number of periods"),
            Key("i", Action.TVM_I, color = "#4A3A66", textSize = 20f, description = "Interest rate"),
            Key("PV", Action.TVM_PV, color = "#4A3A66", textSize = 18f, description = "Present value"),
            Key("PMT", Action.TVM_PMT, color = "#4A3A66", textSize = 18f, description = "Payment"),
            Key("FV", Action.TVM_FV, color = "#4A3A66", textSize = 18f, description = "Future value")
        )
    )

    companion object {
        private const val PREFS = "rpn_state"
        private const val KEY_STATE = "stack"
    }
}
