package com.shuttu.ai

import com.shuttu.ai.brain.*
import com.shuttu.ai.character.Mood
import com.shuttu.ai.overlay.Gesture
import com.shuttu.ai.overlay.Gestures
import com.shuttu.ai.voice.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VoiceFlowTest {
    @Test fun floatingTapStartsListening() {
        assertEquals(Gesture.LISTEN, Gestures.onRelease(false, 10_000))
        assertEquals(Gesture.RESIZE, Gestures.onRelease(false, 100))
        assertEquals(Gesture.MOVE, Gestures.onRelease(true, 10_000))
    }

    @Test fun noOverlayTextPanelExists() {
        assertTrue(runCatching { Class.forName("com.shuttu.ai.overlay.ChatPanel") }.isFailure)
    }

    @Test fun handoffWaitsForTheWindow() {
        val h = Handoff().apply { request("listen") }
        assertNull(h.take(false))
        assertEquals("listen", h.take(true))
        assertNull(h.take(true))
    }

    @Test fun appIntentAndMatch() {
        val name = Commands.appName("WhatsApp open cheyyu")!!
        assertEquals(1, AppMatcher.find(name, listOf("WhatsApp Business", "WhatsApp")))
        assertNull(AppMatcher.find("zz", listOf("WhatsApp")))
    }

    @Test fun launchOrderAndResult() = runBlocking {
        val seen = mutableListOf<String>()
        assertTrue(launchWithAnimation({ seen.add(it.name) }) { seen.add("LAUNCH"); true })
        assertEquals(listOf("THINKING", "RUNNING", "JUMPING", "LAUNCH", "TASK_DONE"), seen)
        seen.clear()
        assertFalse(launchWithAnimation({ seen.add(it.name) }) { false })
        assertEquals("SAD", seen.last())
    }

    @Test fun moodToVoice() {
        assertEquals("gentle, soft and empathetic", Emotion.of(Mood.SAD).voiceStyle)
        assertEquals(Emotion.EXCITED, Emotion.parse("excited"))
        assertEquals(Emotion.CARING, Emotion.parse("unknown"))
    }

    @Test fun interruptionMakesOldSpeechStale() {
        val gate = SpeechGate()
        val first = gate.next()
        gate.next()
        assertFalse(gate.isCurrent(first))
    }

    @Test fun conversationContinues() {
        val c = Conversation()
        c.voiceInput("hello")
        assertTrue(c.listenAgain(true))
        assertFalse(c.listenAgain(false))
        c.voiceInput("bye")
        assertFalse(c.listenAgain(true))
    }

    @Test fun mouthFollowsAudio() {
        val loud = ByteArray(2400) { if (it % 2 == 1) 0x40 else 0 }
        val levels = Audio.levels(Audio.asWav(ByteArray(2400) + loud))
        assertEquals(0f, levels.first(), 0.01f)
        assertEquals(1f, levels.last(), 0.01f)
    }
}
