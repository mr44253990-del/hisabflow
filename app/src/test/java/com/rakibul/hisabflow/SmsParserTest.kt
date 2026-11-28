package com.rakibul.hisabflow

import com.rakibul.hisabflow.util.SmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SMS parser tests. All sample texts are realistic Bangladeshi bank /
 * mobile-banking SMS formats written for the test — never real user data.
 */
class SmsParserTest {

    @Test
    fun `bkash sender is recognised`() {
        assertTrue(SmsParser.isBankSender("bKash"))
        assertTrue(SmsParser.isBankSender("BKASH"))
        assertTrue(SmsParser.isBankSender("16216"))
        assertTrue(SmsParser.isBankSender("Nagad"))
        assertTrue(SmsParser.isBankSender("16247"))
        assertTrue(SmsParser.isBankSender("Rocket"))
        assertTrue(SmsParser.isBankSender("16277"))
        assertTrue(SmsParser.isBankSender("DBBL"))
        assertTrue(SmsParser.isBankSender("BRAC BANK"))
    }

    @Test
    fun `non-bank senders are rejected`() {
        assertFalse(SmsParser.isBankSender("GP"))
        assertFalse(SmsParser.isBankSender("01712345678"))
        assertFalse(SmsParser.isBankSender("Friend"))
        assertFalse(SmsParser.isBankSender(""))
    }

    @Test
    fun `bkash cash in parses amount type and merchant`() {
        val body = "Cash In Tk 5,000.00 from 01XXXXXXXXX successful. " +
            "Fee Tk 0.00. Balance Tk 12,345.67. TrxID 9AB123CD45."
        val parsed = SmsParser.parseSms(body, "bKash", 1_764_000_000_000L)
        assertEquals(500_000L, parsed?.amountMinor)
        assertEquals("INCOME", parsed?.type)
        // Counterparty is a phone number, so the sender name is the fallback.
        assertEquals("bKash", parsed?.merchant)
    }

    @Test
    fun `bkash payment parses merchant name`() {
        val body = "You have sent Tk 850.00 to Daraz Online Shopping. " +
            "Fee Tk 0.00. Balance Tk 3,200.00. TrxID 8XY234ZZ11."
        val parsed = SmsParser.parseSms(body, "bKash", 1_764_000_000_000L)
        assertEquals(85_000L, parsed?.amountMinor)
        assertEquals("EXPENSE", parsed?.type)
        assertEquals("Daraz Online Shopping", parsed?.merchant)
    }

    @Test
    fun `nagad cash out parses amount and type`() {
        val body = "Nagad: Cash Out Tk 2,000.00 to 018XXXXXXXX successful. " +
            "Charge Tk 14.90. Balance Tk 500.00."
        val parsed = SmsParser.parseSms(body, "Nagad", 1_764_000_000_000L)
        assertEquals(200_000L, parsed?.amountMinor)
        assertEquals("EXPENSE", parsed?.type)
    }

    @Test
    fun `rocket received parses merchant with dotted name`() {
        val body = "Rocket: Tk 1,500.00 received from Md. Rahim. " +
            "Balance Tk 7,000.00."
        val parsed = SmsParser.parseSms(body, "Rocket", 1_764_000_000_000L)
        assertEquals(150_000L, parsed?.amountMinor)
        assertEquals("INCOME", parsed?.type)
        assertEquals("Md. Rahim", parsed?.merchant)
    }

    @Test
    fun `bank debit sms parses amount and type`() {
        val body = "Dear Customer, Tk 12,500.00 debited from your A/C " +
            "XXXX1234 on 28-Nov-2026. Avl Bal Tk 45,000.00. - BRAC BANK"
        val parsed = SmsParser.parseSms(body, "BRAC BANK", 1_764_000_000_000L)
        assertEquals(1_250_000L, parsed?.amountMinor)
        assertEquals("EXPENSE", parsed?.type)
    }

    @Test
    fun `bank credit sms is income`() {
        val body = "Your A/C XXXX5678 credited with BDT 25,000.00 on " +
            "28-Nov-2026. Salary credited. Avl Bal BDT 60,000.00."
        val parsed = SmsParser.parseSms(body, "EBL", 1_764_000_000_000L)
        assertEquals(2_500_000L, parsed?.amountMinor)
        assertEquals("INCOME", parsed?.type)
    }

    @Test
    fun `amount inside a numeric date is not taken as the amount`() {
        // No money marker before the date: the date numbers must not parse.
        val body = "Your OTP is 12/03/2026. Do not share it."
        assertNull(SmsParser.parseAmountMinor(body))
    }

    @Test
    fun `non-bank sms is not parsed`() {
        assertNull(
            SmsParser.parseSms("You have sent Tk 500.00 to a friend.", "GP", 0L)
        )
    }

    @Test
    fun `bank sms without an amount is not parsed`() {
        assertNull(
            SmsParser.parseSms("Your account statement is ready.", "bKash", 0L)
        )
    }

    @Test
    fun `bengali digits in amount parse correctly`() {
        val body = "Cash In Tk ৫,০০০.০০ successful. Balance Tk ১২,০০০.০০."
        val parsed = SmsParser.parseSms(body, "bKash", 1_764_000_000_000L)
        assertEquals(500_000L, parsed?.amountMinor)
    }

    @Test
    fun `reference is stable for the same sms`() {
        val body = "Cash In Tk 1,000.00 successful."
        val a = SmsParser.parseSms(body, "bKash", 1_764_000_000_000L)
        val b = SmsParser.parseSms(body, "bKash", 1_764_000_000_000L)
        assertEquals(a?.reference, b?.reference)
        assertTrue((a?.reference ?: "").startsWith("SMS-"))
    }
}
