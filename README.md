# SPS Flight Recorder (XcTrack integration)

Android app that records GPS flights as IGC files and uploads them to the SPS backend.

## Download / Install

Scan `sps-download-qr.png` (in this repo) with your phone, or open:

```
https://raw.githubusercontent.com/rummii/xctrack/main/sps-xctrack-v1.0.apk
```

Android will ask to allow installation from this source — enable it, then install.

## First launch

1. Login with your SPS member ID, or tap **Scan QR** and scan the QR on your SPS member card.
2. Tap **Start Recording** before you fly (GPS + IGC recording begins).
3. Tap **Stop Recording** after landing.
4. Choose **Upload to SPS** / **Keep Offline** / **Share IGC**.
5. Open **SPS Progression** to see currency status and promote flight trust.

## Backend

The app calls `http://10.0.2.2:8000/` (emulator) by default. For a real device or production,
change `SPSConfig.BASE_URL` to your server URL (e.g. `https://sps-platform.up.railway.app/`)
and rebuild.

## Build

```
./gradlew assembleRelease
```

Then sign the unsigned APK with `apksigner` (see `sps-release.jks`, not committed).
