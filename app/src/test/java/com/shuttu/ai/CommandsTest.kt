package com.shuttu.ai

import com.shuttu.ai.brain.Commands
import com.shuttu.ai.character.EmotionDetector
import com.shuttu.ai.character.Mood
import com.shuttu.ai.character.voiceStyle
import com.shuttu.ai.voice.GeminiTts
import java.util.Base64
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

    @Test fun youtubeAndResearch() {
        assertEquals("malayalam melody", Commands.youtubeQuery("play malayalam melody song on youtube"))
        assertNotNull(Commands.youtubeQuery("youtube il oru paattu play cheyyu"))
        assertNull(Commands.youtubeQuery("what is youtube"))
        assertEquals("kerala weather today", Commands.researchQuery("research kerala weather today"))
        assertNull(Commands.researchQuery("how are you"))
    }

    @Test fun whatsappDraft() {
        val d = Commands.whatsapp("WhatsApp to Amma: njan varunnu")!!
        assertEquals("Amma", d.contact)
        assertEquals("njan varunnu", d.message)
        assertNull(Commands.whatsapp("open whatsapp"))
    }

    @Test fun mailAndProduct() {
        assertTrue(Commands.isMailCheck("innu enthokke mail vannu"))
        assertTrue(Commands.isMailCheck("check my email"))
        assertFalse(Commands.isMailCheck("open gmail"))
        assertEquals("wireless earbuds", Commands.productQuery("product research wireless earbuds"))
        assertEquals("iphone 16", Commands.productQuery("iphone 16 product details ayakk"))
        assertNull(Commands.productQuery("research kerala weather"))
    }

    @Test fun secrets() {
        assertTrue(Commands.isSecret("my password is abc"))
        assertFalse(Commands.isSecret("I like tea"))
    }

    @Test fun emotions() {
        assertEquals(Mood.SAD, EmotionDetector.detect("innu mood sheriyalla"))
        assertEquals(Mood.SAD, EmotionDetector.detect("എനിക്ക് വിഷമം ആണ്"))
        assertEquals(Mood.ANGRY, EmotionDetector.detect("enikk deshyam varunnu"))
        assertEquals(Mood.STUBBORN, EmotionDetector.detect("vashi aanu, pattilla"))
        assertEquals(Mood.HAPPY, EmotionDetector.detect("santhosham! jayichu"))
        assertEquals(Mood.EXCITED, EmotionDetector.detect("adipoli!!"))
        assertNull(EmotionDetector.detect("open whatsapp"))
        // Shuttu calms anger/sadness instead of mirroring it.
        assertEquals(Mood.CALM, EmotionDetector.replyMoodFor(Mood.ANGRY))
        assertEquals(Mood.CALM, EmotionDetector.replyMoodFor(Mood.SAD))
        assertEquals(Mood.ANGRY, Mood.fromTag("deshyam"))
        assertEquals(Mood.STUBBORN, Mood.fromTag("Vashi"))
        assertNull(Mood.fromTag("banana"))
    }

    @Test fun voiceStylesDiffer() {
        assertTrue(Mood.SAD.voiceStyle().rate < Mood.EXCITED.voiceStyle().rate)
        assertTrue(Mood.ANGRY.voiceStyle().pitch < Mood.HAPPY.voiceStyle().pitch)
        assertTrue(Mood.SAD.voiceStyle().volume < 1f)
        assertEquals(1f, Mood.EXCITED.voiceStyle().scaled(0f).pitch, 0.001f)
    }

    @Test fun cloudVoicePromptAndBody() {
        // Emotion is steered by the style prompt, words stay exact.
        assertTrue(GeminiTts.styleFor(Mood.SAD).contains("sad"))
        assertTrue(GeminiTts.styleFor(Mood.STUBBORN).contains("vashi"))
        assertTrue(GeminiTts.styleFor(Mood.ANGRY).contains("mock-angry"))
        assertTrue(GeminiTts.prompt("ഹായ്!", Mood.HAPPY).contains("ഹായ്!"))
        assertTrue(GeminiTts.styleFor(Mood.HAPPY, 0f).contains("hint of emotion"))
        val body = GeminiTts.requestBody("say \"hi\"", Mood.HAPPY, "Puck")
        assertTrue(body.contains("\"responseModalities\":[\"AUDIO\"]"))
        assertTrue(body.contains("\"voiceName\":\"Puck\""))
        assertTrue(body.contains("say \\\"hi\\\""))
        // Unknown voices fall back to the default instead of erroring.
        assertEquals("Kore", GeminiTts.sanitizeVoice("banana"))
        assertEquals("Puck", GeminiTts.sanitizeVoice(" puck "))
    }

    @Test fun cloudVoiceParseAudio() {
        val pcm = ByteArray(48_000) { (it % 251).toByte() } // 1s at 24kHz 16-bit
        val b64 = Base64.getEncoder().encodeToString(pcm)
        val json = """{"candidates":[{"content":{"parts":[{"inlineData":""" +
            """{"mimeType":"audio/L16;codec=pcm;rate=24000","data":"$b64"}}]}}]}"""
        val audio = GeminiTts.parseAudio(json)!!
        assertEquals(24_000, audio.sampleRate)
        assertEquals(48_000, audio.bytes.size)
        assertEquals(1.0, audio.durationSeconds, 0.001)
        assertNull(GeminiTts.parseAudio("""{"candidates":[]}"""))
        assertNull(GeminiTts.parseAudio("not json"))
    }
}
