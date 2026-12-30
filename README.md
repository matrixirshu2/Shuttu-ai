# SHUTTU AI 0.8.0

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

## 0.8.0 changes
- Mail check: "innu enthokke mail vannu" / "check my email" fetches the last 24 hours (max 10) from the Gmail REST API — From, Subject, snippet — and summarises with Gemini when an AI key is set, else lists them.
  Setup: Settings tab > Gmail token. Get a token at https://developers.google.com/oauthplayground (Gmail API v1 > `gmail.readonly` scope > authorize > Exchange authorization code for tokens > copy Access token), then paste it in Settings. It is stored encrypted (Android Keystore), never commit or share it.
  Limit, honestly: a pasted OAuth access token expires in about 1 hour and there is no refresh token in this version, so mail summary stops until you paste a fresh token. When the token is missing/expired, Shuttu opens the Gmail app instead and says so. Full Google Sign-In (Credential Manager) is a later version.
- Product research: "product research <name>" / "<name> product details ayakk" uses Gemini Google Search grounding with structured headings — Price (currency/where seen, prices change), Key features, Pros, Cons, Alternatives, Verdict — plus real sources from grounding metadata. After the reply, Shuttu asks whether to save it as a note (main UI dialog and floating panel buttons); nothing is saved without your tap.
- Online AI actions added: `mail_check`, `product_research`.

## 0.7.0 changes
- YouTube song/video: "play <song> song on youtube" / "youtube il <paattu> play cheyyu" opens YouTube search results (app, else web). Android cannot confirm playback started, so Shuttu says search opened and asks you to tap the video — it never claims playing.
- Web research: "research <topic>" uses Gemini Google Search grounding, summary plus real sources from grounding metadata (never invented URLs; if no sources return, it says so). Needs internet + AI key.
- WhatsApp: "WhatsApp to Amma: <message>" finds the contact number if Contacts permission is granted, shows a confirmation dialog (main UI and floating panel), then opens WhatsApp with the message prefilled. Never auto-sends; you tap Send in WhatsApp. Without a number match, WhatsApp share opens and you pick the contact.
- Reminders: saved locally then scheduled as exact alarm when allowed; if exact-alarm permission is missing, reply warns time may shift. "alarm at 8 am" opens Clock set-alarm for your confirmation. Boot reschedule skips stale reminders.
- App control: known-package aliases (WhatsApp, YouTube, Chrome, Instagram, Gmail, Maps, Telegram, Facebook, Spotify, Camera, Photos, Clock, Calculator), fuzzy label match, Wi-Fi/Bluetooth/Battery settings screens, go home. Back/recents/scroll still need accessibility (not implemented).
- General questions go to the AI brain and are answered directly; apps open only on explicit request.

## 0.6.1 changes (Muse review)
- WakeService checks microphone permission before starting.
- Brain frequent-apps cast made safe.
- Vosk model asset added locally (CI already downloads it; gitignored).
- Build versions aligned to locally cached AGP 8.5.2 / Kotlin 2.0.20 / SDK 34 for offline build; GitHub Actions build remains the verified APK route until local daemon issue is resolved.
