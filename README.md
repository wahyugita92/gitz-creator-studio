# Gitz Creator Studio

A lightweight, open-source Android companion for YouTube channel management.

**Status:** prototype / MVP shell (v0.1.0). This first build contains the app shell and dashboard UI. It does not yet connect to Google or display live YouTube data.

## Goals
- Lightweight Android app, targeting Android 8.1 (API 27) and newer
- Official YouTube APIs only
- Google OAuth sign-in; never collect a user's Google password
- Channel overview, video list, analytics, and comment management as API permissions allow

## Build
1. Install Android Studio (current stable) and a compatible JDK (Android Studio's bundled JBR is recommended).
2. Open this folder in Android Studio.
3. Allow Gradle sync and install Android SDK Platform 35 if prompted.
4. Connect an Android phone with USB debugging enabled, or create an emulator.
5. Press **Run**.

To create an APK: **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

The generated debug APK is normally under `app/build/outputs/apk/debug/`.

## Compatibility
`minSdk = 27` (Android 8.1). The project uses a simple Android View UI rather than a heavy UI framework to keep the initial app small.

## YouTube API integration (next milestone)
Create a Google Cloud project, enable YouTube Data API v3 and YouTube Analytics API, configure the OAuth consent screen, and register an Android OAuth client for the final package name and signing certificate. Request only the scopes required for each feature. Google may require app verification for public distribution.

Do not put client secrets in the APK. Do not use scraping or ask users for their Google password. Some YouTube Studio features and revenue metrics may not be available through public APIs.

## License
MIT. See [LICENSE](LICENSE).
