package com.shuttu.ai

import com.shuttu.ai.brain.Commands
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class CommandsTest {
    @Test fun openApps() {
        assertEquals("youtube", Commands.appName("Open YouTube."))
        assertEquals("whatsapp", Commands.appName("Shuttu, WhatsApp open cheyyu."))
        assertNull(Commands.appName("how are you"))
    }

    @Test fun reminderTimes() {
        val now = Calendar.getInstance().apply { clear(); set(2026, 0, 10, 12, 0) }
        assertEquals(now.timeInMillis + 600_000, Commands.reminderTime("remind me in 10 minutes", now))
        val t = Calendar.getInstance().apply { timeInMillis = Commands.reminderTime("naale ravile 8 manikku", now)!! }
        assertEquals(11, t.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, t.get(Calendar.HOUR_OF_DAY))
    }

    @Test fun controls() {
        assertEquals("home", Commands.control("Shuttu, go home."))
        assertNull(Commands.control("I want to go home early"))
    }

    @Test fun secrets() {
        assertTrue(Commands.isSecret("my password is abc"))
        assertFalse(Commands.isSecret("I like tea"))
    }
}
