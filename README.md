# SHUTTU AI 0.3

## Implemented, awaiting device testing
Floating character (drag, edge snap, tap to talk, double-tap to shrink, hold to hide), "Hey Shuttu" wake word (on-device, Vosk),
voice conversation, offline commands, app launching, phone controls (back, home, recents, notifications, scroll),
reminders, tasks, shopping, notes (spoken notes are saved as text), editable memory.

## Awaiting API key
AI chat, natural Malayalam/Manglish understanding, emotional replies.

## Not implemented
True 3D character, lip-sync, walking to the real app icon, chat window inside the overlay, audio voice notes,
streaming replies, voice emotion, backend, Room database, modular structure, signed release APK.

## Setup
1. Actions > Build APK > latest run > download `shuttu-debug-apk`, unzip, uninstall the old app, install.
2. Settings tab: paste a key from https://aistudio.google.com/apikey (never commit keys).
3. Float button: allow "Display over other apps".
4. Settings tab > Hey Shuttu > Start. Say "Hey Shuttu", wait for the greeting, then speak.
5. Phone controls: enable in Accessibility. If greyed out: App info > menu > Allow restricted settings.

## Limits
The wake word matches the English sound "hey shuttle" and may miss or misfire. Restart it after a reboot.
Some phone makers stop background services; set battery to Unrestricted.
