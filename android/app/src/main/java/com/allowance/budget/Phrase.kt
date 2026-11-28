package com.allowance.budget

import kotlin.math.roundToLong

/**
 * What a sentence passed in a link (allowance://add?text=...) says, like "25 ribu makan siang" or
 * "got 1.5 million from mom yesterday". Anything it couldn't find is null and left for you to fill in.
 */
data class Heard(val kind: String?, val amount: Long?, val note: String, val daysAgo: Int)

/** Reads Indonesian and English. Amounts are whole rupiah. */
object Phrase {
    // Words that only say which way the money went: removed from the note.
    private val IN_VERBS = listOf(
        "uang masuk", "pemasukan", "masuk", "dapat", "dapet", "terima", "menerima", "diterima", "dikasih", "dikirim",
        "money in", "income", "received", "receive", "got", "get", "earned",
    )
    private val OUT_VERBS = listOf(
        "pengeluaran", "keluar", "habis", "spent", "spend", "paid", "expense",
    )
    // Words that hint at money in but make a good note too ("Gaji"), so they stay.
    private val IN_HINTS = listOf("gaji", "gajian", "salary", "uang saku", "transferan", "refund", "bonus", "thr")

    // Filler at either end of what's left: "untuk makan" -> "makan", but "makan di warteg" keeps its "di".
    private val FILLER = setOf(
        "untuk", "buat", "dari", "sebesar", "senilai", "tadi", "barusan", "aku", "saya", "catat", "tambah", "tambahkan",
        "rupiah", "rp", "di", "ke", "yang", "dan",
        "for", "from", "on", "of", "a", "an", "the", "i", "add", "record", "log", "rupiahs", "and", "just",
    )

    private val MULT = mapOf(
        "ribu" to 1_000L, "rb" to 1_000L, "k" to 1_000L, "thousand" to 1_000L,
        "juta" to 1_000_000L, "jt" to 1_000_000L, "million" to 1_000_000L, "mil" to 1_000_000L,
    )
    private val AMOUNT = Regex(
        """(?<![\p{L}\d])(?:rp\.?\s*)?(\d+(?:[.,]\d+)*)\s*(ribu|rb|k|thousand|juta|jt|million|mil)?(?![\p{L}\d])""",
    )
    private val WORD_AMOUNT = mapOf("seribu" to 1_000L, "sejuta" to 1_000_000L, "setengah juta" to 500_000L, "half a million" to 500_000L)

    private val DAYS = listOf(
        "kemarin lusa" to 2, "day before yesterday" to 2, "kemarin" to 1, "kemaren" to 1, "yesterday" to 1,
        "hari ini" to 0, "today" to 0,
    )

    fun parse(text: String): Heard {
        var s = " " + text.lowercase().replace(Regex("""\s+"""), " ").trim() + " "

        var daysAgo = 0
        for ((w, n) in DAYS) {
            val r = word(w)
            if (r.containsMatchIn(s)) { daysAgo = n; s = r.replace(s, " "); break }
        }

        var amount: Long? = null
        val m = AMOUNT.findAll(s).firstOrNull { it.groupValues[2].isNotEmpty() } ?: AMOUNT.find(s)
        if (m != null) {
            amount = number(m.groupValues[1], MULT[m.groupValues[2]])
            s = s.removeRange(m.range).let { " $it " }
        } else {
            for ((w, v) in WORD_AMOUNT) {
                val r = word(w)
                if (r.containsMatchIn(s)) { amount = v; s = r.replace(s, " "); break }
            }
        }

        var kind: String? = null
        val hint = IN_HINTS.any { word(it).containsMatchIn(s) }
        for (w in IN_VERBS) { val r = word(w); if (r.containsMatchIn(s)) { kind = "in"; s = r.replace(s, " ") } }
        for (w in OUT_VERBS) { val r = word(w); if (r.containsMatchIn(s)) { if (kind == null) kind = "spend"; s = r.replace(s, " ") } }
        if (kind == null && hint) kind = "in"

        val words = s.replace(Regex("""[.,!?;:]+"""), " ").trim().split(" ").filter { it.isNotEmpty() }.toMutableList()
        while (words.isNotEmpty() && words.first() in FILLER) words.removeAt(0)
        while (words.isNotEmpty() && words.last() in FILLER) words.removeAt(words.size - 1)
        val note = words.joinToString(" ").replaceFirstChar { it.uppercase() }.take(60)

        return Heard(kind, amount?.takeIf { it > 0 }, note, daysAgo)
    }

    private fun word(w: String) = Regex("""(?<![\p{L}\d])""" + Regex.escape(w) + """(?![\p{L}\d])""")

    /**
     * "25.000" and "25,000" are twenty-five thousand; "1,5 juta" and "1.5 million" are one and a half million.
     * A separator followed by exactly three digits groups thousands, unless a word like "juta" follows.
     */
    internal fun number(raw: String, mult: Long?): Long? {
        val groups = raw.split('.', ',')
        if (groups.size == 1) return raw.toLongOrNull()?.times(mult ?: 1)
        val thousands = groups.drop(1).all { it.length == 3 } && (groups.size > 2 || mult == null)
        val value = if (thousands) groups.joinToString("").toDoubleOrNull()
        else (groups.dropLast(1).joinToString("") + "." + groups.last()).toDoubleOrNull()
        return value?.times(mult ?: 1)?.roundToLong()
    }
}
