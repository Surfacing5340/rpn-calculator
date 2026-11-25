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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RpnEngineTest {

    /** Types the given number key by key, as a user would. */
    private fun calc(number: Int): RpnEngine {
        val e = RpnEngine()
        if (number < 0) e.chs()
        number.toString().removePrefix("-").forEach { e.digit(it - '0') }
        return e
    }

    private fun RpnEngine.type(s: String): RpnEngine {
        s.forEach { c ->
            when (c) {
                in '0'..'9' -> digit(c - '0')
                '.' -> decimal()
                '-' -> chs()
                else -> error("bad char $c")
            }
        }
        return this
    }

    // ------------------------------------------------------------ arithmetic

    @Test
    fun addition() {
        val e = calc(2)
        e.enter()
        e.type("3")
        e.add()
        assertEquals(5.0, e.x(), 1e-12)
    }

    @Test
    fun chainedOperations() {
        // (2 + 3) * 4 = 20
        val e = calc(2)
        e.enter()
        e.type("3")
        e.add()
        e.type("4")
        e.multiply()
        assertEquals(20.0, e.x(), 1e-12)
    }

    @Test
    fun division() {
        val e = calc(12)
        e.enter()
        e.type("3")
        e.divide()
        assertEquals(4.0, e.x(), 1e-12)
        assertEquals("4", e.display())
    }

    @Test
    fun subtractionIsNotCommutative() {
        val e = calc(9)
        e.enter()
        e.type("4")
        e.subtract()
        assertEquals(5.0, e.x(), 1e-12)
    }

    @Test
    fun divideByZeroReportsError() {
        val e = calc(1)
        e.enter()
        e.type("0")
        e.divide()
        assertNotNull(e.error)
        assertEquals("Error", e.display())
    }

    @Test
    fun errorClearsOnNextEntry() {
        val e = calc(1)
        e.enter()
        e.type("0")
        e.divide()
        e.type("5")
        assertNull(e.error)
        assertEquals("5", e.display())
    }

    // ----------------------------------------------------------------- entry

    @Test
    fun decimalEntry() {
        val e = calc(0)
        e.decimal()
        e.type("25")
        assertEquals(0.25, e.displayValue(), 1e-12)
    }

    @Test
    fun decimalTwiceIsIgnored() {
        val e = calc(1)
        e.decimal()
        e.decimal()
        e.type("5")
        assertEquals(1.5, e.displayValue(), 1e-12)
    }

    @Test
    fun changeSignWhileTyping() {
        val e = calc(7)
        e.chs()
        assertEquals("-7", e.display())
        e.chs()
        assertEquals("7", e.display())
    }

    @Test
    fun changeSignAfterEnter() {
        val e = calc(7)
        e.enter()
        e.chs()
        assertEquals(-7.0, e.x(), 1e-12)
    }

    @Test
    fun clearXKeepsStack() {
        val e = calc(5)
        e.enter()
        e.type("9")
        e.clx()
        assertEquals(0.0, e.x(), 1e-12)
        assertEquals(5.0, e.y(), 1e-12)
    }

    @Test
    fun enterDuplicatesX() {
        val e = calc(6)
        e.enter()
        assertEquals(6.0, e.x(), 1e-12)
        assertEquals(6.0, e.y(), 1e-12)
    }

    @Test
    fun entryLiftsStackOnlyOnce() {
        val e = calc(8)
        e.enter()
        e.type("123")
        assertEquals(123.0, e.x(), 1e-12)
        assertEquals(8.0, e.y(), 1e-12)
    }

    // ------------------------------------------------------------ stack ops

    @Test
    fun swap() {
        val e = calc(1)
        e.enter()
        e.type("2")
        e.swap()
        assertEquals(1.0, e.x(), 1e-12)
        assertEquals(2.0, e.y(), 1e-12)
    }

    @Test
    fun rollDown() {
        val e = calc(1)
        e.enter()
        e.enter()
        e.type("2")
        e.enter()
        e.type("3")
        // stack before: X=3 Y=2 Z=1 T=1
        e.rollDown()
        assertEquals(2.0, e.x(), 1e-12)
        assertEquals(1.0, e.y(), 1e-12)
        assertEquals(1.0, e.z(), 1e-12)
        assertEquals(3.0, e.t(), 1e-12)
    }

    // -------------------------------------------------------------- unary

    @Test
    fun squareRoot() {
        val e = calc(9)
        e.sqrt()
        assertEquals(3.0, e.x(), 1e-12)
        assertEquals(9.0, e.lastX(), 1e-12)
    }

    @Test
    fun squareRootOfNegativeErrors() {
        val e = calc(4)
        e.chs()
        e.sqrt()
        assertNotNull(e.error)
    }

    @Test
    fun reciprocal() {
        val e = calc(4)
        e.reciprocal()
        assertEquals(0.25, e.x(), 1e-12)
    }

    @Test
    fun reciprocalOfZeroErrors() {
        val e = calc(0)
        e.reciprocal()
        assertNotNull(e.error)
    }

    @Test
    fun integerPower() {
        val e = calc(2)
        e.enter()
        e.type("10")
        e.power()
        assertEquals(1024.0, e.x(), 1e-9)
    }

    // ------------------------------------------------------------- percent

    @Test
    fun percentOfBase() {
        // 200 ENTER 10 % -> 20
        val e = calc(200)
        e.enter()
        e.type("10")
        e.percent()
        assertEquals(20.0, e.x(), 1e-12)
        assertEquals(200.0, e.y(), 1e-12)
    }

    @Test
    fun deltaPercent() {
        // 100 ENTER 120 D% -> +20
        val e = calc(100)
        e.enter()
        e.type("120")
        e.deltaPercent()
        assertEquals(20.0, e.x(), 1e-12)
    }

    @Test
    fun percentTotal() {
        // 25 ENTER 200 %T -> 12.5
        val e = calc(25)
        e.enter()
        e.type("200")
        e.percentTotal()
        assertEquals(12.5, e.x(), 1e-12)
    }

    // ---------------------------------------------------------- registers

    @Test
    fun storeAndRecall() {
        val e = calc(42)
        e.beginStore()
        e.digit(3)
        assertEquals(42.0, e.registers[3], 1e-12)
        e.clx()
        assertEquals(0.0, e.x(), 1e-12)
        e.beginRecall()
        e.digit(3)
        assertEquals(42.0, e.x(), 1e-12)
    }

    @Test
    fun recallLiftsStack() {
        val e = calc(7)
        e.beginStore()
        e.digit(1)
        e.clx()
        e.type("5")
        e.beginRecall()
        e.digit(1)
        assertEquals(7.0, e.x(), 1e-12)
        assertEquals(5.0, e.y(), 1e-12)
    }

    // ---------------------------------------------------------------- TVM

    @Test
    fun solveFutureValue() {
        // 1000 at 5% for 10 periods, no payment -> -1628.894627
        val e = calc(1000)
        e.tvm(RpnEngine.TvmKey.PV)
        e.type("5")
        e.tvm(RpnEngine.TvmKey.I)
        e.type("10")
        e.tvm(RpnEngine.TvmKey.N)
        e.type("0")
        e.tvm(RpnEngine.TvmKey.PMT)
        e.tvm(RpnEngine.TvmKey.FV)
        assertEquals(-1628.8946268, e.x(), 1e-5)
        assertEquals("-1628.894627", e.display())
    }

    @Test
    fun solvePayment() {
        // 200000 loan, 0.5%/month, 360 months
        val e = calc(200000)
        e.tvm(RpnEngine.TvmKey.PV)
        e.type("0.5")
        e.tvm(RpnEngine.TvmKey.I)
        e.type("360")
        e.tvm(RpnEngine.TvmKey.N)
        e.type("0")
        e.tvm(RpnEngine.TvmKey.FV)
        e.tvm(RpnEngine.TvmKey.PMT)
        assertEquals(-1199.10, e.x(), 0.01)
    }

    @Test
    fun solveInterestRate() {
        // 1000 doubles in 12 periods -> 5.9463 %
        val e = calc(1000)
        e.tvm(RpnEngine.TvmKey.PV)
        e.type("0")
        e.tvm(RpnEngine.TvmKey.PMT)
        e.type("2000")
        e.chs()
        e.tvm(RpnEngine.TvmKey.FV)
        e.type("12")
        e.tvm(RpnEngine.TvmKey.N)
        e.tvm(RpnEngine.TvmKey.I)
        assertEquals(5.946309, e.x(), 1e-4)
    }

    @Test
    fun solvePeriods() {
        // 1000 -> 2000 at 5%: n = 14.2067
        val e = calc(1000)
        e.tvm(RpnEngine.TvmKey.PV)
        e.type("5")
        e.tvm(RpnEngine.TvmKey.I)
        e.type("0")
        e.tvm(RpnEngine.TvmKey.PMT)
        e.type("2000")
        e.chs()
        e.tvm(RpnEngine.TvmKey.FV)
        e.tvm(RpnEngine.TvmKey.N)
        assertEquals(14.2067, e.x(), 1e-3)
    }

    @Test
    fun solvePresentValue() {
        // receive 1000 in 10 periods at 5% -> -613.9133
        val e = calc(0)
        e.tvm(RpnEngine.TvmKey.PMT)
        e.type("5")
        e.tvm(RpnEngine.TvmKey.I)
        e.type("10")
        e.tvm(RpnEngine.TvmKey.N)
        e.type("1000")
        e.tvm(RpnEngine.TvmKey.FV)
        e.tvm(RpnEngine.TvmKey.PV)
        assertEquals(-613.9133, e.x(), 1e-3)
    }

    // ------------------------------------------------------------ formatting

    @Test
    fun formatsTenSignificantDigits() {
        assertEquals("0.3333333333", RpnEngine.format(1.0 / 3.0))
        assertEquals("1.5", RpnEngine.format(1.5))
        assertEquals("0", RpnEngine.format(0.0))
        assertEquals("-2.25", RpnEngine.format(-2.25))
        assertEquals("1 E+12", RpnEngine.format(1e12))
        assertEquals("1.234567891 E-10", RpnEngine.format(1.2345678912e-10))
    }

    @Test
    fun restoresSnapshot() {
        val e = calc(11)
        e.beginStore()
        e.digit(2)
        e.enter()
        e.type("4")
        e.add()
        val snap = e.snapshot()
        val f = RpnEngine()
        f.restore(snap)
        assertEquals(e.x(), f.x(), 1e-12)
        assertEquals(e.y(), f.y(), 1e-12)
        assertEquals(11.0, f.registers[2], 1e-12)
        assertTrue(f.display().isNotEmpty())
    }
}
