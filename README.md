# Sahtein (صحتين) — v0.6.0

Android diet & workout tracker. Free, offline-first, formula-based, with optional AI.

## AI and logging features
- **AI logging (tab "AI ✨")**: snap a photo, pick one from the gallery, or describe/say the meal. Gemini (via our Cloud Run server) lists every item with grams and calories. When it isn't sure (oil, portion, sugar…) it asks 1–3 one-tap questions. Catalog foods use our verified values; you can adjust grams before adding.
- **Daily limits**: whole-app limit + 8 per user, inside the whole-app limit. When either runs out: "The AI is resting 😴 come back tomorrow" and the app switches to normal logging. Resets at midnight Cairo.
- **Barcode scanner** (Search tab) with Open Food Facts.
- **Home-screen widget**: calories left + Snap / Log buttons.
- **Quick actions** on Today (📸 Snap · 🎙️ Say it · 🔍 Search), animated calorie ring, meal emojis.
- Server code in `server/`; setup guide in **SETUP-AI.md**.

## What's in this build
- **Onboarding.** Collects sex (Male/Female, changeable later in Settings), birth year, height, weight, goal, activity, pace and meal times. From these it builds the plan: calories (Mifflin-St Jeor), macros, a safety floor and an expected goal date.
- **Meal reminders.** One reminder at each meal time, with *Snooze 15 min* / *Skipped* actions. If the meal still isn't logged after 60 minutes, you get one follow-up. A daily summary notification arrives at the time you choose.
- **Today screen.** Shows a calorie ring, macro bars, meal cards and a countdown to the next meal. Each meal gets a verdict (on track / over / under / low protein) with a concrete fix, such as "cut 1 loaf to save ~250 kcal".
- **Logging:**
  - Search ~90 Egyptian and everyday foods (Arabic/English/Franco).
  - **Voice or typed sentence** in Egyptian Arabic or English, e.g. `رغيفين فول وبيضة مسلوقة`. The phone's own speech recognition does the listening and a rule-based parser turns it into foods (no AI, no cost).
  - Re-log recent foods, copy yesterday's meal, or add a custom food.
- **Daily summary.** A shareable message with every meal, totals, macros, XP and streak.
- **History and weekly report.** A colour-coded calendar, day detail, and a weekly report (Saturday start) with adherence %, averages, best day, top foods, workouts and a comparison with last week.
- **Workouts.** Gym/Home switch and 14 muscles × 56 exercises. Each exercise has steps, mistakes to avoid, sets × reps and a **Watch on YouTube** button. There are 6 ready plans (the recommendation depends on Male/Female), an active workout logger with a rest timer and last-time numbers, and calories burned via MET.
- **Progress.** Levels and XP, logging and on-target streaks, a weight log with a chart, and 12 badges.
- **Settings.** Profile, Male/Female, activity, pace, meals and percentages, reminders on/off, summary time, whether workout calories are added back to the food budget, the exact-alarm permission, and delete all data.

Arabic or English follows the phone language (full RTL). The Arabic wording switches between masculine and feminine forms.

## Build
**Android Studio:** File → Open → this folder → wait for Gradle sync → Run ▶ on a phone or emulator.

**GitHub (no Android Studio):** push this folder to a GitHub repo. The workflow in `.github/workflows/build.yml` builds `app-debug.apk`, which you download from the run's *Artifacts*.

Stack: Kotlin 2.2, Jetpack Compose (Material 3), Room, Navigation-Compose, AGP 8.11, min SDK 26, target SDK 36.

## Project map
```
domain/   Lang (bilingual + gendered strings), FoodDb, Parser (voice/text), Calc (BMR/TDEE/verdicts), ExerciseDb + plans
data/     Room entities & DAO, Repo, Stats (XP, streaks, badges, weekly report)
notify/   AlarmManager reminders, follow-ups, daily summary, boot rescheduling
ui/       Compose screens: Onboarding, Today, Log, History/Week, Workouts, Progress, Settings
```

