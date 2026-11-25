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

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/** The four-level RPN stack. Index 0 = X, 1 = Y, 2 = Z, 3 = T. */
class RpnEngine {

    private val stack = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
    private val entry = StringBuilder()
    /** The value stored in the LAST X register. */
    private var lastX = 0.0
    /** Memory registers 0..9. */
    val registers = doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)

    // ---- Time value of money registers ----
    var tvmN = 0.0
    var tvmI = 0.0
    var tvmPv = 0.0
    var tvmPmt = 0.0
    var tvmFv = 0.0

    /** True when a STO/RCL or TVM prefix is awaiting its argument. */
    var pending: Pending = Pending.NONE
        private set

    /** True while the user is typing a number. */
    var entering: Boolean = false
        private set

    /** True when the next digit entry should lift the stack. */
    private var liftEnabled = true

    /** Last error message, if any; cleared on the next successful operation. */
    var error: String? = null
        private set

    enum class Pending { NONE, STO, RCL }

    // ---------------------------------------------------------------- display

    fun x(): Double = if (entering) parseEntry() else stack[0]
    fun y(): Double = stack[1]
    fun z(): Double = stack[2]
    fun t(): Double = stack[3]

    /** Text for the main display line. */
    fun display(): String {
        if (entering) return entry.toString().ifEmpty { "0" }
        return format(stack[0])
    }

    fun displayValue(): Double = if (entering) parseEntry() else stack[0]

    // ------------------------------------------------------------------ entry

    fun digit(d: Int) {
        require(d in 0..9)
        if (pending != Pending.NONE) {
            applyPending(d)
            return
        }
        clearError()
        if (!entering) startEntry()
        if (entry.length >= MAX_ENTRY_DIGITS) return
        entry.append('0' + d)
    }

    fun decimal() {
        if (pending != Pending.NONE) {
            applyPending(-1)
            return
        }
        clearError()
        if (!entering) {
            startEntry()
            entry.append("0.")
            return
        }
        if (!entry.contains('.')) entry.append('.')
    }

    private fun startEntry() {
        if (liftEnabled) push()
        entry.setLength(0)
        entering = true
    }

    fun enter() {
        clearPending()
        clearError()
        if (entering) {
            stack[0] = parseEntry()
            lastX = stack[0]
            entering = false
        }
        // ENTER always duplicates X into Y; the next digit replaces X.
        lastX = stack[0]
        push()
        stack[0] = stack[1]
        liftEnabled = false
    }

    fun chs() {
        if (pending != Pending.NONE) {
            applyPending(-1)
            return
        }
        clearError()
        if (entering) {
            val s = entry.toString()
            if (s.startsWith("-")) entry.deleteCharAt(0) else entry.insert(0, '-')
            return
        }
        stack[0] = -stack[0]
    }

    fun clx() {
        clearPending()
        clearError()
        entering = false
        entry.setLength(0)
        stack[0] = 0.0
        liftEnabled = false
    }

    // ------------------------------------------------------------ arithmetic

    fun add() = binary { a, b -> a + b }
    fun subtract() = binary { a, b -> a - b }
    fun multiply() = binary { a, b -> a * b }
    fun divide() = binary { a, b ->
        if (b == 0.0) doubleError("Divide by zero") else a / b
    }

    fun sqrt() = unary { v -> if (v < 0) doubleError("Square root of negative") else Math.sqrt(v) }

    fun reciprocal() = unary { v -> if (v == 0.0) doubleError("Divide by zero") else 1.0 / v }

    fun power() {
        val yv = y()
        val xv = displayValue()
        finishEntry()
        lastX = xv
        val r = when {
            xv == 0.0 && yv <= 0.0 -> doubleError("Invalid y^x")
            yv < 0.0 && abs(xv - Math.rint(xv)) > 1e-12 -> doubleError("Invalid y^x")
            else -> yv.pow(xv)
        }
        dropInto(r)
    }

    /** HP-style percent: replaces X with Y * X / 100, leaving Y in place. */
    fun percent() {
        val yv = y()
        val xv = displayValue()
        finishEntry()
        lastX = xv
        stack[0] = yv * xv / 100.0
        liftEnabled = true
    }

    /** Delta percent: (X - Y) / Y * 100. */
    fun deltaPercent() {
        val yv = y()
        val xv = displayValue()
        finishEntry()
        lastX = xv
        if (yv == 0.0) {
            doubleError("Divide by zero")
            return
        }
        dropInto((xv - yv) / yv * 100.0)
    }

    /** Percent of total: 100 * Y / X. */
    fun percentTotal() {
        val yv = y()
        val xv = displayValue()
        finishEntry()
        lastX = xv
        if (xv == 0.0) {
            doubleError("Divide by zero")
            return
        }
        dropInto(100.0 * yv / xv)
    }

    fun rollDown() {
        finishEntry()
        val x0 = stack[0]
        stack[0] = stack[1]
        stack[1] = stack[2]
        stack[2] = stack[3]
        stack[3] = x0
        liftEnabled = true
    }

    fun swap() {
        finishEntry()
        val tmp = stack[1]
        stack[1] = stack[0]
        stack[0] = tmp
        liftEnabled = true
    }

    fun lastX(): Double = lastX

    /** Pushes the LAST X register onto the stack. */
    fun recallLastX() {
        clearError()
        finishEntry()
        if (liftEnabled) push()
        stack[0] = lastX
        liftEnabled = true
    }

    // -------------------------------------------------------------- registers

    fun store(register: Int) {
        if (entering) {
            stack[0] = parseEntry()
            entering = false
        }
        registers[register.coerceIn(0, 9)] = stack[0]
        clearError()
        liftEnabled = true
    }

    fun recall(register: Int) {
        clearError()
        val wasEntering = entering
        finishEntry()
        if (wasEntering || liftEnabled) push()
        stack[0] = registers[register.coerceIn(0, 9)]
        liftEnabled = true
    }

    // ------------------------------------------------------------- financial

    /** Stores the displayed value into a TVM register, or solves for it. */
    fun tvm(key: TvmKey) {
        val value = displayValue()
        val wasEntering = entering
        finishEntry()
        clearError()
        when (key) {
            TvmKey.N -> if (wasEntering) tvmN = value else solveN()
            TvmKey.I -> if (wasEntering) tvmI = value / 100.0 else solveI()
            TvmKey.PV -> if (wasEntering) tvmPv = value else solvePv()
            TvmKey.PMT -> if (wasEntering) tvmPmt = value else solvePmt()
            TvmKey.FV -> if (wasEntering) tvmFv = value else solveFv()
        }
        liftEnabled = true
    }

    enum class TvmKey { N, I, PV, PMT, FV }

    private fun solveFv() {
        if (tvmI == 0.0) {
            stack[0] = -(tvmPv + tvmPmt * tvmN)
        } else {
            val f = (1 + tvmI).pow(tvmN)
            stack[0] = -(tvmPv * f + tvmPmt * (f - 1) / tvmI)
        }
        entering = false
    }

    private fun solvePv() {
        if (tvmI == 0.0) {
            stack[0] = -(tvmFv + tvmPmt * tvmN)
        } else {
            val f = (1 + tvmI).pow(tvmN)
            stack[0] = -(tvmFv + tvmPmt * (f - 1) / tvmI) / f
        }
        entering = false
    }

    private fun solvePmt() {
        if (tvmI == 0.0) {
            if (tvmN == 0.0) { doubleError("No solution"); return }
            stack[0] = -(tvmPv + tvmFv) / tvmN
        } else {
            val f = (1 + tvmI).pow(tvmN)
            stack[0] = -(tvmPv * f + tvmFv) * tvmI / (f - 1)
        }
        entering = false
    }

    private fun solveN() {
        if (tvmI == 0.0) {
            if (tvmPmt == 0.0) { doubleError("No solution"); return }
            stack[0] = -(tvmPv + tvmFv) / tvmPmt
        } else {
            val a = tvmPmt / tvmI
            val num = a - tvmFv
            val den = a + tvmPv
            if (num / den <= 0) { doubleError("No solution"); return }
            stack[0] = ln(num / den) / ln(1 + tvmI)
        }
        entering = false
    }

    private fun solveI() {
        val f = { i: Double ->
            if (i == 0.0) tvmPv + tvmPmt * tvmN + tvmFv
            else {
                val g = (1 + i).pow(tvmN)
                tvmPv * g + tvmPmt * (g - 1) / i + tvmFv
            }
        }
        val root = bracketAndBisect(f, -0.9999, 100.0)
        if (root == null) doubleError("No solution") else stack[0] = root * 100.0
        entering = false
    }

    // --------------------------------------------------------------- helpers

    private inline fun binary(op: (y: Double, x: Double) -> Double) {
        val yv = y()
        val xv = displayValue()
        finishEntry()
        lastX = xv
        dropInto(op(yv, xv))
    }

    private inline fun unary(op: (x: Double) -> Double) {
        val xv = displayValue()
        finishEntry()
        lastX = xv
        stack[0] = op(xv)
        liftEnabled = true
    }

    /** After a binary operation the stack drops: T is duplicated. */
    private fun dropInto(result: Double) {
        stack[3] = stack[2]
        stack[2] = stack[1]
        stack[1] = stack[0]
        stack[0] = result
        entering = false
        entry.setLength(0)
        liftEnabled = true
    }

    private fun push() {
        stack[3] = stack[2]
        stack[2] = stack[1]
        stack[1] = stack[0]
    }

    private fun finishEntry() {
        if (entering) {
            stack[0] = parseEntry()
            entering = false
            liftEnabled = true
        }
        entry.setLength(0)
    }

    private fun parseEntry(): Double = entry.toString().toDoubleOrNull() ?: 0.0

    private fun applyPending(digit: Int) {
        val what = pending
        clearPending()
        when (what) {
            Pending.STO -> store(digit)
            Pending.RCL -> recall(digit)
            Pending.NONE -> Unit
        }
    }

    fun beginStore() { pending = Pending.STO; liftEnabled = false }
    fun beginRecall() { pending = Pending.RCL; liftEnabled = false }

    private fun clearPending() { pending = Pending.NONE }
    private fun clearError() { error = null }

    private fun doubleError(msg: String): Double {
        error = msg
        entering = false
        entry.setLength(0)
        return Double.NaN
    }

    /** Persistable snapshot, used to restore state after the app is recreated. */
    fun snapshot(): List<Double> = listOf(
        stack[0], stack[1], stack[2], stack[3], lastX,
        tvmN, tvmI, tvmPv, tvmPmt, tvmFv
    ) + registers.toList()

    fun restore(values: List<Double>) {
        if (values.size != snapshot().size) return
        for (i in 0 until 4) stack[i] = values[i]
        lastX = values[4]
        tvmN = values[5]; tvmI = values[6]; tvmPv = values[7]; tvmPmt = values[8]; tvmFv = values[9]
        for (i in 0 until 10) registers[i] = values[10 + i]
        entering = false
        entry.setLength(0)
        liftEnabled = true
    }

    companion object {
        const val MAX_ENTRY_DIGITS = 15
        private val MC = MathContext(10, RoundingMode.HALF_UP)

        /** Formats a value the way a financial calculator would: max 10 significant digits. */
        fun format(v: Double): String {
            if (v.isNaN()) return "Error"
            if (v.isInfinite()) return if (v > 0) "∞" else "-∞"
            if (v == 0.0) return "0"
            val a = abs(v)
            if (a >= 1e10 || a < 1e-9) {
                var s = BigDecimal(v, MC).round(MC).toString()
                if (s.contains('E')) {
                    val parts = s.split('E')
                    val mantissa = trimZeros(parts[0])
                    val exp = parts[1].toInt()
                    return mantissa + " E" + (if (exp >= 0) "+" else "-") + abs(exp).toString().padStart(2, '0')
                }
                return s
            }
            val bd = BigDecimal(v, MC).round(MC).stripTrailingZeros()
            return trimZeros(bd.toPlainString())
        }

        private fun trimZeros(s: String): String {
            if (!s.contains('.')) return s
            var out = s.trimEnd('0')
            if (out.endsWith('.')) out = out.dropLast(1)
            return out.ifEmpty { "0" }
        }

        /** Finds a bracketing interval by scanning, then bisects. */
        internal fun bracketAndBisect(f: (Double) -> Double, lo: Double, hi: Double): Double? {
            val steps = 4000
            var prevX = lo
            var prevF = f(lo)
            if (prevF.isNaN() || prevF.isInfinite()) prevF = Double.NaN
            var step = (hi - lo) / steps
            var i = 1
            while (i <= steps) {
                val x = lo + step * i
                var fx = f(x)
                if (fx.isNaN() || fx.isInfinite()) fx = Double.NaN
                if (!prevF.isNaN() && !fx.isNaN() && prevF == 0.0) return prevX
                if (!prevF.isNaN() && !fx.isNaN() && prevF * fx < 0) {
                    return bisect(f, prevX, x)
                }
                if (!fx.isNaN()) { prevX = x; prevF = fx }
                i++
            }
            return null
        }

        private fun bisect(f: (Double) -> Double, a0: Double, b0: Double): Double? {
            var a = a0
            var b = b0
            var fa = f(a)
            repeat(200) {
                val m = (a + b) / 2
                val fm = f(m)
                if (fm == 0.0 || abs(b - a) < 1e-12 * maxOf(1.0, abs(m))) return m
                if (fa * fm < 0) { b = m } else { a = m; fa = fm }
            }
            return (a + b) / 2
        }
    }
}
