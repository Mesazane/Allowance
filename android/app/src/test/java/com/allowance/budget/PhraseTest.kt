package com.allowance.budget

import org.junit.Assert.assertEquals
import org.junit.Test

class PhraseTest {
    private fun check(text: String, kind: String?, amount: Long?, note: String, daysAgo: Int = 0) =
        assertEquals(text, Heard(kind, amount, note, daysAgo), Phrase.parse(text))

    @Test fun indonesianSpending() {
        check("25 ribu makan siang", null, 25_000, "Makan siang")
        check("keluar 15rb buat kopi", "spend", 15_000, "Kopi")
        check("pengeluaran Rp25.000 nasi goreng", "spend", 25_000, "Nasi goreng")
        check("bayar kos 1,2 juta", null, 1_200_000, "Bayar kos")
        check("kemarin 20 ribu gojek", null, 20_000, "Gojek", 1)
        check("makan di warteg 12.500", null, 12_500, "Makan di warteg")
        check("seribu parkir", null, 1_000, "Parkir")
    }

    @Test fun indonesianMoneyIn() {
        check("uang masuk 500 ribu dari ibu", "in", 500_000, "Ibu")
        check("dapat 1,5 juta freelance", "in", 1_500_000, "Freelance")
        check("gaji 3 juta", "in", 3_000_000, "Gaji")
        check("masuk setengah juta transferan", "in", 500_000, "Transferan")
    }

    @Test fun english() {
        check("spent 30k on coffee", "spend", 30_000, "Coffee")
        check("got 2 million from mom yesterday", "in", 2_000_000, "Mom", 1)
        check("25,000 lunch", null, 25_000, "Lunch")
        check("1.5 million salary", "in", 1_500_000, "Salary")
    }

    @Test fun nothingUseful() {
        check("makan siang", null, null, "Makan siang")
        check("", null, null, "")
    }

    @Test fun numbers() {
        assertEquals(25_000L, Phrase.number("25.000", null))
        assertEquals(1_250_000L, Phrase.number("1.250.000", null))
        assertEquals(1_500_000L, Phrase.number("1,5", 1_000_000))
        assertEquals(2_500L, Phrase.number("2.5", 1_000))
    }
}
