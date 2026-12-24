package com.mousa.mizani.domain

import com.mousa.mizani.domain.receipt.ReceiptParser
import com.mousa.mizani.domain.receipt.ReceiptWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    /** A word centred on [y], 24 px high, about 12 px per letter. */
    private fun word(text: String, left: Int, y: Int) =
        ReceiptWord(text, left, y - 12, left + text.length * 12, y + 12)

    /** One table row: price, quantity, total, and the item code on the line below. */
    private fun row(y: Int, price: String, quantity: String, total: String, code: String, x: Int = 0, tilt: Int = 0) = listOf(
        word(price, x + 1045, y),
        word(quantity, x + 1162, y - tilt),
        word(total, x + 1270, y - 2 * tilt),
        word(code, x + 780, y + 33 + 2 * tilt)
    )

    private val weighed = listOf(
        word("VAT", 920, 757), word("NO.", 980, 757), word("17065135", 1080, 757),
        word("21/12/2026", 960, 891), word("03:20:33", 1095, 891), word("4-01-692089", 962, 943),
        word("Price", 1050, 1040), word("Qty.", 1166, 1041), word("Total", 1290, 1043)
    ) + row(1083, "0.890", "0.54", "0.485", "0553") +
        row(1150, "0.790", "0.40", "0.320", "0515") +
        row(1216, "0.690", "0.43", "0.300", "0526") +
        row(1284, "0.690", "0.58", "0.407", "0507") +
        row(1356, "2.490", "2.02", "5.050", "0702") +
        row(1430, "1.450", "1", "1.450", "5000394102569") +
        listOf(
            word("Subtotal", 1055, 1507), word("8.012", 1315, 1507), word("VAT", 1055, 1555), word("0.200", 1322, 1555),
            word("Total:", 1060, 1598), word("8.012", 1322, 1597)
        )

    /** The second receipt in the same photo, left of the first and a little tilted. */
    private val packed = row(1302, "2.750", "1", "2.750", "6253003140493", x = -720, tilt = 4) +
        row(1365, "1.000", "1", "1.000", "6253342503249", x = -720, tilt = 4) +
        row(1432, "0.450", "1", "0.450", "6253341502090", x = -720, tilt = 4) +
        listOf(word("4.200", 512, 1493), word("0.200", 512, 1538), word("4.200", 512, 1575))

    @Test
    fun `reads price, quantity, total and code of weighed items`() {
        val items = ReceiptParser.read(weighed).items

        assertEquals(listOf(0.89, 0.79, 0.69, 0.69, 2.49, 1.45), items.map { it.unitPrice })
        assertEquals(listOf(0.54, 0.40, 0.43, 0.58, 2.02, 1.0), items.map { it.quantity })
        assertEquals(listOf("0553", "0515", "0526", "0507", "0702", "5000394102569"), items.map { it.code })
        assertEquals(8.012, items.sumOf { it.total }, 1e-9)
        assertTrue(items.all { it.isVerified })
    }

    @Test
    fun `two receipts side by side keep their own items and codes`() {
        val items = ReceiptParser.read(weighed + packed).items

        assertEquals(9, items.size)
        val halloumi = items.single { it.unitPrice == 2.75 }
        assertEquals("6253003140493", halloumi.code)
        assertEquals("0507", items.single { it.quantity == 0.58 }.code)
        assertEquals(12.212, items.sumOf { it.total }, 1e-9)
    }

    @Test
    fun `the shop is known by its tax number, which is never an item code`() {
        val reading = ReceiptParser.read(weighed)

        assertEquals("17065135", reading.taxNumber)
        assertFalse(reading.items.any { it.code == "17065135" })
    }

    @Test
    fun `a quantity first layout, or one joined by x, finds the price`() {
        val quantityFirst = listOf(word("3", 400, 100), word("1.250", 500, 100), word("3.750", 600, 100))
        val joined = listOf(word("2x1.250", 400, 200), word("2.500", 600, 200))

        val items = ReceiptParser.read(quantityFirst + joined).items

        assertEquals(listOf(1.25, 1.25), items.map { it.unitPrice })
        assertEquals(listOf(3.0, 2.0), items.map { it.quantity })
    }

    @Test
    fun `the header decides between price and quantity when both have three decimals`() {
        val header = listOf(word("Qty", 400, 60), word("Price", 500, 60), word("Total", 620, 60))
        val item = listOf(word("0.500", 400, 100), word("2.000", 500, 100), word("1.000", 620, 100))

        assertEquals(2.0, ReceiptParser.read(header + item).items.single().unitPrice, 0.0)
    }

    @Test
    fun `codes printed above their items are matched upwards`() {
        val words = (0..2).flatMap { i ->
            val y = 100 + i * 70
            listOf(
                word("100$i", 100, y - 33), word("1.50$i", 400, y), word("2", 520, y), word("3.00${i * 2}", 600, y)
            )
        }

        assertEquals(listOf("1000", "1001", "1002"), ReceiptParser.read(words).items.map { it.code })
    }

    @Test
    fun `a line with a missing quantity is worked out but not verified`() {
        val broken = weighed.filterNot { it.text == "0.43" }

        val item = ReceiptParser.read(broken).items.single { it.code == "0526" }

        assertFalse(item.isVerified)
        assertEquals(0.69, item.unitPrice, 0.0)
        assertEquals(0.435, item.quantity, 0.001)
    }

    @Test
    fun `a receipt with only totals lists them unverified, above the total line`() {
        val words = listOf(
            word("Milk", 100, 100), word("1.250", 500, 100), word("Bread", 100, 150), word("0.500", 500, 150),
            word("Total", 100, 200), word("1.750", 500, 200), word("Cash", 100, 250), word("5.000", 500, 250)
        )

        val items = ReceiptParser.read(words).items

        assertEquals(listOf("Milk", "Bread"), items.map { it.name })
        assertEquals(listOf(1.25, 0.5), items.map { it.unitPrice })
        assertFalse(items.any { it.isVerified })
    }

    /** Exactly what the reader returned for two rows of a real photo: lost points and a split barcode. */
    @Test
    fun `a lost decimal point is repaired when the sum confirms it, and a split barcode is joined`() {
        val words = listOf(
            ReceiptWord("0.43", 1161, 1205, 1208, 1225), ReceiptWord("0.690", 1046, 1206, 1109, 1225),
            ReceiptWord("0300", 1266, 1207, 1330, 1225), ReceiptWord("0526", 782, 1241, 836, 1261),
            ReceiptWord("0450", 501, 1414, 560, 1435), ReceiptWord("1", 408, 1420, 414, 1436),
            ReceiptWord("0.450", 303, 1421, 361, 1440), ReceiptWord("625334", 50, 1449, 131, 1475),
            ReceiptWord("1502090", 132, 1451, 227, 1476)
        )

        val items = ReceiptParser.read(words).items

        assertEquals(listOf(0.45, 0.69), items.map { it.unitPrice })
        assertEquals(listOf(0.45, 0.3), items.map { it.total })
        assertEquals(listOf("6253341502090", "0526"), items.map { it.code })
        assertTrue(items.all { it.isVerified })
    }

    @Test
    fun `a number without a point is not a price when no sum confirms it`() {
        val words = listOf(word("1.250", 400, 100), word("2", 500, 100), word("2.500", 600, 100), word("0.500", 400, 150), word("0700", 600, 150))

        assertEquals(1, ReceiptParser.read(words).items.size)
    }

    @Test
    fun `items of side by side receipts are listed one receipt after the other`() {
        val items = ReceiptParser.read(weighed + packed).items

        assertEquals(listOf(2.75, 1.0, 0.45, 0.89), items.take(4).map { it.unitPrice })
    }

    @Test
    fun `names are kept only when most of the receipt has readable ones`() {
        fun item(y: Int, name: String) = listOf(word(name, 100, y), word("1.250", 400, y), word("2", 500, y), word("2.500", 600, y))

        val latin = ReceiptParser.read(item(100, "Milk") + item(150, "Bread") + item(200, "4s")).items
        val arabic = ReceiptParser.read(item(100, "yiasl") + item(150, "b") + item(200, "4s")).items

        assertEquals(listOf("Milk", "Bread", "4s"), latin.map { it.name })
        assertEquals(listOf("", "", ""), arabic.map { it.name })
    }

    @Test
    fun `the name strip follows a tilted line and leaves the code out`() {
        val words = listOf(
            ReceiptWord("2.750", 322, 1293, 376, 1313), ReceiptWord("1", 420, 1288, 426, 1308),
            ReceiptWord("2.750", 510, 1283, 567, 1302), ReceiptWord("6253003140493", 79, 1322, 245, 1345)
        )

        val name = ReceiptParser.read(words).items.single().nameArea

        assertEquals(322, name.right)
        assertEquals(1322, name.bottom)
        assertTrue(name.left <= 79 && name.top in 1290..1300)
    }

    @Test
    fun `an Arabic layout has the name on the right and the total on the left`() {
        val words = listOf(100, 170).flatMap { y ->
            listOf(word("5.050", 100, y), word("2.020", 220, y), word("2.500", 340, y), word("070${y / 100 + y % 10}", 600, y + 33))
        }

        val items = ReceiptParser.read(words).items

        assertEquals(listOf(2.5, 2.5), items.map { it.unitPrice })
        assertEquals(listOf("0701", "0701"), items.map { it.code })
        assertTrue(items.all { it.nameArea.left >= 400 && it.nameArea.right >= 640 })
    }

    @Test
    fun `text without prices gives nothing`() {
        assertTrue(ReceiptParser.read(listOf(word("Hello", 0, 10), word("2026", 90, 10))).items.isEmpty())
        assertTrue(ReceiptParser.read(emptyList()).items.isEmpty())
    }
}
