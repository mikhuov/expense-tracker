# Expenses

A personal expense tracker for Android and iOS. Kotlin Multiplatform holds
everything that makes a decision, each platform draws its own native UI, and
Supabase is the whole backend.

<table>
  <tr>
    <th></th>
    <th>Home</th>
    <th>Month</th>
    <th>Recurring</th>
    <th>Settings</th>
  </tr>
  <tr>
    <th>Android</th>
    <td><img src="docs/screenshots/android/home.png" width="170" alt="Home on Android"></td>
    <td><img src="docs/screenshots/android/month.png" width="170" alt="Month on Android"></td>
    <td><img src="docs/screenshots/android/recurring.png" width="170" alt="Recurring on Android"></td>
    <td><img src="docs/screenshots/android/settings.png" width="170" alt="Settings on Android"></td>
  </tr>
  <tr>
    <th>iOS</th>
    <td><img src="docs/screenshots/ios/home.png" width="170" alt="Home on iOS"></td>
    <td><img src="docs/screenshots/ios/month.png" width="170" alt="Month on iOS"></td>
    <td><img src="docs/screenshots/ios/recurring.png" width="170" alt="Recurring on iOS"></td>
    <td><img src="docs/screenshots/ios/settings.png" width="170" alt="Settings on iOS"></td>
  </tr>
</table>

## What it does

- **Home** shows what is left this month, what was spent against income, the
  days left and what that allows per day, spending by type, what is coming up
  and the latest expenses. A hand-drawn face comments on the spending now and
  then.
- **Month** sets income against monthly and other expenses, and shows the
  month's spending as a list or a calendar, filtered by type. Earlier and
  later months are a tap away.
- **Recurring** holds the monthly expenses that add themselves on their day,
  set against the usual monthly income, so it shows what is free each month.
- **Settings** has expense types with colours, income sources after tax, the
  day a month starts (a month can run from payday to payday), language,
  password, sync, and CSV import and export.
- **Offline**, the screens show the last saved data and how old it is. New
  expenses wait in a queue and sync when the connection returns.

It is in English and Finnish.

## How it is built

```
Compose view ─┐                                ┌─ fake (in memory)
              ├─ screen model ─ API interface ─┤
SwiftUI view ─┘   (shared Kotlin)              └─ Supabase
```

- **Shared Kotlin decides, native views render.** Routes, session, screen
  models, formatting, translations and the offline queue are written once.
  Compose and SwiftUI only draw state and send events. Both apps have the
  same 25 screens, sheets and dialogs, in files with the same names.
- **One design system, two implementations.** `design/tokens.json` generates
  the colours, sizes, fonts and text styles for both platforms, and both
  apps use the same font files. Components have the same names and
  parameters on both sides, and neither app uses native default chrome, so
  the two look the same.
- **The backend owns the rules.** Postgres functions validate and calculate.
  Every table has row-level security, and the app writes only through
  database functions. A refusal comes back as a code, which the app turns
  into translated text.
- **Fake first.** Every feature also runs against an in-memory fake that uses
  the real types and error shapes, so the app runs without any backend.
- **Offline with sync.** Every read is saved on the device. Expense changes go
  through a queue that is sent in order when the backend can be reached.
- **The talking face** is curve data in shared Kotlin, taken from drawings.
  The shared model emits each frame, so both platforms draw exactly the same
  motion. What it says comes from an Edge Function: SQL finds patterns in the
  last month, and a language model phrases some of them. A model line is kept
  only if every number in it was in the facts; otherwise a written line is
  used.
- **Translations** are generated into typed keys, so a missing key is a
  compile error.

More detail is in [docs/architecture.md](docs/architecture.md), and
[docs/project-map.md](docs/project-map.md) shows where everything lives.

## Stack

| Part | Built with |
|---|---|
| Shared logic | Kotlin Multiplatform, coroutines, kotlinx-datetime, supabase-kt |
| Android | Jetpack Compose, Android 8.0 and newer |
| iOS | SwiftUI, iOS 17 and newer, SKIE for Kotlin to Swift |
| Backend | Supabase: Postgres 17, Auth, Edge Functions (Deno), pg_cron |
| Quips | Groq, optional |

## Running it

You need a JDK between 17 and 24, the Android SDK, Xcode and
[XcodeGen](https://github.com/yonaskolb/XcodeGen).

### Without a backend

With no Supabase settings in `app/local.properties`, the app runs on the
fake. Any email signs in, with any password except `wrongpassword`.

- **Android:** from `app/`, run `./gradlew :androidApp:installDebug` with an
  emulator or device connected.
- **iOS:** in `app/iosApp`, run `xcodegen generate`, open
  `iosApp.xcodeproj` and run it on a simulator.

### With a local Supabase

The local stack needs Docker. From the repository root:

1. Create the stack's own keys, once:
   ```
   printf 'LOCAL_JWT_SECRET=%s\nLOCAL_PUBLISHABLE_KEY=sb_publishable_%s\nLOCAL_SECRET_KEY=sb_secret_%s\n' "$(openssl rand -hex 32)" "$(openssl rand -hex 16)" "$(openssl rand -hex 16)" > supabase/.env
   npx supabase gen signing-key --algorithm ES256
   ```
2. Run `npx supabase start`, then `npx supabase db reset`. The reset loads a
   demo user, `demo@example.com` with the password `demo-pass-1`, and a
   made-up month.
3. Add the stack to `app/local.properties`:
   ```
   supabase.url=http://127.0.0.1:54321
   supabase.publishableKey=<LOCAL_PUBLISHABLE_KEY from supabase/.env>
   ```
4. For quips, run `npx supabase functions serve`. With a `GROQ_API_KEY` in
   `supabase/functions/.env`, some quips come from the model; without one,
   all of them are written lines.

On an Android emulator, run `adb reverse tcp:54321 tcp:54321` once per
emulator start.

### With a hosted Supabase

1. Create a project on [supabase.com](https://supabase.com). The free plan is
   enough.
2. From the repository root:
   ```
   npx supabase link --project-ref <project ref>
   npx supabase db push
   npx supabase functions deploy quip
   npx supabase secrets set GROQ_API_KEY=<key>
   ```
   The last line is optional.
3. In the dashboard, add your user under Authentication and turn off sign-up.
   The app has no sign-up screen, and its publishable key is public.
4. Put the project's URL and publishable key in `app/local.properties`, as
   above.

## Tests

| Command | What it runs |
|---|---|
| `./gradlew :core:testDebugUnitTest :features:testDebugUnitTest` (in `app/`) | Shared Kotlin tests |
| `npx supabase test db` | Database tests |
| `npx deno test --allow-env supabase/functions` | Edge Function tests |

## Licence

The code is under the [MIT licence](LICENSE). The fonts, Libre Franklin and
JetBrains Mono, are under the SIL Open Font License; see `design/OFL-*.txt`.
