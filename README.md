# ULTRON

Personal AI assistant for Android (target: Redmi 10 Power, Android 13).

## Web version (0.3)
https://ultron-android.netlify.app (page in `public/`). Web search needs `TAVILY_API_KEY` in Netlify.

## Android app setup
Paste a free Gemini key in Settings. The app talks to Gemini directly and needs no server or password.

## Status
- Starter home screen: builds in GitHub Actions; not yet tested on a device
- AI backend: deployed; tested only with a mocked AI service
- Chat screen: written; not yet tested on a device
- Android voice input, spoken replies, five modes with intros, globe screen (0.4): written; not yet tested on a device
- Modes: ULTRON, NOVA, TARA, SHIKARI, PARI. Tap one or say "nova ko bulao"
- Android wake word, memory, search, phone control, call screening: not implemented
- Launcher icon: red globe and hexagon design

## Getting the APK
Open the Actions tab, choose the latest "Build APK" run, and download `ultron-debug-apk`.
The release APK is unsigned and cannot be installed until signing is set up.
The debug key is cached between builds. If an update refuses to install, uninstall the old app first.

Never commit API keys to this repository.

## Hey ULTRON and phone control (0.6)
Settings has the on/off button and the permissions. Wake word detection runs on the phone (Vosk).
Commands: lock the phone, play a song, open an app, torch, volume. Anything else is answered by Gemini.
Not yet tested on a device. Not implemented: calls, messages, alarms, call screening, start on reboot.
