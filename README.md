# SHUTTU AI 0.6.1

## Implemented, awaiting device testing
Floating character (drag, edge snap, tap for chat window, double-tap to shrink, hold to hide), "Hey Shuttu" wake word (on-device, Vosk),
voice conversation, offline commands, app launching, go home,
reminders, tasks, shopping, notes (text and audio), editable memory.

## Awaiting API key
AI chat, natural Malayalam/Manglish understanding, emotional replies.

## Not implemented
True 3D character, lip-sync, walking to the real app icon, streaming replies, voice emotion, backend, Room database, modular structure, signed release APK.

## Setup
1. Actions > Build APK > latest run > download `shuttu-debug-apk`, unzip, uninstall the old app, install.
2. Settings tab: paste a key from https://aistudio.google.com/apikey (never commit keys).
3. Float button: allow "Display over other apps".
4. Settings tab > Hey Shuttu > Start. Say "Hey Shuttu", wait for the greeting, then speak.

## Limits
The wake word matches the English sound "hey shuttle" and may miss or misfire. Restart it after a reboot.
Some phone makers stop background services; set battery to Unrestricted.

## 0.6.1 changes (Muse review)
- WakeService checks microphone permission before starting.
- Brain frequent-apps cast made safe.
- Vosk model asset added locally (CI already downloads it; gitignored).
- Build versions aligned to locally cached AGP 8.5.2 / Kotlin 2.0.20 / SDK 34 for offline build; GitHub Actions build remains the verified APK route until local daemon issue is resolved.
