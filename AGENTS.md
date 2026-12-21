# Agent guidelines

Personal expense tracker. Kotlin Multiplatform core, native UI on each
platform (Compose on Android, SwiftUI on iOS), Supabase as the whole backend.
Every feature runs against Supabase when `supabase.url` and
`supabase.publishableKey` are set in `app/local.properties`; without them the
whole app runs on an in-memory fake.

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
- **Text comes from translations.** Add the key to every file in
  `translations/`, then run `generateTranslations`. No hard-coded copy.
- **Never edit generated files** (`Tokens.kt`, `Tokens.swift`,
  `i18n/generated/`). Change the source and regenerate.
- **Sheets and dialogs are routes.** No screen opens one with a local flag.
- **The fake is not a second backend.** It returns seeded data and scripted
  refusals in the real shapes. No real rule is written there.
- Money is integer cents. No global singletons; dependencies come from
  `AppGraph` and `SessionGraph`.
- **Comments are a last resort.** Names and structure explain the code. Never
  write a comment that explains, restates or narrates what the code does.
  Comment only what the code cannot show: an outside constraint such as a
  library quirk, a platform limit or a product decision. When in doubt, leave
  it out.
- **Tests are few and must be able to fail.** Write one only when it guards
  something that can realistically break later: a rule about money,
  permission or dates, a bug that already happened, or a contract with
  another system (function and parameter names, the shape of an answer).
  No tests that restate the implementation, test a fake, or could never fail
  once the feature works. Agents may write and run any test locally while
  developing; only the ones that meet this bar are committed, the rest stay
  out of the repository.
- Never commit secrets or `.env` files. Don't commit, push or create
  repositories unless asked.
- Don't add documentation or plan markdown files unless asked. The only
  markdown here is this file, `CLAUDE.md`, `README.md` and the two files
  under `docs/`.

## UI: one design system, two implementations

The two apps must look the same. Follow this pattern every time; do not
improvise per platform.

**Where things are allowed**

| Code | Android | iOS |
|---|---|---|
| Design system | `androidApp/.../design/` | `iosApp/Sources/Design/` |
| Screens and shell | everything else | everything else |

**In a screen or shell file, use only**

- Design system components (`DisplayText`, `PillButton`, `LedgerRow` ...).
- Layout containers: `Row`, `Column`, `Box`, `Spacer` on Android; `HStack`,
  `VStack`, `ZStack`, `Spacer` on iOS.
- `Tokens` for every space, size and colour.

**In a screen or shell file, never use**

- Android: `BasicText`, `BasicTextField`, `Color(...)`, `TextStyle`, font
  classes, shapes, number literals with `.dp` or `.sp`, anything from Material.
- iOS: `Text`, `Button`, `TextField`, `SecureField`, `.font`,
  `.foregroundStyle`, `Color`, shapes, number literals in `padding`, `frame`
  or `spacing`.
- Native default chrome on either platform: navigation bar, toolbar, system
  back button, system tab bar, Material components. Back is `BackButton`,
  a title is `DisplayText` or `TitleText`, tabs are `TabDock`.

**When a screen needs something that does not exist**

1. Add a colour, size, font or text style to `design/tokens.json` and
   regenerate. Never define one in platform code.
2. Add the component to both design system folders, with the same name and
   the same parameters, before using it in a screen.
3. Then use it in both screens.

**Tappable things**

- Anything the user can tap is a design system component. Never attach a
  tap handler to a bare view in a screen.
- Every such component shrinks on press, using `pressScale` and `pressMs`
  from the tokens. Raised buttons (the ones with the hard shadow),
  `BackButton` and the `TabDock` tabs also give a haptic when tapped (on the
  tap, not the press, so quick taps get it too). A new tappable component
  gets both the same way.
- A save, delete, sign-in or sign-out that succeeds plays a haptic from the
  shared model through `Haptics`, never from a view.

**Keeping the platforms identical**

- A component has the same name, parameters, defaults and visual result on
  both platforms. Changing one side means changing the other in the same
  change.
- A screen has the same file name on both platforms (`HomeScreen.kt`,
  `HomeScreen.swift`) and lists the same elements in the same order.
- Fonts are the files in `design/res/font`, used by both apps. System fonts
  are never used.
- A visual change is finished only after looking at Android and iOS side by
  side and finding no difference in font, spacing, colour or shape.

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

Add `--ez fakeOffline true` (Android) or `-fakeOffline YES` (iOS) to start
offline: nothing reaches a backend and the screens show what an earlier run
saved.

In the fake, the password `wrongpassword` is refused; any other is accepted.

## Supabase

Run from the repository root. The local stack needs a running Docker.

| Command | What it does |
|---|---|
| `npx supabase start` | Starts the local stack and prints its URL and keys |
| `npx supabase migration new <name>` | Creates a migration file |
| `npx supabase migration up` | Applies new migrations locally |
| `npx supabase db reset` | Wipes the local database, applies every migration and loads `supabase/seed.sql`: `demo@example.com`, password `demo-pass-1`, with a made-up month |
| `npx supabase test db` | Runs the database tests |
| `npx supabase functions serve` | Runs the Edge Functions locally |
| `npx deno test --allow-env supabase/functions` | Runs the Edge Function tests |

- The local stack uses its own keys, never the CLI's public defaults. Once,
  before the first `npx supabase start`, create the two git-ignored files it
  reads (the second command adds a key each time it runs):
  ```
  printf 'LOCAL_JWT_SECRET=%s\nLOCAL_PUBLISHABLE_KEY=sb_publishable_%s\nLOCAL_SECRET_KEY=sb_secret_%s\n' "$(openssl rand -hex 32)" "$(openssl rand -hex 16)" "$(openssl rand -hex 16)" > supabase/.env
  npx supabase gen signing-key --algorithm ES256
  ```
  Without `supabase/.env` the stack still starts, with the literal `env(...)`
  text from the config as its keys, which are then public.
- The app uses Supabase only when `app/local.properties` has `supabase.url`
  and `supabase.publishableKey` (locally, the value of
  `LOCAL_PUBLISHABLE_KEY`). Without them, or when launched with the fake
  options above, it uses the fake.
- For the local stack on an Android emulator, run
  `adb reverse tcp:54321 tcp:54321` once per emulator start.
- Schema changes go through migration files only. Every table has row-level
  security, and the app writes only through database functions.
- Never put the secret key or the database password in the app or the repo.
- Keys for outside services live only in Edge Function secrets. Locally that
  is `supabase/functions/.env`, which is ignored by git. The `quip` function
  reads `GROQ_API_KEY` from it and falls back to a plain sentence without it.
- An Edge Function answers a refusal in the same shape as the rest of the
  backend: a `code` and an `errors` list, never display text.
