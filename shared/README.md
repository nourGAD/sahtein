# Sahtein shared (Compose Multiplatform, phase 1)

- `commonMain`: domain (calorie plan, food catalog from Android FoodDb, workouts),
  shared Compose UI (onboarding, today/calories, food search+log, workouts, plan),
  Arabic RTL + English, deep-link tab mapping (`sahtein://calories|workout|plan`).
- `iosMain`: NSUserDefaults persistence + `MainViewController(deepLinkHost)` for the SwiftUI shell in `../iosApp`.
- `androidMain`: compile-only stub for now. The Android app still uses its existing
  Room/Prefs/screens; migrate screens one by one, testing Android after each step.
- Deferred (phase 2, not implemented): HealthKit, StoreKit, barcode, voice, widgets, notifications.
- iOS build: GitHub Actions workflow `Build iOS` (manual). Unsigned compile without
  Apple secrets; archive+upload to TestFlight once APPLE_TEAM_ID / ASC_KEY_ID /
  ASC_ISSUER_ID / ASC_KEY_P8 secrets exist in this repo and the App Store Connect
  app record (com.nourgad.sahtein) has been created once in the web UI.
