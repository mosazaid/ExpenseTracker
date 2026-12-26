package com.mousa.mizani.domain.calculator

import kotlin.math.abs

/**
 * Amounts are stored as binary doubles, so 0.3 - 0.2 is slightly less than 0.1. Differences below
 * this are rounding noise: it is far smaller than the smallest coin of any supported currency.
 */
const val MONEY_TOLERANCE = 0.000001

/** True only when [amount] is really more than [balance], not just by rounding noise. */
fun exceedsBalance(amount: Double, balance: Double): Boolean = amount > balance + MONEY_TOLERANCE

/** Turns rounding noise around zero into exactly zero, so it never shows as "-0.00". */
fun withoutRoundingNoise(value: Double): Double = if (abs(value) < MONEY_TOLERANCE) 0.0 else value
