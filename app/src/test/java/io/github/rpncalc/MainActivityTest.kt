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

import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Drives the real activity: the keypad is built programmatically, so these tests are the only
 * thing that proves the UI inflates and that keys are wired to the engine.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTest {

    private fun launch(): MainActivity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    private fun MainActivity.display(): String =
        findViewById<TextView>(R.id.display).text.toString()

    /** Finds the key whose label matches, searching the whole view tree. */
    private fun MainActivity.key(label: String): Button {
        val found = mutableListOf<Button>()
        fun walk(v: View) {
            if (v is Button && v.text.toString() == label) found.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(window.decorView)
        assertEquals("expected exactly one key labelled '$label'", 1, found.size)
        return found[0]
    }

    private fun MainActivity.press(vararg labels: String) {
        labels.forEach { key(it).performClick() }
    }

    @Test
    fun keypadIsBuilt() {
        val a = launch()
        assertEquals("0", a.display())
        // 33 keys: 35 grid cells minus the two extra rows covered by ENTER.
        val buttons = mutableListOf<Button>()
        fun walk(v: View) {
            if (v is Button) buttons.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(a.window.decorView)
        assertEquals(33, buttons.size)
    }

    @Test
    fun additionThroughUi() {
        val a = launch()
        a.press("2", "ENTER", "3", "+")
        assertEquals("5", a.display())
    }

    @Test
    fun chainedCalculationThroughUi() {
        val a = launch()
        a.press("2", "ENTER", "3", "+", "4", "×")
        assertEquals("20", a.display())
    }

    @Test
    fun divisionThroughUi() {
        val a = launch()
        a.press("1", "2", "ENTER", "3", "÷")
        assertEquals("4", a.display())
    }

    @Test
    fun squareRootKey() {
        val a = launch()
        a.press("9", "√x")
        assertEquals("3", a.display())
    }

    @Test
    fun divideByZeroShowsError() {
        val a = launch()
        a.press("1", "ENTER", "0", "÷")
        assertEquals("Error", a.display())
    }

    @Test
    fun storeAndRecallThroughUi() {
        val a = launch()
        a.press("4", "2", "STO", "3", "CLx")
        assertEquals("0", a.display())
        a.press("RCL", "3")
        assertEquals("42", a.display())
    }

    @Test
    fun topOfScreenShowsOnlyTheValue() {
        val a = launch()
        a.press("2", "ENTER", "3")
        assertEquals("3", a.display())
        // No stack-level readout and no register indicator line.
        assertEquals(View.INVISIBLE, a.findViewById<View>(R.id.flags).visibility)
        val texts = mutableListOf<String>()
        fun walk(v: View) {
            if (v is TextView) texts.add(v.text.toString())
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(a.window.decorView)
        assertTrue("no Y/Z/T readout expected, found: $texts", texts.none { it.startsWith("Y ") || it.contains("R0–R9") })
    }

    @Test
    fun promptOnlyShowsWhileStoIsWaiting() {
        val a = launch()
        a.press("4", "2")
        assertEquals(View.INVISIBLE, a.findViewById<View>(R.id.flags).visibility)
        a.press("STO")
        assertEquals(View.VISIBLE, a.findViewById<View>(R.id.flags).visibility)
        assertEquals("STO _", a.findViewById<TextView>(R.id.flags).text.toString())
        a.press("3")
        assertEquals(View.INVISIBLE, a.findViewById<View>(R.id.flags).visibility)
    }

    @Test
    fun financialKeysStoreAndSolve() {
        val a = launch()
        a.press("1", "0", "0", "0", "PV", "5", "i", "1", "0", "n", "0", "PMT", "FV")
        assertEquals("-1628.894627", a.display())
    }

    @Test
    fun stateSurvivesRestart() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.get().press("7", "ENTER", "8", "+")
        controller.pause() // writes the stack to preferences

        val b = launch()
        assertEquals("15", b.display())
    }


    /**
     * The display must claim the space the old Y/Z/T readout occupied, leaving the keypad
     * (which has weight 1) at its original key height rather than letting the keys grow.
     */
    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun displayPanelGrowsButKeysKeepTheirSize() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.visible()
        val a = controller.get()

        val pxPerDp = a.resources.displayMetrics.density
        val displayHeightDp = a.findViewById<View>(R.id.display).height / pxPerDp
        val keyHeightDp = a.key("7").height / pxPerDp

        // The panel now occupies the space the Y/Z/T readout used to take.
        assertEquals(52f, displayHeightDp, 1f)
        // 104.67dp is the key height measured from the 1.0.0 build on this same
        // 411x891dp screen, i.e. the keys must be back to exactly their original size.
        assertEquals(104.67f, keyHeightDp, 0.5f)
    }

    @Test
    fun everyKeyHasContentDescription() {
        val a = launch()
        val buttons = mutableListOf<Button>()
        fun walk(v: View) {
            if (v is Button) buttons.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(a.window.decorView)
        buttons.forEach { assertNotNull("missing contentDescription for ${it.text}", it.contentDescription) }
    }
}
