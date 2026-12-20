package com.ultron.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandTest {
    @Test fun locksPhone() {
        listOf("lock the phone", "Hey Ultron lock the phone.", "phone lock karo", "फ़ोन लॉक करो")
            .forEach { assertEquals(it, Command.Lock, Command.parse(it)) }
    }

    @Test fun playsSongs() {
        assertEquals(Command.Play("kesariya"), Command.parse("play Kesariya"))
        assertEquals(Command.Play("kesariya"), Command.parse("Kesariya bajao"))
        assertEquals(Command.Play("this song"), Command.parse("hey ultron play this song"))
    }

    @Test fun otherControls() {
        assertEquals(Command.Open("youtube"), Command.parse("YouTube kholo"))
        assertEquals(Command.Torch(false), Command.parse("torch band karo"))
        assertEquals(Command.Volume(true), Command.parse("volume up"))
    }

    @Test fun opensAppsSpokenInHindi() {
        assertEquals(Command.Open("youtube"), Command.parse("यूट्यूब खोलो"))
        assertEquals(Command.Open("whatsapp"), Command.parse("ओपन व्हाट्सएप"))
        assertEquals(Command.Open("instagram"), Command.parse("इंस्टाग्राम ऐप खोल दो"))
        assertEquals(Command.Open("playstore"), Command.parse("प्ले स्टोर खोलो"))
    }

    @Test fun leavesChatAlone() {
        listOf("how do I lock my phone?", "what is a playlist", "mujhe kahani sunao")
            .forEach { assertNull(it, Command.parse(it)) }
    }
}
