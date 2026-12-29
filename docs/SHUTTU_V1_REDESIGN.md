# SHUTTU V1 redesign — implementation plan

## Product definition

SHUTTU V1 should feel like a friendly, always-available AI companion rather than a settings-heavy utility app. The selected direction is a premium pearl-white 3D robot, a female voice, and Malayalam + Manglish + English support.

## Work completed in this branch

1. **Companion UI:** replaced the plain tab layout with a dark navy/cyan/lavender design system, branded header, companion hero, conversation bubbles, voice-first composer, bottom navigation, and card-based personal space/settings.
2. **Mascot refresh:** replaced the old purple blob character with a glossy pearl robot, dark glass face, teal eyes, antenna light, ear pods, small body and mood-specific expressions. The renderer is shared by the main app and floating overlay.
3. **Speech output:** removed the forced 1.5 pitch. The TTS layer now looks for an installed female voice for the current locale, prefers an offline voice when possible, and uses a gentler rate/pitch. It falls back to the device's best available locale voice if no female voice is exposed.
4. **Language input:** Malayalam mode now supplies Malayalam as a language preference rather than forcing every utterance to Malayalam; this gives compatible Android speech engines an opportunity to detect Malayalam or English. English-only mode remains available. Actual mixed-language recognition is device/service dependent.

## Important honesty about the 3D character

The mascot delivered in this code change is a **2.5D Canvas illustration**. It is not a real 3D mesh. A true 3D character requires a licensed/owned .glb or .gltf model with named animation clips and a runtime renderer. It must not be described as true 3D until that asset is integrated and tested.

### 3D asset specification

- Format: optimized GLB, target under 8 MB for first install.
- Visual: small friendly pearl-white robot, dark glass face, cyan eye glow, subtle lavender accent; no text baked into the model.
- Required clips: idle_loop, listen_loop, think_loop, talk_loop, happy, sad, surprised, walk_loop, run_loop, task_complete.
- Include a neutral pose and consistent origin/pivot so it can be reused in the full-screen hero and floating overlay.
- Provide a fallback static/vector rendering for devices that cannot initialize the 3D renderer.
- Verify licensing and attribution before committing the asset.

## V1 work still required

### P0 — make the current app stable
- Build debug APK with Android Studio and fix all compile errors.
- Test Android 8 through current Android versions, with special attention to Android 13+ notification and Android 14+ foreground-service rules.
- Test overlay drag, edge snap, open/close, hide, permission revocation and app process restart.
- Test wake-word service start/stop, screen lock, battery restrictions, reboot behavior and microphone privacy indicator.
- Test voice output on the actual target device with English and Malayalam language packs installed. Expose the active TTS voice name in Settings so the user can verify the selected voice.
- Test speech recognition in Malayalam script, Manglish transliteration, and English. If mixed recognition is unreliable, provide explicit Malayalam / Auto / English input modes rather than claiming it works.
- Test reminders through reboot and exact-alarm permission changes.

### P1 — finish the companion experience
- Integrate the licensed GLB with an Android 3D renderer and map mood/state changes to animation clips.
- Add mouth/jaw movement driven by speech progress for lip-sync.
- Add a real listening waveform and a clear mic-active indicator.
- Add streaming AI response rendering and cancellation/stop-speaking controls.
- Add voice picker, preview button, speaking speed and pitch settings.
- Add onboarding explaining microphone, overlay, wake word, API key and privacy controls.

### P2 — reliability and release readiness
- Move personal data from SharedPreferences JSON into Room with migrations and backup/export.
- Move AI requests behind a backend/proxy; do not ship a shared API secret in the APK. User-provided keys should remain protected.
- Add unit tests for command parsing, reminder scheduling and state transitions.
- Add UI tests for navigation, chat input, settings and permission recovery.
- Configure release signing, versioning, crash reporting with consent, and a privacy policy.
- Run accessibility checks: touch targets, content descriptions, font scaling, contrast and TalkBack.

## Acceptance checklist

- [ ] Debug APK builds successfully in Android Studio.
- [ ] Main screen and all three navigation destinations render without crashes.
- [ ] Text chat works with and without a network connection (offline commands remain available).
- [ ] English and Malayalam speech output are intelligible; selected voice is verifiable.
- [ ] Malayalam, Manglish and English recognition tested on the target device.
- [ ] Wake word and floating companion work after permission grant and recover after stop/restart.
- [ ] Reminders, tasks, shopping, notes and memory can be created, viewed, edited where supported, and deleted.
- [ ] 3D model and animation clips are integrated before advertising the character as true 3D.
- [ ] No API keys or credentials are committed to Git.

## Suggested implementation order

1. Build and fix the current branch.
2. Install on the target Android phone and complete P0 tests.
3. Finalize/obtain the licensed robot GLB and integrate the renderer.
4. Add voice preview and active-voice diagnostics.
5. Implement streaming chat, Room storage and backend proxy.
6. Complete UI/accessibility tests and generate a signed release APK.
