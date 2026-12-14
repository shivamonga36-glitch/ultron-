# ULTRON

Personal AI assistant for Android (target: Redmi 10 Power, Android 13).

## Web version (0.3)
https://ultron-android.netlify.app (page in `public/`). Web search needs `TAVILY_API_KEY` in Netlify.

## Status
- Starter home screen: builds in GitHub Actions; not yet tested on a device
- AI backend: deployed; tested only with a mocked AI service
- Chat screen: written; not yet tested on a device
- "Hey Ultron" voice (0.3.0, beta): listening service, spoken replies, play a song, lock phone. Builds and command tests run in GitHub Actions; not yet tested on a device
- Memory, search in the app, other phone control, call screening: not implemented
- Launcher icon: temporary placeholder

## Getting the APK
Open the Actions tab, choose the latest "Build APK" run, and download `ultron-debug-apk`.
The release APK is unsigned and cannot be installed until signing is set up.
The debug key is cached between builds. If an update refuses to install, uninstall the old app first.

Never commit API keys to this repository.
