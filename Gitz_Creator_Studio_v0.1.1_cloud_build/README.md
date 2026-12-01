# Gitz Creator Studio

Gitz Creator Studio is a free, open-source Android companion project for YouTube creators.

## Current status — v0.1.1
This is an early dashboard prototype. It is **not yet connected to YouTube** and does not show live channel analytics. OAuth sign-in, YouTube Data API integration, analytics, and video management are planned for future versions.

## Device compatibility
- Minimum Android: 8.1 (API 27)
- Build target: Android 15 / API 35
- Designed to keep the initial app lightweight.

## Build an APK without Android Studio
This repository includes GitHub Actions automation.

1. Upload the project files to your GitHub repository.
2. Open the repository's **Actions** tab.
3. Select **Build Android APK**.
4. Press **Run workflow** (or push a commit to `main` to trigger it automatically).
5. When the run finishes, open the workflow run and download the artifact named `gitz-creator-studio-debug-apk`.
6. Extract the ZIP artifact. Install `app-debug.apk` on an Android device running Android 8.1 or newer.

## License
MIT License. See [LICENSE](LICENSE).
