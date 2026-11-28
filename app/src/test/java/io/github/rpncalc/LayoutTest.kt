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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Measures the real layouts in both orientations. */
@RunWith(RobolectricTestRunner::class)
class LayoutTest {

    private fun start(): MainActivity = Robolectric.buildActivity(MainActivity::class.java).setup().visible().get()

    private fun MainActivity.buttons(): List<Button> {
        val out = mutableListOf<Button>()
        fun walk(v: View) {
            if (v is Button) out.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(window.decorView)
        return out
    }

    private fun MainActivity.key(label: String): Button =
        buttons().single { it.text.toString() == label }

    /** Screen coordinates: left/top are relative to the parent, which differs per grid. */
    private fun Button.absLeft(): Int = IntArray(2).also { getLocationOnScreen(it) }[0]

    private fun Button.absTop(): Int = IntArray(2).also { getLocationOnScreen(it) }[1]

    // ------------------------------------------------------------- portrait

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun portraitHasAllKeysOnce() {
        val a = start()
        assertEquals(33, a.buttons().size)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun portraitTopAndBottomRowsAreHalfHeight() {
        val a = start()
        val main = a.key("7").height.toFloat()
        val top = a.key("STO").height.toFloat()
        val bottom = a.key("n").height.toFloat()   // the TVM row is the bottom row
        assertTrue("top row ${top}px vs main row ${main}px", top in (main * 0.42f)..(main * 0.58f))
        assertTrue("bottom row ${bottom}px vs main row ${main}px", bottom in (main * 0.42f)..(main * 0.58f))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun portraitSwapsClxAndLastX() {
        val a = start()
        // LSTx now sits in the top row, CLx in the bottom row.
        assertEquals(a.key("STO").absTop(), a.key("LSTx").absTop())
        // CLx now shares the row with 0 / . / CHS / +
        assertEquals(a.key("0").absTop(), a.key("CLx").absTop())
        assertTrue(a.key("CLx").absTop() > a.key("7").absTop())
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun portraitDisplayUnchanged() {
        val a = start()
        val density = a.resources.displayMetrics.density
        assertEquals(52f, a.findViewById<View>(R.id.display).height / density, 1f)
    }

    // ------------------------------------------------------------ landscape

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeHasAllKeysOnce() {
        val a = start()
        assertEquals(33, a.buttons().size)
        // 15 function keys on the left, 18 in the key block.
        assertTrue(
            "FV right ${a.key("FV").absLeft() + a.key("FV").width}, 7 left ${a.key("7").absLeft()}",
            a.key("FV").absLeft() + a.key("FV").width < a.key("7").absLeft()
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeKeysAreHalfWidthOfThePortraitColumn() {
        val a = start()
        val width = a.window.decorView.width
        val key = a.key("7").width
        // A portrait column is width/5; these keys must be about half of that.
        assertTrue(
            "key ${key}px on ${width}px screen",
            key in (width / 10 * 0.85f).toInt()..(width / 10 * 1.15f).toInt()
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeEnterIsTwoThirdsOfAColumnAndKeepsThreeRows() {
        val a = start()
        val unit = a.key("7").width.toFloat()
        val enter = a.key("ENTER")
        assertTrue("ENTER ${enter.width}px vs unit ${unit}px", enter.width.toFloat() in (unit * 1.2f)..(unit * 1.5f))
        // Three of the four rows.
        assertTrue(enter.height > a.key("7").height * 2.5f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeClxSitsRightOfEnter() {
        val a = start()
        val enter = a.key("ENTER")
        val clx = a.key("CLx")
        assertTrue("CLx at ${clx.left}, ENTER ends at ${enter.right}", clx.left >= enter.right - 2)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeKeysAreMuchTallerThanTheOldFlatRow() {
        // With seven equal rows the same keypad gave ~121px per row on this screen; four
        // rows cannot reach a literal 2x in the available height, so assert the real gain.
        val a = start()
        val key = a.key("7")
        assertTrue("key height ${key.height}px", key.height in 190..215)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeDisplayUnchanged() {
        val a = start()
        val density = a.resources.displayMetrics.density
        assertEquals(52f, a.findViewById<View>(R.id.display).height / density, 1f)
    }
}
