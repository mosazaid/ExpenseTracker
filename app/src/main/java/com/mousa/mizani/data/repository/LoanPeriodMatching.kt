package com.mousa.mizani.data.repository

import com.mousa.mizani.data.database.entities.MonthlyLoanPayment
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private const val SALARY_KEY_PREFIX = "salary-"
private const val SALARY_KEY_DATE = "yyyy-MM-dd"

/**
 * How far a salary period's start may move and still be the same period. A salary key holds the
 * date the salary arrived ("salary-2026-12-24"); recording or editing that salary a few days
 * earlier or later gives a new key for the same month, which used to add a second unpaid row.
 * Periods are about a month apart, so 10 days can never reach the previous or next period.
 */
private const val SALARY_KEY_DRIFT_DAYS = 10L

/**
 * The loan's existing payment for the same salary period as [monthKey], when that period's
 * start date moved a few days; the closest one wins. Null for calendar keys ("2026-12").
 */
internal fun samePeriodPayment(monthKey: String, loanPayments: List<MonthlyLoanPayment>): MonthlyLoanPayment? {
    val target = salaryKeyDay(monthKey) ?: return null
    return loanPayments
        .mapNotNull { payment -> salaryKeyDay(payment.monthKey)?.let { day -> payment to abs(day - target) } }
        .filter { (_, distance) -> distance in 1..SALARY_KEY_DRIFT_DAYS }
        .minByOrNull { (_, distance) -> distance }
        ?.first
}

/** Days since the epoch for a "salary-yyyy-MM-dd" key, or null for any other key. */
private fun salaryKeyDay(monthKey: String): Long? {
    if (!monthKey.startsWith(SALARY_KEY_PREFIX)) return null
    val format = SimpleDateFormat(SALARY_KEY_DATE, Locale.US).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return try {
        format.parse(monthKey.removePrefix(SALARY_KEY_PREFIX))?.let { TimeUnit.MILLISECONDS.toDays(it.time) }
    } catch (_: ParseException) {
        null
    }
}
