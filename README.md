# ULTRON

Personal AI assistant for Android (target: Redmi 10 Power, Android 13).

## Status
- Starter home screen: builds in GitHub Actions; not yet tested on a device
- AI backend: written and tested with a mocked AI service; not yet deployed
- Chat screen, voice, wake word, memory, search, phone control, call screening: not implemented
- Launcher icon: temporary placeholder

## Getting the APK
Open the Actions tab, choose the latest "Build APK" run, and download `ultron-debug-apk`.
The release APK is unsigned and cannot be installed until signing is set up.
Each cloud build uses a new debug key, so uninstall the old app before installing a newer one.

Never commit API keys to this repository.