## v0.5.2 maintenance update
- Existing Arabic/English, AI, exercise, nutrition, social, recipe, water, fasting and reminder features remain available.
- Settings includes a privacy-friendly feedback template with app and Android versions.
- Stronger backup import validation and folder permissions; safer target and forecast boundaries.
- Android regression tests and backend input/quota tests.

## Release build on GitHub (no PC needed)
1. One time, add the signing secrets: repo **Settings → Secrets and variables → Actions → New repository secret**:
   - `KEYSTORE_BASE64`: in PowerShell, inside the project folder, run
     `[Convert]::ToBase64String([IO.File]::ReadAllBytes("sahtein-upload.jks")) | Set-Clipboard` and paste
   - `KEYSTORE_PASSWORD`, `KEY_ALIAS` (= `upload`), `KEY_PASSWORD`
2. **Actions → Build Play Store bundle (.aab) → Run workflow** → version code (higher than the last upload) → Run.
3. Download **sahtein-aab** from the finished run: `app-release.aab` + `mapping.txt`.

Privacy policy: https://nourgad.github.io/portfolio/sahtein/privacy.html

## Automatic upload to Google Play (optional)

The "Build Play Store bundle (.aab)" workflow can upload the bundle, mapping file, native debug symbols and
release notes straight to a Play track. One-time setup:

1. Google Cloud console (project `sahtein-514719`) → IAM & Admin → Service Accounts → **Create service account**
   (name: `play-publisher`, no roles needed) → open it → Keys → Add key → **JSON** → download the file.
2. Enable the **Google Play Android Developer API** for the project.
3. Play Console → **Users and permissions** → Invite new users → paste the service account email →
   App permissions → add Sahtein → tick **Release to testing tracks** (and "Release apps to production" if wanted) → Invite.
4. GitHub repo → Settings → Secrets and variables → Actions → New secret **PLAY_SERVICE_ACCOUNT_JSON** → paste the
   whole JSON file content.

Then run the workflow and pick `internal` (internal testing) or `alpha` (closed testing).

## v0.6.0 Studio upgrade
- Studio hub and theme controls, Arabic/English; all existing navigation and free features preserved.
- AI-assisted wellness topic selection, with curated offline cards. Requires deploying the updated server; no generated medical or restrictive diet advice.
- Expanded Egyptian/Gulf/Levant catalog with 24 clearly labeled recipe estimates (not laboratory-verified); no change to existing food IDs.
- Custom workout routine, personal bests, local unfinished workout recovery, and admin activity/AI utilization filters.
- Optional **read-only** Health Connect steps and sleep; no data sync to the server. Android SDK and device ABI compatibility unchanged.
- Google Play Billing 8 subscription support with server-side receipt validation, expiry/account binding, and acknowledgement; disabled by default. Existing free features remain free.
- Release workflow now tests backend and Android, serializes release jobs, rejects duplicate tags, preserves historic release assets and publishes mapping/symbols when available.
- No Room schema changes. Custom routine and active draft are stored locally in preferences; Android backup includes preferences.

### Deployment notes (before enabling optional features)
- Deploy the updated Cloud Run backend (keep existing service environment/settings). Until deployed the coach falls back to offline cards and subscriptions remain unavailable.
- Health Connect: declare steps and sleep permissions in Play Console and update the app's privacy policy / data safety declarations; verify on Android 14+ and a supported Android 9–13 device. No app data is collected from Health Connect without consent.
- Billing: create subscription product `sahtein_pro_monthly`, set a real base plan and pricing, grant Android Publisher API access to the Cloud Run runtime service account, test with license testers, and only then set `PLAY_BILLING_ENABLED=true` on the backend. No purchase flows are started if the setting is false. Pro currently provides 90-day activity CSV export. No money should be taken before setup and testing.
- Review all estimated regional foods with a dietitian before describing them as verified.
