package com.allowance.budget

import android.content.Context
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

private val rupiah: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID"))

/** Rp1.234.567, with a real minus sign for negatives. Always Indonesian digits, whatever the language. */
fun rp(n: Long): String = (if (n < 0) "−" else "") + "Rp" + rupiah.format(abs(n))
fun digits(n: Long?): String = if (n == null || n == 0L) "" else rupiah.format(n)

/**
 * Text in the current app language. The strings come from res/values-<lang>/strings.xml (generated from
 * www/locales) and keep the web's {name} placeholders, filled in here by name.
 */
class Txt(val ctx: Context) {
    val locale: Locale = ctx.resources.configuration.locales[0]

    fun s(id: Int, vararg v: Pair<String, Any?>): String {
        var r = ctx.getString(id)
        for ((k, x) in v) r = r.replace("{$k}", x?.toString() ?: "")
        return r
    }

    /** Picks the _one or _other string by count, and fills {n}. */
    fun n(one: Int, other: Int, n: Int, vararg v: Pair<String, Any?>) = s(if (n == 1) one else other, "n" to n, *v)

    fun ord(n: Int): String = s(
        when {
            n % 100 in 11..13 -> R.string.ord_th
            n % 10 == 1 -> R.string.ord_st
            n % 10 == 2 -> R.string.ord_nd
            n % 10 == 3 -> R.string.ord_rd
            else -> R.string.ord_th
        }, "n" to n,
    )

    fun month(ym: String): String = month(ym.substring(5, 7).toInt())
    fun month(m: Int): String = Month.of(m).getDisplayName(TextStyle.FULL_STANDALONE, locale)
        .let { if (it.firstOrNull()?.isDigit() == true) Month.of(m).getDisplayName(TextStyle.FULL, locale) else it }
        .replaceFirstChar { it.titlecase(locale) }

    fun monthName(ym: String) = month(ym) + " " + ym.take(4)
    fun fullDate(date: String) = "${dayOf(date)} ${monthName(date.take(7))}"
    fun shortMonth(ym: String) = month(ym).take(3) + " " + ym.take(4)
    fun firstOf(ym: String) = s(R.string.date_first, "m" to month(ym))
    fun weekday(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).replaceFirstChar { it.titlecase(locale) }

    fun everyLabel(n: Int): String = when {
        n == 1 -> s(R.string.every_1)
        n == 12 -> s(R.string.every_12)
        n % 12 == 0 -> s(R.string.every_years, "n" to n / 12)
        else -> s(R.string.every_months, "n" to n)
    }

    fun perMonthText(amount: Long, every: Int): String = when {
        amount <= 0 -> ""
        every == 1 -> s(R.string.pm_one, "x" to rp(amount))
        else -> s(R.string.pm_split, "x" to rp(amount / every), "n" to every)
    }
}

fun noteSuffix(note: String) = if (note.isNotBlank()) " ($note)" else ""
