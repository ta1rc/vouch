# Accountability

A place where small circles of friends share daily, weekly and long-term goals and keep each other honest with raw, in-the-moment photo proof.

## Stack

- **iOS app**: Swift 6, SwiftUI, iOS 17+, Observation. Project generated with [XcodeGen](https://github.com/yonaskolb/XcodeGen) from `project.yml`.
- **Backend**: [Supabase](https://supabase.com) (Postgres, Auth, Storage). Schema and security rules live in `supabase/migrations`.

## Run it

```bash
brew install xcodegen      # once
xcodegen generate
open Accountability.xcodeproj
```

Without a backend configured, debug builds run in **demo mode**: an in-memory backend with a seeded circle. Join with code `SUNRISE`. In the simulator, the camera screen offers a test photo.

## Connect a real backend

1. Create a Supabase project (choose the Mumbai region).
2. In the SQL editor, run `supabase/migrations/20261202000000_init.sql`.
3. Copy `Config/Secrets.example.xcconfig` to `Config/Secrets.xcconfig` and fill in the host and anon key from Project Settings → API.
4. Enable sign-in providers under Authentication → Providers:
   - **Email**: works immediately (6-digit code).
   - **Apple**: needs an Apple Developer account. Add your bundle ID as a client ID.
5. Set your team and bundle ID (`APP_BUNDLE_ID` in `Config/Shared.xcconfig`), then build.

## Layout

```
App/Sources
  App/         entry point, session state (AppModel), tab shell
  Core/        models, time-window logic, errors, Backend protocol + Supabase and demo implementations
  Design/      palette, type, components, scene backdrops
  Features/    Auth, Onboarding, Today, Capture, Circle, You
supabase/migrations   schema, row level security, storage policies
```

## Security model

- Every table has row level security: people only ever see circles they belong to.
- The server stamps every check-in's time and rejects proof outside the goal's window, so the clock on the phone can't be used to cheat.
- Proof photos are re-encoded on device (location and other metadata stripped) and stored in a private bucket, served through short-lived signed URLs.
- Circles cap at 15 members; nudges are rate limited in the database.
- Account deletion is built in (App Store requirement).

## Illustrations

Goal cards show simple placeholder landscapes. To use commissioned art, add images named `scene-run`, `scene-gym`, `scene-read`, `scene-mind`, `scene-study`, `scene-sleep`, `scene-food` and `scene-other` to `Assets.xcassets`. They replace the placeholders automatically.

## Not built yet

Push notifications (needs APNs keys), live updates, Apple Health proof, App Attest, streaks and weekly review, avatars, invite links, Android.
