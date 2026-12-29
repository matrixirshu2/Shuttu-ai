# SHUTTU AI — V1 redesign

SHUTTU is an Android AI companion with voice conversation, a floating character, wake-word support, offline phone commands, reminders, tasks, shopping lists, notes and editable memory.

## V1 design direction

- **Character:** glossy pearl-and-teal robot companion with animated expressions.
- **Voice:** female voice preference, gentle speaking pace, Malayalam and Indian English speech output.
- **Language:** Malayalam, Manglish and English conversation direction.
- **Interface:** premium dark companion home, clear conversation bubbles, voice-first composer, bottom navigation, redesigned personal space and settings.

## Current implementation status

### Updated on the redesign branch
- Rebuilt the Jetpack Compose home screen and navigation visual system.
- Restyled chat, reminders/tasks/shopping/notes/memory, and settings surfaces.
- Replaced the old mascot drawing with a pearl-shell, glass-face, teal-accent companion and mood animation.
- Removed the old exaggerated 1.5x TTS pitch. SHUTTU now prefers a female installed TTS voice when the Android engine exposes one, and uses a gentler rate and pitch.
- Added a mixed-language recognition preference: Malayalam is the preferred language while the speech recognizer can auto-select; English-only remains selectable.

### Still required before calling V1 complete
- A genuine 3D model file (.glb/.gltf) and a runtime renderer. The current mascot is a 2.5D Canvas illustration, not a true 3D model.
- Device testing of female voice availability for both Malayalam and English. Android TTS engines do not guarantee a female voice for every locale.
- Live test of multilingual recognition (Malayalam, Manglish and English) on the target phone.
- Streaming AI responses, proper persistent Room database, secure backend/proxy for AI requests, and release signing.
- End-to-end testing of floating overlay, wake word, reminders, app launching, permissions and lifecycle.

## Build and install

1. Open this repository in Android Studio.
2. Allow Gradle sync to finish.
3. Run the **app** configuration on a physical Android device (Android 8.0+).
4. Grant microphone permission. Grant “Display over other apps” only if you want the floating companion.
5. Add your own Gemini API key in Settings for online AI replies. Never commit API keys.
6. Test English and Malayalam separately, then try mixed Manglish speech.

## Design / implementation notes

See [docs/SHUTTU_V1_REDESIGN.md](docs/SHUTTU_V1_REDESIGN.md) for the complete V1 roadmap, acceptance checklist, and remaining work.
