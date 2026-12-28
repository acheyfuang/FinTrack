package com.arnonnut.fintrack

import org.junit.Assert.assertEquals
import org.junit.Test

class KeywordsTest {
    @Test
    fun suggestsTheWordsAroundTheAmount() {
        assertEquals(
            "Payment * paid \${amount} at",
            suggestWords("Payment", "Card 1234. You paid \$1,012.50 at SHOP")
        )
        assertEquals("แจ้งเตือน * เงินเข้า {amount} บาท", suggestWords("แจ้งเตือน", "เงินเข้า 45.00 บาท วันนี้"))
        assertEquals("Hello", suggestWords("Hello", "no number"))
    }

    @Test
    fun sendsOnlyThisAppsKeywords() {
        val entry = Entry(1, 0, "Bank", "Title", "Text\nmore", null)
        val keywords = listOf(
            Keyword("Bank", "paid {amount}", EXPENSE),
            Keyword("Other", "x", INCOME),
            Keyword("Bank", "got\t{amount}", INCOME)
        )
        assertEquals(
            "KEY\n0\tBank\tpaid {amount}\tExpense\tgot {amount}\tIncome\nTitle\nText\nmore",
            messageBody("KEY", entry, keywords)
        )
    }
}
