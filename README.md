# NEXUS MUSIC

A lightweight purple-themed Android audio player prototype.

## Features
- Native Android UI designed to stay lightweight on low-memory devices.
- Local audio playback through Android's document picker.
- Direct HTTPS audio-stream playback.
- Media3 background playback session.
- Progressive playback cache (up to 80 MB) while an authorized stream is playing.
- GitHub Actions builds a debug APK for both ARMv7 and ARM64.

## Build
Run `gradle assembleDebug` with JDK 17 and Android SDK 35 installed.

The APK artifact is published by the **Build NEXUS MUSIC APK** workflow after a push or manual workflow dispatch.

## Important source note
This starter does not extract or download YouTube streams. Use direct stream URLs and media that you own, have permission to use, or that are offered for streaming under their license. YouTube's restrictions and copyright rules still apply; the app does not bypass them.

## Device compatibility
- Minimum Android: 6.0 (API 23)
- Includes `armeabi-v7a` for 32-bit ARM devices such as the Galaxy A03 Core.
