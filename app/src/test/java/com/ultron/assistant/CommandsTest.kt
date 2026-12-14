package com.ultron.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandsTest {
    private fun run(heard: String) = parseCommand(afterWake(heard)!!)

    @Test fun wakeWordIsRequired() = assertNull(afterWake("play kesariya"))
    @Test fun wakeAlone() = assertEquals(Command.Wake, run("Hey Ultron"))
    @Test fun lock() {
        assertEquals(Command.Lock, run("hey ultron lock the phone"))
        assertEquals(Command.Lock, run("Ultron phone lock kar do"))
    }
    @Test fun play() {
        assertEquals(Command.Play("kesariya"), run("hey ultron play the song kesariya"))
        assertEquals(Command.Play("kesariya"), run("hey ultron kesariya gaana bajao"))
        assertEquals(Command.Play(""), run("hey ultron play this song"))
    }
    @Test fun otherSentencesGoToChat() {
        assertEquals(Command.Ask("how do i lock a door"), run("hey ultron how do I lock a door"))
    }
}
