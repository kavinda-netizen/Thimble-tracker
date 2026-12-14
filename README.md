# Thimble Tracker (Android Studio project)

This is a starter Android app for live on-screen red-object tracking with a floating marker.

## Build
1. Open this folder in Android Studio (Giraffe or newer).
2. Let Gradle sync and install the Android SDK Platform 35 if prompted.
3. Build > Build APK(s).
4. Install the debug APK on the phone.

## Use
1. Open Thimble Tracker.
2. Grant **Display over other apps** permission.
3. Tap **START LIVE TRACKING** and approve Android's screen-capture prompt.
4. Switch to King Thimbles.
5. Tap **STOP TRACKING** from the app when finished.

## Important limitations
- This starter detects red pixels on the captured screen; it is not a trained King Thimbles model.
- It can mark red UI elements or miss a dim/small/covered ball. It cannot know where a fully hidden ball moves under a cup.
- Android requires the user to approve screen capture each session. The app does not bypass Android privacy/security prompts.
- The overlay is visual only; no prediction or guaranteed cup identification.
