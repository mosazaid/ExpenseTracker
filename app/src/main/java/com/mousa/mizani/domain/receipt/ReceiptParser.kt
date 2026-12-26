package com.mousa.mizani.domain.receipt

import kotlin.math.abs
import kotlin.math.pow

/** A word read from a receipt photo, with its box in photo pixels. */
data class ReceiptWord(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = bottom - top
}

/** The part of the photo that shows one item. */
data class ReceiptArea(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** One item line. [isVerified] means price x quantity gave the printed total; [nameArea] shows its name alone. */
data class ReceiptItem(
    val code: String?,
    val name: String,
    val unitPrice: Double,
    val quantity: Double,
    val total: Double,
    val isVerified: Boolean,
    val area: ReceiptArea,
    val nameArea: ReceiptArea
)

data class ReceiptReading(val items: List<ReceiptItem> = emptyList(), val taxNumber: String? = null)

/**
 * Finds the item lines of a receipt by arithmetic instead of layout (ADR-011): neighbouring
 * numbers where price x quantity = total. Column order, shop and paper width do not matter,
 * and two receipts in one photo stay apart.
 */
object ReceiptParser {
    private const val ROW_REACH = 0.6
    private const val CODE_REACH = 2.6
    private const val COLUMN_REACH = 2.5
    private const val NAME_REACH = 0.8
    private const val MIN_MONEY_DECIMALS = 2
    private const val MIN_TAX_DIGITS = 6
    private const val MAX_QUANTITY_DIGITS = 3
    private const val JOIN_GAP = 0.3
    private const val MIN_NAME_LETTERS = 3

    /** "0300" printed as 0.300: the length of a price whose point was not read. */
    private const val POINTLESS_DIGITS = 4
    private const val POINTLESS_DECIMALS = 3

    private val NUMBER = Regex("""\d+(?:[.,]\d{1,3})?""")
    private val NUMERIC_WORD = Regex("""[^\p{L}\d]{0,2}\d[\d.,xX×*@]*[^\p{L}\d%]{0,2}""")
    private val CODE = Regex("""\d{4,14}""")
    private val TAX_WORDS = setOf("vat", "tax", "tin", "trn")
    private val PRICE_WORDS = setOf("price", "rate")
    private val QUANTITY_WORDS = setOf("qty", "quantity", "qnty")
    private val TOTAL_WORDS = setOf("total", "subtotal", "sum", "net", "amount")
    private val PAYMENT_WORDS = TAX_WORDS + setOf("cash", "change", "visa", "card", "discount", "paid")

    /** [isRepaired] marks a price whose decimal point was not read; only a matching sum makes it count. */
    private data class Number(val value: Double, val decimals: Int, val box: ReceiptWord, val isRepaired: Boolean = false) {
        val isMoney: Boolean get() = decimals >= MIN_MONEY_DECIMALS && value > 0.0
    }

    private data class Line(
        val price: Number,
        val quantity: Double,
        val total: Number,
        val isVerified: Boolean,
        val numbers: List<Number> = listOf(price, total)
    ) {
        val left: Int get() = numbers.minOf { it.box.left }
        val right: Int get() = numbers.maxOf { it.box.right }

        /** Arabic layouts print the name on the right and the total on the left. */
        val isMirrored: Boolean get() = total.box.left < price.box.left
    }

    fun read(readWords: List<ReceiptWord>): ReceiptReading {
        val words = joinSplitDigits(readWords)
        val taxNumber = taxNumber(words)
        val allRows = rows(words.flatMap(::numbers))
        val isQuantityFirst = isQuantityFirst(words)
        val verified = allRows.map { verifiedLines(it, isQuantityFirst) }
        val rows = allRows.map { row -> row.filterNot { it.isRepaired } }
        val known = verified.flatten()
        val lines = if (known.isEmpty()) {
            totalsOnly(rows, words)
        } else {
            known + rows.zip(verified).flatMap { (row, found) -> missingQuantity(row, found, known) }
        }
        val codes = words.filter { CODE.matches(it.text) && it.text != taxNumber }
        return ReceiptReading(toItems(inReadingOrder(lines), codes, words), taxNumber)
    }

    // ---- Numbers and rows ----

    /** A long barcode is sometimes read as two words with almost no gap. */
    private fun joinSplitDigits(words: List<ReceiptWord>): List<ReceiptWord> =
        words.sortedBy { it.left }.fold(emptyList()) { joined, word ->
            val before = joined.lastOrNull { isSplitFrom(it, word) }
            if (before == null) joined + word
            else joined.map { if (it === before) it.copy(text = it.text + word.text, right = word.right, bottom = maxOf(it.bottom, word.bottom)) else it }
        }

    private fun isSplitFrom(before: ReceiptWord, word: ReceiptWord): Boolean =
        before.text.all { it.isDigit() } && word.text.all { it.isDigit() } && isLevel(before, word) &&
            word.left - before.right in 0..(JOIN_GAP * word.height).toInt()

    /** The numbers in a word: "2x1.250" holds two. Dates, times, codes and percentages hold none. */
    private fun numbers(word: ReceiptWord): List<Number> {
        if (!NUMERIC_WORD.matches(word.text)) return emptyList()
        if (word.text.length == POINTLESS_DIGITS && word.text.all { it.isDigit() }) {
            return listOf(Number(word.text.toDouble() * step(POINTLESS_DECIMALS), POINTLESS_DECIMALS, word, isRepaired = true))
        }
        val found = NUMBER.findAll(word.text).toList()
        val letterWidth = (word.right - word.left).toDouble() / word.text.length
        return found.mapNotNull { match ->
            val text = match.value.replace(',', '.')
            val decimals = text.substringAfter('.', "").length
            if (decimals == 0 && text.length > MAX_QUANTITY_DIGITS) return@mapNotNull null
            val box = word.copy(
                left = word.left + (match.range.first * letterWidth).toInt(),
                right = word.left + ((match.range.last + 1) * letterWidth).toInt()
            )
            Number(text.toDouble(), decimals, box)
        }
    }

    /** Joins each number to the row whose last number is level with it, which follows a tilted photo. */
    private fun rows(numbers: List<Number>): List<List<Number>> =
        numbers.sortedBy { it.box.left }.fold(emptyList()) { rows, number ->
            val match = rows
                .filter { isLevel(it.last().box, number.box) && it.last().box.centerX < number.box.left }
                .minByOrNull { abs(it.last().box.centerY - number.box.centerY) }
            if (match == null) rows.plusElement(listOf(number))
            else rows.map { if (it === match) it + number else it }
        }

    private fun isLevel(a: ReceiptWord, b: ReceiptWord): Boolean =
        abs(a.centerY - b.centerY) <= ROW_REACH * maxOf(a.height, b.height)

    // ---- Item lines ----

    private fun verifiedLines(row: List<Number>, isQuantityFirst: Boolean?): List<Line> {
        val lines = mutableListOf<Line>()
        var index = 0
        while (index + 2 < row.size) {
            val (a, b, c) = row.subList(index, index + 3)
            val line = verify(a, b, c, isQuantityFirst ?: false) ?: verify(b, c, a, isQuantityFirst ?: true)
            if (line != null) lines += line
            index += if (line != null) 3 else 1
        }
        return lines
    }

    private fun verify(first: Number, second: Number, total: Number, isQuantityFirst: Boolean): Line? {
        if (!total.isMoney) return null
        val firstIsPrice = when {
            first.decimals == second.decimals -> !isQuantityFirst
            else -> abs(first.decimals - total.decimals) < abs(second.decimals - total.decimals)
        }
        val (price, quantity) = if (firstIsPrice) first to second else second to first
        if (!price.isMoney || quantity.value <= 0.0) return null
        val isRight = abs(price.value * quantity.value - total.value) <= tolerance(price, quantity, total)
        return if (isRight) Line(price, quantity.value, total, isVerified = true, numbers = listOf(price, quantity, total)) else null
    }

    /** Scales print fewer decimals than they weigh, so a weight may be off by its last digit. */
    private fun tolerance(price: Number, quantity: Number, total: Number): Double {
        val weighing = if (quantity.decimals > 0) price.value * step(quantity.decimals) else 0.0
        return weighing + step(total.decimals)
    }

    private fun step(decimals: Int): Double = 10.0.pow(-decimals)

    /** Price and total standing in the columns of verified lines, where the quantity was not read. */
    private fun missingQuantity(row: List<Number>, found: List<Line>, known: List<Line>): List<Line> {
        val used = found.flatMap { listOf(it.price, it.total) }.toSet()
        return row.zipWithNext().filter { (price, total) ->
            price !in used && total !in used && price.isMoney && total.isMoney &&
                known.any { isInColumn(price, it.price) && isInColumn(total, it.total) }
        }.map { (price, total) -> Line(price, total.value / price.value, total, isVerified = price.value == total.value) }
    }

    private fun isInColumn(number: Number, column: Number): Boolean =
        abs(number.box.centerX - column.box.centerX) <= COLUMN_REACH * column.box.height

    /** Receipts that print one amount per item: the last amount of each row above the total line. */
    private fun totalsOnly(rows: List<List<Number>>, words: List<ReceiptWord>): List<Line> {
        val end = words.filter { it.key() in TOTAL_WORDS && it.hasAmount(rows) }.minOfOrNull { it.top } ?: return emptyList()
        val skipped = words.filter { it.key() in PAYMENT_WORDS }
        return rows.mapNotNull { row -> row.lastOrNull { it.isMoney } }
            .filter { amount -> amount.box.centerY < end && skipped.none { isLevel(it, amount.box) } }
            .map { Line(it, quantity = 1.0, total = it, isVerified = false) }
    }

    private fun ReceiptWord.hasAmount(rows: List<List<Number>>): Boolean =
        rows.any { row -> row.any { it.isMoney && isLevel(it.box, this) } }

    // ---- Words around the numbers ----

    private fun ReceiptWord.key(): String = text.lowercase().filter { it.isLetter() }

    /** The header's column order, or null when there is no header to read. */
    private fun isQuantityFirst(words: List<ReceiptWord>): Boolean? {
        val price = words.firstOrNull { it.key() in PRICE_WORDS } ?: return null
        val quantity = words.filter { it.key() in QUANTITY_WORDS }.minByOrNull { abs(it.centerY - price.centerY) } ?: return null
        return quantity.left < price.left
    }

    private fun taxNumber(words: List<ReceiptWord>): String? {
        val labels = words.filter { it.key() in TAX_WORDS }
        return words.firstOrNull { word ->
            CODE.matches(word.text) && word.text.length >= MIN_TAX_DIGITS &&
                labels.any { isLevel(it, word) && it.left < word.left }
        }?.text
    }

    // ---- Items ----

    /** Where the line's receipt begins: the end of the numbers of a receipt to its left, or 0. */
    private fun startOf(line: Line, lines: List<Line>): Int =
        lines.map { it.right }.filter { it < line.left }.maxOrNull() ?: 0

    /** Where the line's name and code stand: before its numbers, or after them when it is mirrored. */
    private fun textSpan(line: Line, lines: List<Line>, words: List<ReceiptWord>): IntRange {
        if (!line.isMirrored) return startOf(line, lines)..line.left
        val end = lines.map { it.left }.filter { it > line.right }.minOrNull() ?: words.maxOf { it.right }
        return line.right..end
    }

    private fun inReadingOrder(lines: List<Line>): List<Line> =
        lines.sortedWith(compareBy({ startOf(it, lines) }, { it.price.box.centerY }))

    private fun toItems(lines: List<Line>, codes: List<ReceiptWord>, words: List<ReceiptWord>): List<ReceiptItem> {
        val spans = lines.map { textSpan(it, lines, words) }
        val names = readableNames(lines.mapIndexed { index, line -> nameOf(line, spans[index], words) })
        val byLine = codesFor(lines, spans, codes)
        return lines.mapIndexed { index, line ->
            val price = line.price.box
            val columnLeft = lines.indices.filter { !line.isMirrored && spans[it].first == spans[index].first }.mapNotNull { byLine[it]?.left }.minOrNull()
            val code = byLine[index]
            val left = columnLeft?.let { it - price.height } ?: minOf(spans[index].first, line.left)
            ReceiptItem(
                code = code?.text,
                name = names[index],
                unitPrice = line.price.value,
                quantity = line.quantity,
                total = line.total.value,
                isVerified = line.isVerified,
                area = ReceiptArea(
                    left = left,
                    top = minOf(price.top, code?.top ?: price.top) - price.height / 2,
                    right = maxOf(line.right, spans[index].last) + price.height,
                    bottom = maxOf(price.bottom, code?.bottom ?: price.bottom) + price.height / 2
                ),
                nameArea = nameArea(line, if (line.isMirrored) spans[index] else left..line.left, code)
            )
        }
    }

    /** The name's strip, without the code. It follows the slope of the line's numbers, as photos are tilted. */
    private fun nameArea(line: Line, span: IntRange, code: ReceiptWord?): ReceiptArea {
        val price = line.price.box
        val total = line.total.box
        val run = total.centerX - price.centerX
        val slope = if (run == 0) 0.0 else (total.centerY - price.centerY).toDouble() / run
        val center = (price.centerY + slope * ((span.first + span.last) / 2 - price.centerX)).toInt()
        val reach = (NAME_REACH * price.height).toInt()
        val area = ReceiptArea(span.first, center - reach, span.last, center + reach)
        return when {
            code == null -> area
            isLevel(code, price) -> if (line.isMirrored) area.copy(right = code.left) else area.copy(left = code.right)
            code.centerY > center -> area.copy(bottom = minOf(area.bottom, code.top))
            else -> area.copy(top = maxOf(area.top, code.bottom))
        }
    }

    /** Codes stand on the item's line, below it or above it; one receipt does the same throughout. */
    private fun codesFor(lines: List<Line>, spans: List<IntRange>, codes: List<ReceiptWord>): List<ReceiptWord?> {
        fun matches(isAt: (offset: Double) -> Boolean): List<ReceiptWord?> = lines.mapIndexed { index, line ->
            val price = line.price.box
            codes.filter { it.centerX in spans[index] }
                .filter { isAt((it.centerY - price.centerY).toDouble() / price.height) }
                .minByOrNull { abs(it.centerY - price.centerY) }
        }
        val options = listOf(
            matches { abs(it) <= ROW_REACH },
            matches { it > ROW_REACH && it <= CODE_REACH },
            matches { it < -ROW_REACH && it >= -CODE_REACH }
        )
        return options.maxBy { option -> option.count { it != null } }
    }

    /** Arabic is read as stray Latin letters, so names count only when most of them look like words. */
    private fun readableNames(names: List<String>): List<String> {
        val readable = names.count { name -> name.count { it.isLetter() } >= MIN_NAME_LETTERS }
        return if (readable * 2 > names.size) names else names.map { "" }
    }

    private fun nameOf(line: Line, span: IntRange, words: List<ReceiptWord>): String = words
        .filter { isLevel(it, line.price.box) && it.left >= span.first && it.right <= span.last }
        .filter { word -> word.text.any { it.isLetter() } }
        .sortedBy { it.left }
        .joinToString(" ") { it.text }
}
