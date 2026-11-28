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
import android.content.res.Configuration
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
            visibility = View.INVISIBLE
            setTextColor(Color.parseColor("#5C7A94"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.START
        }

        tvDisplay = TextView(this).apply {
            id = R.id.display
            setTextColor(Color.parseColor("#E8F1F8"))
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.BOTTOM or Gravity.END
            maxLines = 1
            if (Build.VERSION.SDK_INT >= 26) {
                setAutoSizeTextTypeUniformWithConfiguration(24, 88, 2, TypedValue.COMPLEX_UNIT_SP)
            } else {
                textSize = 48f
            }
            setOnLongClickListener {
                engine.clx()
                refresh()
                true
            }
        }

        screen.addView(tvFlags, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        // The panel takes the height the removed Y/Z/T readout used to occupy, so the
        // keypad keeps its original key size while the number itself gets bigger.
        screen.addView(tvDisplay, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52f)).apply {
            topMargin = dp(2f)
            bottomMargin = dp(6f)
        })

        root.addView(screen, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        addKeypad(root)
        return root
    }

    private fun isLandscape(): Boolean =
        resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun addKeypad(root: LinearLayout) {
        val keypad = if (isLandscape()) buildLandscapeKeypad() else buildPortraitKeypad()
        root.addView(keypad, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    private fun cellParams(rowSpec: GridLayout.Spec, colSpec: GridLayout.Spec) =
        GridLayout.LayoutParams(rowSpec, colSpec).apply {
            width = 0
            height = 0
            setMargins(dp(3f), dp(3f), dp(3f), dp(3f))
        }

    /** Five columns, seven rows; the first two and the last row are half height. */
    private fun buildPortraitKeypad(): View {
        val grid = GridLayout(this).apply {
            columnCount = 5
            rowCount = KEY_ROWS.size
            setPadding(0, dp(6f), 0, 0)
        }
        KEY_ROWS.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { colIndex, key ->
                val rowWeight = PORTRAIT_ROW_WEIGHTS
                    .copyOfRange(rowIndex, rowIndex + key.rowSpan).sum()
                grid.addView(
                    makeButton(key),
                    cellParams(
                        GridLayout.spec(rowIndex, key.rowSpan, rowWeight),
                        GridLayout.spec(colIndex, 1, 1f)
                    )
                )
            }
        }
        return grid
    }

    /**
     * Landscape: a function panel on the left (three columns, five rows) and the key block
     * on the right (four columns of digits, then ENTER at 2/3 of a column width with CLx
     * immediately to its right). Columns are half the width they have in portrait, and the
     * four rows replace seven, so each key ends up roughly twice as tall.
     */
    private fun buildLandscapeKeypad(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6f), 0, 0)
        }

        val functions = GridLayout(this).apply {
            columnCount = 3
            rowCount = LANDSCAPE_FUNCTIONS.size
        }
        LANDSCAPE_FUNCTIONS.forEachIndexed { r, keys ->
            keys.forEachIndexed { c, key ->
                functions.addView(
                    makeButton(key, centered = true),
                    cellParams(GridLayout.spec(r, 1, 1f), GridLayout.spec(c, 1, 1f))
                )
            }
        }
        row.addView(functions, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, LANDSCAPE_FUNCTION_WEIGHT))

        val main = GridLayout(this).apply {
            columnCount = 6
            rowCount = 4
        }
        LANDSCAPE_MAIN.forEachIndexed { r, keys ->
            keys.forEachIndexed { c, key ->
                main.addView(
                    makeButton(key, centered = true),
                    cellParams(
                        GridLayout.spec(r, 1, 1f),
                        GridLayout.spec(c, 1, LANDSCAPE_COLUMN_WEIGHTS[c])
                    )
                )
            }
        }
        // ENTER keeps its three-row height and takes 2/3 of a column; CLx sits beside it.
        main.addView(
            makeButton(keyFor(Action.ENTER), centered = true),
            cellParams(
                GridLayout.spec(0, 3, 3f),
                GridLayout.spec(4, 1, ENTER_COLUMN_WEIGHT)
            )
        )
        main.addView(
            makeButton(keyFor(Action.CLX), centered = true),
            cellParams(
                GridLayout.spec(0, 3, 3f),
                GridLayout.spec(5, 1, 1f)
            )
        )
        row.addView(main, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, LANDSCAPE_MAIN_WEIGHT))
        return row
    }

    private fun keyFor(action: Action, digit: Int = -1): Key =
        KEY_ROWS.flatten().first { it.action == action && it.digit == digit }

    private fun makeButton(key: Key, centered: Boolean = false): Button = Button(this).apply {
        text = key.label
        if (centered) gravity = Gravity.CENTER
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

        // The top of the screen shows only the value being entered or the result.
        // The single exception is a modal prompt (STO/RCL waiting for a digit) or an
        // error message, both of which are hidden again as soon as they no longer apply.
        val prompt = when (engine.pending) {
            RpnEngine.Pending.STO -> getString(R.string.flag_store)
            RpnEngine.Pending.RCL -> getString(R.string.flag_recall)
            RpnEngine.Pending.NONE -> null
        }
        val line = err ?: prompt
        tvFlags.text = line ?: ""
        // INVISIBLE, not GONE: the line keeps its height so the keypad never shifts.
        tvFlags.visibility = if (line == null) View.INVISIBLE else View.VISIBLE
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val root = buildUi()
        setContentView(root)
        applyInsets(root)
        refresh()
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
            Key("LSTx", Action.LAST_X, color = "#243444", textSize = 14f, description = "Last X")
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
            Key("CLx", Action.CLX, color = "#3A2A2A", description = "Clear X")
        ),
        listOf(
            Key("n", Action.TVM_N, color = "#4A3A66", textSize = 20f, description = "Number of periods"),
            Key("i", Action.TVM_I, color = "#4A3A66", textSize = 20f, description = "Interest rate"),
            Key("PV", Action.TVM_PV, color = "#4A3A66", textSize = 18f, description = "Present value"),
            Key("PMT", Action.TVM_PMT, color = "#4A3A66", textSize = 18f, description = "Payment"),
            Key("FV", Action.TVM_FV, color = "#4A3A66", textSize = 18f, description = "Future value")
        )
    )

    /** Portrait row weights: the two function rows and the bottom row are half height. */
    private val PORTRAIT_ROW_WEIGHTS = floatArrayOf(0.5f, 0.5f, 1f, 1f, 1f, 1f, 0.5f)

    /**
     * Landscape column weights, in half-portrait-column units: four digit columns of 1,
     * ENTER at 2/3 of a full column (1.333) and CLx at 1.
     */
    private val LANDSCAPE_COLUMN_WEIGHTS = floatArrayOf(1f, 1f, 1f, 1f, 1.3333f, 1f)
    private val ENTER_COLUMN_WEIGHT = 1.3333f

    /** Left panel 3.667 units for three columns, key block 6.333 units. */
    private val LANDSCAPE_FUNCTION_WEIGHT = 3.6667f
    private val LANDSCAPE_MAIN_WEIGHT = 6.3333f

    /** Everything that is not a digit or an operator: rows 1-2 plus the TVM row. */
    private val LANDSCAPE_FUNCTIONS: List<List<Key>> = listOf(
        listOf(Action.STORE, Action.RECALL, Action.SWAP),
        listOf(Action.ROLL_DOWN, Action.LAST_X, Action.SQRT),
        listOf(Action.RECIPROCAL, Action.POWER, Action.PERCENT),
        listOf(Action.DELTA_PERCENT, Action.TVM_N, Action.TVM_I),
        listOf(Action.TVM_PV, Action.TVM_PMT, Action.TVM_FV)
    ).map { actions -> actions.map { keyFor(it) } }

    /** The four numeric/operator rows; ENTER and CLx are added separately. */
    private val LANDSCAPE_MAIN: List<List<Key>> = listOf(
        listOf(7, 8, 9).map { keyFor(Action.DIGIT, it) } + keyFor(Action.DIVIDE),
        listOf(4, 5, 6).map { keyFor(Action.DIGIT, it) } + keyFor(Action.MULTIPLY),
        listOf(1, 2, 3).map { keyFor(Action.DIGIT, it) } + keyFor(Action.SUBTRACT),
        listOf(0).map { keyFor(Action.DIGIT, it) } + listOf(
            keyFor(Action.DECIMAL), keyFor(Action.CHS), keyFor(Action.ADD)
        )
    )

    companion object {
        private const val PREFS = "rpn_state"
        private const val KEY_STATE = "stack"
    }
}
