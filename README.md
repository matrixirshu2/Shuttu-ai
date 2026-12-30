# SHUTTU AI 0.10.0

## Implemented, awaiting device testing
Floating character (drag, edge snap, tap for chat window, double-tap to shrink, hold to hide), "Hey Shuttu" wake word (on-device, Vosk),
voice conversation, offline commands, app launching, go home,
reminders, tasks, shopping, notes (text and audio), editable memory.

## Awaiting API key
AI chat, natural Malayalam/Manglish understanding, emotional replies.

## Not implemented
True 3D character, lip-sync, walking to the real app icon, streaming replies, backend, Room database, modular structure, signed release APK.

## Setup
1. Actions > Build APK > latest run > download `shuttu-debug-apk`, unzip, uninstall the old app, install.
2. Settings tab: paste a key from https://aistudio.google.com/apikey (never commit keys).
3. Float button: allow "Display over other apps".
4. Settings tab > Hey Shuttu > Start. Say "Hey Shuttu", wait for the greeting, then speak.

## Limits
The wake word matches the English sound "hey shuttle" and may miss or misfire. Restart it after a reboot.
Some phone makers stop background services; set battery to Unrestricted.

## 0.10.0 changes — cloud voice (Gemini TTS)
- Real emotional voice: replies are spoken by Gemini native TTS using your own Gemini key (the same key as the AI brain — no extra account, key stays encrypted on the phone and is sent only to Google). Each mood gets its own style prompt (happy/laughing/excited, sad comforting, playful mock-angry, vashi pouty, calm...), scaled by the Voice emotion intensity slider. Malayalam and Manglish are spoken with a Malayalam accent, words unchanged.
- Settings > Cloud voice: on/off toggle (default on) and voice choice — Kore (firm, friendly), Puck (upbeat), Zephyr (bright), Aoede (breezy), Leda (youthful), Charon (deep, calm). The emotion test buttons use the cloud voice too, so you can hear each mood before chatting.
- Playback: Gemini returns raw 24 kHz PCM, played through AudioTrack; the orb pulses while speaking and the voice conversation continues after, same as before. Tapping Talk or a new reply interrupts cloud speech.
- Honest limits: needs internet and the AI key. TTS models are Preview (`gemini-3.1-flash-tts-preview`, falling back to `gemini-2.5-flash-preview-tts`) and share your key's free quota — heavy talking can hit the free limit (429), and long replies over ~700 characters stay on phone TTS to save quota. Offline, no key, quota finished or any error: Shuttu automatically falls back to the phone TTS with per-mood pitch/speed/volume, so it never goes silent. Cloud replies also start a little slower than local TTS while the audio is generated.

## 0.9.0 changes — Jarvis redesign + emotional voice
- New look: dark premium Jarvis HUD — deep navy, electric cyan, glowing orb core with rotating HUD rings and tick marks. Shuttu's face stays inside the core; the floating overlay uses the same orb.
- Mood colours: happy green, laughing yellow, excited pink, sad blue, angry red, stubborn (vashi) orange, calm teal, listening green ripples, thinking violet fast rings, sleeping dim indigo. Brows/eyes/mouth change per mood (angry brows, vashi pout, sad droop...). Header status chip shows the live mood; chat is now HUD bubbles.
- Emotion in voice: each mood speaks with its own TTS pitch/rate/volume — sad low/slow/soft, angry low/fast/loud, vashi high and clipped, excited high/fast, calm slow/soft. Settings > Voice emotion: intensity slider (0% = flat) plus tap-to-hear test buttons for സന്തോഷം/ചിരി/excited/അത്ഭുതം/സങ്കടം/ദേഷ്യം/വാശി/ശാന്തം. Best installed voice for Malayalam/English is picked automatically; emoji/markdown/URLs are no longer read aloud.
  Honest limit: Android TTS has no true emotion engine — this is prosody (pitch/speed/volume), so it sounds more expressive, not human. A real emotional voice needs a cloud TTS provider later.
- Emotion detection: offline keyword detection in Malayalam/Manglish/English (mood sheriyalla, deshyam, vashi, adipoli...) and the AI's mood tag online (synonyms like deshyam/vashi understood). Shuttu comforts sadness and calms anger instead of mirroring it; playful deshyam/vashi only when joking. Personality prompt: friendly Jarvis companion, never claims human feelings, never manipulative.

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
