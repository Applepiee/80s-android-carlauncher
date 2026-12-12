package com.retro.vfdlauncher

import com.retro.vfdlauncher.data.phone.PhoneNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {

    @Test
    fun sameNumberAcrossFormats() {
        assertTrue(PhoneNumbers.same("+32 470 12 34 56", "0032470123456"))
        assertTrue(PhoneNumbers.same("0470 12 34 56", "+32 470 12 34 56"))
        assertTrue(PhoneNumbers.same("+32 (0)470-12.34.56", "+32470123456"))
        assertFalse(PhoneNumbers.same("+32 470 12 34 56", "+32 470 12 34 57"))
        assertFalse(PhoneNumbers.same("", "+32 470 12 34 56"))
        assertFalse(PhoneNumbers.same("112", "112"))
    }

    @Test
    fun dialableKeepsDiallingCharacters() {
        assertEquals("+32470123456", PhoneNumbers.dialable("+32 (470) 12-34-56"))
        assertEquals("*21#", PhoneNumbers.dialable("*21#"))
    }
}
