# SHUTTU AI — V1 redesign

SHUTTU is an Android AI companion with voice conversation, a floating character, wake-word support, offline phone commands, reminders, tasks, shopping lists, notes and editable memory.

## V1 design direction

- **Character:** glossy pearl-and-teal robot companion with animated expressions.
- **Voice:** female voice preference, gentle speaking pace, Malayalam and Indian English speech output.
- **Language:** Malayalam, Manglish and English conversation direction.
- **Interface:** premium dark companion home, clear conversation bubbles, voice-first composer, bottom navigation, redesigned personal space and settings.

## Status (0.8)

New, untested on a phone: play a song (YouTube Music, else YouTube), WhatsApp message drafting (you press Send),
research with Google Search. All need the API key.

**Tested (automated unit tests only, no physical device):** tap gestures, voice handoff, app-name detection and matching,
launch order and result, emotion-to-voice mapping, speech interruption, conversation continuation, audio mouth levels, command parsing.

**Implemented, awaiting device testing:** tap floating Shuttu to talk (no overlay text box), run/jump/bounce then real app launch,
listening again after replies, wake word, overlay, reminders and lists.

**Needs your API key (not yet verified with a live key):** AI replies, Gemini neural voice (falls back to the phone voice).

**Not done:** true 3D model, streaming, Room, backend.

**Limits:** Android does not give other apps' icon positions, so Shuttu animates to a spot on screen.
After opening another app, listening does not restart by itself; tap Shuttu or say "Hey Shuttu".

## Voice provider setup
Settings > AI connection: save your Gemini key. Settings > Voice: keep "Neural expressive voice" on, pick Leda, Kore or Aoede,
tap Test voice, wait, then Check result. Free-tier limits apply.

## Signed release APK
Add repository secrets SIGNING_KEYSTORE_BASE64, SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS and SIGNING_KEY_PASSWORD.
Never commit the keystore.

## Build and install

1. Open this repository in Android Studio.
2. Allow Gradle sync to finish.
3. Run the **app** configuration on a physical Android device (Android 8.0+).
4. Grant microphone permission. Grant “Display over other apps” only if you want the floating companion.
5. Add your own Gemini API key in Settings for online AI replies. Never commit API keys.
6. Test English and Malayalam separately, then try mixed Manglish speech.

## Design / implementation notes

See [docs/SHUTTU_V1_REDESIGN.md](docs/SHUTTU_V1_REDESIGN.md) for the complete V1 roadmap, acceptance checklist, and remaining work.
