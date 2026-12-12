package com.retro.vfdlauncher

import com.retro.vfdlauncher.data.phone.ActionInfo
import com.retro.vfdlauncher.data.phone.CallParser
import com.retro.vfdlauncher.data.phone.CallStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallParserTest {

    private fun acts(vararg t: String) = t.map { ActionInfo(it) }

    @Test
    fun ringingWithButtons() {
        val (stage, name, number) = CallParser.read("Sarah", "Incoming call", acts("Decline", "Answer"))
        assertEquals(CallStage.RINGING, stage)
        assertEquals("Sarah", name)
        assertNull(number)
        assertEquals(1, CallParser.answerIndex(acts("Decline", "Answer")))
        assertEquals(0, CallParser.hangUpIndex(acts("Decline", "Answer")))
    }

    @Test
    fun dutchActiveCallWithNumberOnly() {
        val (stage, name, number) = CallParser.read("+32 470 12 34 56", "Lopend gesprek", acts("Ophangen"))
        assertEquals(CallStage.ACTIVE, stage)
        assertEquals("+32 470 12 34 56", name)
        assertNull(number)
    }

    @Test
    fun incomingWithoutButtonsIsTheFallback() {
        val (stage, name, number) = CallParser.read("Incoming call", "+32 475 98 76 54", emptyList())
        assertEquals(CallStage.RINGING_NO_BUTTONS, stage)
        assertEquals("+32 475 98 76 54", name)
        assertNull(number)
    }

    @Test
    fun outgoing() {
        val (stage, name, _) = CallParser.read("Mom", "Calling…", acts("Hang up"))
        assertEquals(CallStage.CALLING, stage)
        assertEquals("Mom", name)
    }

    @Test
    fun whatsAppIncomingVoiceCall() {
        val actions = acts("Decline", "Answer")
        val (stage, name, number) = CallParser.read("Sarah", "Incoming voice call", actions)
        assertEquals(CallStage.RINGING, stage)
        assertEquals("Sarah", name)
        assertNull(number)
    }

    @Test
    fun whatsAppDutchIncoming() {
        val actions = acts("Weigeren", "Beantwoorden")
        val (stage, name, _) = CallParser.read("Mama", "Inkomend spraakgesprek", actions)
        assertEquals(CallStage.RINGING, stage)
        assertEquals("Mama", name)
        assertEquals(0, CallParser.hangUpIndex(actions))
    }

    @Test
    fun whatsAppOutgoingRingingIsStillCalling() {
        // On WhatsApp "Ringing…" means the other side is ringing: still our outgoing call.
        val (stage, name, _) = CallParser.read("Jan", "Ringing…", acts("Hang up"))
        assertEquals(CallStage.CALLING, stage)
        assertEquals("Jan", name)
        assertEquals(CallStage.CALLING, CallParser.read("Jan", "Gaat over…", acts("Ophangen")).first)
    }

    @Test
    fun whatsAppOngoingCall() {
        val (stage, name, _) = CallParser.read("Garage", "Ongoing voice call", acts("Hang up"))
        assertEquals(CallStage.ACTIVE, stage)
        assertEquals("Garage", name)
    }

    @Test
    fun ringingWithoutAnyButtonIsIncoming() {
        assertEquals(CallStage.RINGING_NO_BUTTONS, CallParser.read("Sarah", "Ringing", emptyList()).first)
    }

    @Test
    fun appWordForTheCallBar() {
        assertEquals("WHATSAPP", CallParser.appWord("com.whatsapp"))
        assertEquals("WHATSAPP", CallParser.appWord("com.whatsapp.w4b"))
        assertEquals("PHONE", CallParser.appWord("com.nwd.android.phone"))
        assertEquals("PHONE", CallParser.appWord("com.atoto.btphone"))
        assertEquals("PHONE", CallParser.appWord("com.android.dialer"))
        assertTrue(CallParser.isCall(null, "com.nwd.android.phone", ongoing = true, actions = acts("Answer")))
    }

    @Test
    fun recognisesOngoingWhatsAppCallsWithoutCategory() {
        assertTrue(CallParser.isCall(null, "com.whatsapp", ongoing = true, actions = acts("Hang up")))
        assertFalse(CallParser.isCall(null, "com.whatsapp", ongoing = false, actions = acts("Reply", "Mark as read")))
    }

    @Test
    fun recognisesCallNotifications() {
        assertTrue(CallParser.isCall("call", "com.anything", ongoing = false, actions = emptyList()))
        assertTrue(CallParser.isCall(null, "com.atoto.btphone", ongoing = true, actions = acts("Answer")))
        assertFalse(CallParser.isCall(null, "com.atoto.btphone", ongoing = true, actions = acts("Play", "Next")))
        assertFalse(CallParser.isCall(null, "com.google.android.apps.maps", ongoing = true, actions = acts("Exit")))
    }
}
