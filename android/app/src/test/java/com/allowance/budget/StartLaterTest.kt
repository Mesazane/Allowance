package com.allowance.budget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Set up in December to start in March: nothing until then, a normal full month from the 1st. */
class StartLaterTest {
    private val st = setDailyFrom(
        AppState.seed("2026-12-24").copy(start = "2027-03-01", months = mapOf("2027-03" to MonthCfg(3_100_000, 1, 100_000)), setupDone = true),
        "2027-03-01", 100_000,
    )

    @Test fun `nothing is given before the first month`() {
        for (ym in listOf("2026-12", "2027-01", "2027-02")) {
            val s = summary(st, ym, daysIn(ym))
            assertNull(s.firstDay); assertEquals(0L, s.accrued); assertEquals(0L, s.available)
        }
    }

    @Test fun `the first month is a full one`() {
        val s = summary(st, "2027-03", 3)
        assertEquals(1, s.firstDay); assertEquals(false, s.midStart)
        assertEquals(3_100_000L, s.finalBudget); assertEquals(300_000L, s.available); assertEquals(100_000L, s.recommended)
    }
}
