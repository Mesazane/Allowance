package com.allowance.budget

import androidx.compose.ui.graphics.Color
import com.allowance.budget.ui.VIVID_PRESETS
import com.allowance.budget.ui.contrast
import com.allowance.budget.ui.parseHsv
import com.allowance.budget.ui.readable
import com.allowance.budget.ui.seedColor
import com.allowance.budget.ui.textOn
import com.allowance.budget.ui.toHsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorsTest {
    @Test fun `a custom colour can be pure red or pure green`() {
        assertEquals(Color(0xFFFF0000), seedColor("hsv:0,100,100"))
        assertEquals(Color(0xFFFF0000), seedColor("hsv:360,100,100")) // the right end of the bar
        assertEquals(Color(0xFF00FF00), seedColor("hsv:120,100,100"))
    }

    @Test fun `the soft themes and broken settings have no exact colour`() {
        for (c in listOf("latte", "sage", "dynamic", "h:200", "hsv:", "hsv:1,2", "hsv:a,b,c")) assertNull(c, seedColor(c))
    }

    @Test fun `saving a picked colour keeps it`() {
        for ((_, c) in VIVID_PRESETS) {
            val back = parseHsv(toHsv(c).key())!!.color()
            assertEquals(c.red, back.red, 0.02f); assertEquals(c.green, back.green, 0.02f); assertEquals(c.blue, back.blue, 0.02f)
        }
        assertEquals(210f, parseHsv("hsv:210,0,0")!!.h, 0f) // black keeps its hue
    }

    @Test fun `text on and in any picked colour is readable`() {
        val backs = listOf(Color.Black, Color(0xFF1E1515), Color(0xFFF7E9E9), Color.White)
        for (h in 0..360 step 15) for (s in 0..100 step 25) for (v in 0..100 step 25) {
            val c = parseHsv("hsv:$h,$s,$v")!!.color()
            assertTrue("$h $s $v", contrast(textOn(c), c) >= 3.5f)
            for (b in backs) assertTrue("$h $s $v", contrast(readable(c, b, 4.5f), b) >= 4.5f)
        }
    }
}
