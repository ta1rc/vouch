<div align="center">

# Vouch

**Daily promises your friends can trust.**

A private circle of up to 15 friends who keep small daily promises together.
Your phone checks every proof itself, so nobody can fake it and nothing leaves the device unless you share it.

![Android](https://img.shields.io/badge/Android-Jetpack%20Compose-1C1B1A?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-1C1B1A?style=flat-square&logo=kotlin&logoColor=white)
![MediaPipe](https://img.shields.io/badge/On--device-MediaPipe-E8572E?style=flat-square)
![Gemma](https://img.shields.io/badge/On--device%20LLM-Gemma%204-E8572E?style=flat-square)
![iOS](https://img.shields.io/badge/iOS-SwiftUI-1C1B1A?style=flat-square&logo=apple&logoColor=white)
![Supabase](https://img.shields.io/badge/Backend-Supabase-1C1B1A?style=flat-square&logo=supabase&logoColor=white)

<br>

<img src="docs/screenshots/today.png" width="200" alt="Today">&nbsp;
<img src="docs/screenshots/goal.png" width="200" alt="A promise">&nbsp;
<img src="docs/screenshots/circle.png" width="200" alt="Circle">&nbsp;
<img src="docs/screenshots/you.png" width="200" alt="You">

</div>

---

## Why

Most people know which habits they want. They drop them because nobody notices when they skip.
Friends help, but in a group chat proof is easy to fake: an old photo, a screenshot, a "done ".
So people stop taking it seriously and the habit fades within a couple of weeks.

Vouch keeps the friends and fixes the proof.

## How it works

1. **Make a promise.** Something small and specific, with a time window you choose. "5 push-ups, 6 to 9 pm." "Read 20 pages, any time."
2. **Prove it live.** Open the camera inside the window. No gallery, no uploads from your camera roll.
3. **Your phone checks it.** On-device models confirm the proof is real before your circle sees it.
4. **Your circle sees it.** Friends react, nudge whoever is behind, and the weekly board keeps everyone honest.
5. **Talk it through.** A coach on your phone reviews your day and helps you plan the next one.

## What runs on the phone

Everything below runs locally on the device. It works offline and no photo or video is sent anywhere for analysis.

| Feature | Model | What it does |
| --- | --- | --- |
| **Rep counting** | MediaPipe Pose Landmarker (lite) | Tracks 33 body points from the front camera at around 17 ms per frame on GPU and counts full push-ups or squats from elbow and knee angles. Half reps and single-frame jitter don't count. |
| **Photo check** | EfficientNet-Lite2 image classifier | Checks that a proof photo matches the kind of promise (a book for reading, a plate for dinner, weights for the gym). |
| **Screen detection** | Same classifier | Rejects photos of monitors, laptops, TVs and screenshots, the most common way to fake proof. |
| **Coach** | Gemma 4 E2B on LiteRT-LM | Reads your day (kept, still to do, missed, how your circle is doing) and writes an honest evening review, then answers follow-up questions. About 14 tokens a second on a Snapdragon 865 CPU, fully offline. |

Proof that couldn't be matched can still be shared, but your circle sees it as *not checked*. Honest, without being harsh.

<div align="center">
<img src="docs/screenshots/today-groups.png" width="200" alt="Grouped Today screen">&nbsp;
<img src="docs/screenshots/new-promise.png" width="200" alt="New promise">&nbsp;
<img src="docs/screenshots/circle-feed.png" width="200" alt="Circle feed">
</div>

## Features

- **Today**, grouped into *Do now*, *Any time*, *Later today*, *Kept* and *Slipped*, with a daily ring, streak and a short, honest coach line
- **Cards that zoom open** into each promise, with its week at a glance and friends doing the same thing
- **Live rep counter** for push-ups and squats, with a body overlay, depth meter and haptic tick on every rep
- **Coach** that reviews your day and answers questions, streamed word by word, with no internet needed
- **Photo proof** with an on-device check and a clear verdict before you share
- **Circles** of up to 15 friends, with a weekly leaderboard, nudges and reactions
- **You**: streak, weekly score and a five-week history
- **Light and dark** themes, built around warm paper, ink and a single ember accent

## Privacy

- Proof is checked on your phone and the coach runs on it too. Nothing you tell the coach is sent anywhere.
- Photos only go to your own circle, and only if you choose to share them.
- No ads, no public feed, no follower counts.
- Every table in the backend is protected by row level security, and proof photos live in a private bucket.

## Project layout

```
android/                 Android app (Kotlin, Jetpack Compose)
  app/src/main/java/app/vouch/
    data/                models and the demo circle
    feature/             Today, Circle, You, capture, rep counter
      mentor/            on-device coach: model runtime, prompts and chat
      pose/              pose engine and rep counting logic
      proof/             on-device photo check
    ui/                  theme, type and shared components
  app/src/main/assets/   on-device models
App/                     iOS app (Swift, SwiftUI)
supabase/migrations/     database schema, security rules and storage policies
```

## Run the Android app

Requirements: Android Studio (or the Android SDK command line tools), JDK 17+, and a phone on Android 10 or newer.

```bash
cd android
./gradlew installDebug
```

Turn on **USB debugging** in Developer options and plug the phone in first. The app starts with a demo circle so you can try everything straight away.

The coach model (about 2.5 GB) isn't bundled. Open the coach and tap **Download coach** on a Wi-Fi connection, or copy `gemma-4-E2B-it.litertlm` from [litert-community](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) into `Android/data/app.vouch/files/models/` on the phone.

Run the unit tests:

```bash
cd android
./gradlew testDebugUnitTest
```

## Run the iOS app

```bash
brew install xcodegen      # once
xcodegen generate
open Accountability.xcodeproj
```

Debug builds without a backend run in demo mode with a seeded circle. Join with code `SUNRISE`.

## Connect the backend

1. Create a Supabase project (Mumbai region works well for India).
2. In the SQL editor, run `supabase/migrations/20261202000000_init.sql`.
3. Copy `Config/Secrets.example.xcconfig` to `Config/Secrets.xcconfig` and fill in the host and anon key from Project Settings → API.
4. Enable Email (and optionally Apple) under Authentication → Providers.

Never put the service role key in the app.

## Roadmap

- [x] On-device rep counting
- [x] On-device photo check and screen detection
- [x] Grouped Today, Circle and You screens
- [x] Push-ups as well as squats
- [ ] Live circles synced between phones on the Android app
- [x] On-device coach that writes an evening review
- [ ] Steps and workouts from Health Connect as automatic proof
- [ ] Front and back camera captured together

## Credits

- Pose and image models from [MediaPipe](https://ai.google.dev/edge/mediapipe) (Apache 2.0)
- [Gemma 4](https://ai.google.dev/gemma) run with [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) (Apache 2.0)
- [Fraunces](https://fonts.google.com/specimen/Fraunces) and [Manrope](https://fonts.google.com/specimen/Manrope) fonts (SIL Open Font License)
