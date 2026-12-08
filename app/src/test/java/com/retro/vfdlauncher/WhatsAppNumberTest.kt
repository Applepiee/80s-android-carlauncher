package com.retro.vfdlauncher

import com.retro.vfdlauncher.data.phone.WhatsApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppNumberTest {

    @Test
    fun sameNumberAcrossFormats() {
        assertTrue(WhatsApp.sameNumber("+32 470 12 34 56", "32470123456@s.whatsapp.net"))
        assertTrue(WhatsApp.sameNumber("0470 12 34 56", "+32 470 12 34 56"))
        assertTrue(WhatsApp.sameNumber("+32 (0)470-12.34.56", "+32470123456"))
        assertFalse(WhatsApp.sameNumber("+32 470 12 34 56", "+32 470 12 34 57"))
        assertFalse(WhatsApp.sameNumber("", "+32 470 12 34 56"))
        assertFalse(WhatsApp.sameNumber("112", "112"))
    }

    @Test
    fun displayNumberFromTheVoiceCallLabel() {
        assertEquals("+32 470 12 34 56", WhatsApp.displayNumber("Voice call +32 470 12 34 56", "32470123456@s.whatsapp.net"))
        assertEquals("+32 470 12 34 56", WhatsApp.displayNumber("Spraakoproep +32 470 12 34 56", null))
    }

    @Test
    fun displayNumberFallsBackToTheWhatsAppId() {
        assertEquals("+32470123456", WhatsApp.displayNumber("Voice call", "32470123456@s.whatsapp.net"))
        assertEquals("+32470123456", WhatsApp.displayNumber(null, "32470123456@s.whatsapp.net"))
        assertEquals("", WhatsApp.displayNumber(null, null))
    }
}
