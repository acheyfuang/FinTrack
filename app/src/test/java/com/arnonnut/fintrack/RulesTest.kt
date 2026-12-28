package com.arnonnut.fintrack

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val words = setOf("OTP", "รหัส")

    @Test
    fun blocksAnyListedWordInAnyCase() {
        assertTrue(isBlocked("Your otp is 000000", words))
        assertTrue(isBlocked("รหัสของคุณคือ 000000", words))
    }

    @Test
    fun acceptsOnlyGoogleScriptUrls() {
        assertTrue(isScriptUrl("https://script.google.com/macros/s/FAKE/exec"))
        assertFalse(isScriptUrl("https://script.google.com/macros/s/FAKE/dev"))
        assertFalse(isScriptUrl("http://script.google.com/macros/s/FAKE/exec"))
        assertFalse(isScriptUrl("https://script.google.com.example.com/exec"))
    }

    @Test
    fun allowsTransactionsAndEmptyWordList() {
        assertFalse(isBlocked("รายการเงินเข้า\nจำนวนเงิน 1.00 บาท", words))
        assertFalse(isBlocked("Your OTP is 000000", emptySet()))
    }
}
