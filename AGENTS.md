# Agent guidelines

Personal expense tracker. Kotlin Multiplatform core, native UI on each
platform (Compose on Android, SwiftUI on iOS), Supabase as the whole backend.
The app currently runs on an in-memory fake; no backend exists yet.

Read on demand, not every task:

- `docs/project-map.md`: where things live.
- `docs/architecture.md`: how the app is built and why.

Keep it as simple as possible. Build what was asked, nothing extra.

## Hard rules

- **The backend owns the rules.** The app checks only presence, length and
  format. Anything about money, permission or calculation is not app code.
- **If it decides something, it is shared Kotlin.** A Compose or SwiftUI view
  renders state and sends events. No logic in views.
- **Every screen exists on both platforms.** A route, component or screen
  changes on Android and iOS in the same change.
- **Tokens, not literals.** Feature code uses the design system components
  and `Tokens`. Raw colours, font sizes and paddings live only in `design/`.
- **Text comes from translations.** Add the key to every file in
  `translations/`, then run `generateTranslations`. No hard-coded copy.
- **Never edit generated files** (`Tokens.kt`, `Tokens.swift`,
  `i18n/generated/`). Change the source and regenerate.
- **Sheets and dialogs are routes.** No screen opens one with a local flag.
- **The fake is not a second backend.** It returns seeded data and scripted
  refusals in the real shapes. No real rule is written there.
- Money is integer cents. No global singletons; dependencies come from
  `AppGraph` and `SessionGraph`.
- Never commit secrets or `.env` files. Don't commit, push or create
  repositories unless asked.
- Don't add documentation or plan markdown files unless asked. The only
  markdown here is this file, `CLAUDE.md` and the two files under `docs/`.

## Commands

Run from `app/`. Gradle 8.14 needs a JDK between 17 and 24 in `JAVA_HOME`.

| Command | What it does |
|---|---|
| `./gradlew :core:testDebugUnitTest :features:testDebugUnitTest` | Shared Kotlin tests |
| `./gradlew :androidApp:assembleDebug` | Android debug build |
| `./gradlew generateDesignTokens` | Regenerates tokens after editing `design/tokens.json` |
| `./gradlew generateTranslations` | Regenerates keys and bundled text after editing `translations/*.json` |
| `xcodegen generate` (in `app/iosApp`) | Regenerates the Xcode project after adding or removing Swift files |
| `xcodebuild -project iosApp.xcodeproj -scheme iosApp -destination 'id=<simulator id>' build` | iOS build |

Before calling a change done: the tests pass and both apps build. For a
visual change, look at it on both platforms.

Start signed in, skipping the sign-in screen:

- Android: `adb shell am start -n io.github.mikhuov.expenses/.MainActivity --es fakeSignedInEmail demo@example.com`
- iOS: `xcrun simctl launch <simulator id> io.github.mikhuov.expenses -fakeSignedInEmail demo@example.com`

In the fake, the password `wrongpassword` is refused; any other is accepted.
