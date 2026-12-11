# Architecture

How the app is built and why.

## Shape

```
Compose view ─┐                         ┌─ fake (in memory)
              ├─ screen model ─ API interface ─┤
SwiftUI view ─┘   (shared Kotlin)       └─ Supabase (later)
```

- **Shared Kotlin decides, native views render.** Routes, session, screen
  models, translations and formatting are written once. Each platform writes
  only views and design system components.
- **The backend owns the rules.** The app keeps trivial input checks that
  enable a button. Refusals come back as codes, which the app maps to
  translation keys.
- **Skeleton first.** Every feature reaches data through an interface in
  `core`. The first implementation is a fake using the real types and the
  real error shape, so swapping in Supabase changes no screen. The fake stays
  for tests and demos.

## Composition

- `AppGraph` is created once per app start. It owns the session, the
  translator and the choice of fake or real services.
- `SessionGraph` holds everything tied to one user: navigator, screen models,
  later caches. It is created at sign-in and closed at sign-out, so nothing
  survives between accounts and there is no teardown list to maintain.
- `AppGraph.root` is the one flow the platform root observes: booting, signed
  out (with the sign-in model) or signed in (with the session graph).
- Nothing is a global singleton. A model gets its dependencies through its
  constructor.

## Screen models

- A model exposes one `StateFlow` of an immutable state and plain functions
  for events. It launches its own coroutines, so views never call suspend
  functions.
- Display strings that do not depend on language (amounts, dates) are
  prepared in the model. Translated text is resolved in the view, so a
  language change re-renders without reloading.

## Routing

- A route is a value in the sealed `Route` hierarchy. `Navigator` holds one
  stack per tab, at most one sheet and at most one dialog above everything.
  The tab dock shows only at a tab's root.
- Each platform has one registry that switches over every route. The switch
  is exhaustive, so a new route fails the build until both platforms handle
  it.
- Every change records its direction (forward, back, tab, sheet, root).
  Android picks the transition from it. iOS uses `NavigationStack`, which
  gives the native push and pop; a swipe back reports the new depth to the
  navigator.
- Sheets and dialogs are drawn by the app on both platforms, full width from
  the bottom edge. The system sheet on iOS 26 floats inset from the screen
  edges, so it is not used.

## Haptics

- A tap haptic belongs to the component: raised buttons, `BackButton`, the
  month step buttons and the tab dock play it when tapped. It goes with the
  tap rather than the press, because a quick tap in a scrolling screen is
  pressed and released before the press is ever seen.
- An outcome haptic belongs to the shared model. A save, delete, sign-in or
  sign-out that succeeds calls `Haptics.play` (`Success` or `Impact`), and the
  root view on each platform plays what `Haptics.requests` sends. A view never
  decides that something was saved.

## Session

- `SessionManager` owns `Booting → SignedOut | SignedIn(userId, locked)`.
- Restoring a remembered user only applies while still booting, so a slow
  restore cannot overwrite a sign-in that finished first.
- The Supabase session lives in a `SessionStore`: the Keychain on iOS
  (this device only, after first unlock), an AES-GCM key in the Android
  Keystore on Android. Nothing else stores tokens.
- Starting offline keeps the stored user signed in. When the backend refuses
  a refresh, supabase-kt deletes the stored session and `sessionEnded` signs
  the app out.

## Offline

- Each signed-in user gets a folder of files on the device. Every read
  (month, types, income, recurring, settings) saves its answer there with the
  time. When the backend cannot be reached, the saved answer is shown and a
  banner says how old it is. The face stays quiet.
- Expense adds, edits and deletes go through a queue. A change is sent at
  once; when the backend cannot be reached it waits in the queue, shown in the
  lists as "Not synced" but not counted in totals, which come only from the
  backend. Sync runs at sign-in, when the app comes back to the foreground,
  when the network returns, from Settings, and every 30 seconds while the
  app is open and offline or behind. It sends the changes in order and stops
  at the first one that cannot be sent. A sent change stays in the lists
  until a fresh read of its month includes it.
- An edit to a waiting add stays an add, because the backend's add keeps the
  values sent last. A delete is always sent, even for an add that never got
  an answer, since that add may have reached the database.
- A change the backend refuses stays in the queue as "Couldn't save" and
  shows its error when opened. Everything else needs the connection.
- Signing out from Settings deletes the user's folder, waiting changes
  included, so the app asks first when something is waiting. When the
  backend ends the session instead (a password changed on another device),
  the folder stays and its changes are sent when the same user signs in
  again. Another user signing in deletes it.

## CSV

- One file format for both directions: a header `date,type,amount,note`
  with an optional `kind` (`expense` or `income`). Kotlin reads and writes
  the file. The app checks only that dates, amounts and kinds can be read,
  and sends the readable rows to the backend.
- `preview_import` answers how many rows are ready, how many look like
  duplicates and which rows break a rule, without saving anything.
  `run_import` adds the ready rows in one transaction, so running a file
  twice adds nothing the second time. A duplicate is a stored expense with
  the same date, type and amount. Income rows of one source and month are
  added up and set that month's income for the source; a month whose income
  already adds up to that amount is a duplicate.
- Unknown types and income sources are created, and a source that has ended
  counts as unknown. A created source has no usual amount until one is set in
  Settings. "Other" and "Muu" go to the built-in type unless the user has a
  type with that name.
- The file is read with commas, or with semicolons when the first row uses
  them, as Excel does in Finnish.
- `get_export` returns every expense and each month's income lines. The
  export writes an income on its month's first day, so importing the file
  into an empty account with the same month start day gives the same month
  totals.

## Database

- The app reads tables through row-level security and writes only through
  functions in `public`, which check everything themselves. Helpers live in
  `private`, a schema the API does not expose.
- Every request checks that the token's session still exists and the account
  is not disabled, so a sign-out everywhere or a disabled account takes effect
  at once, not when the token expires. To disable someone, run
  `select private.disable_user('email')` in the SQL editor; `enable_user`
  undoes it.
- A refusal is HTTP 400 with a `code`; for `invalid`, `details` holds the
  `{field, code, params}` list. Never display text.
- Dates are the user's own: today comes from the time zone in their profile.
  A month is named after the calendar month it ends in, so with start day 25,
  25 November to 24 December is December.
- Income is a set of sources, each with a usual amount from a month on and an
  optional amount for one month. Changes apply from the current month, so
  earlier months keep their numbers.
- A recurring item keeps the date of its next copy. An hourly job makes the
  copies that are due, months it missed included. The date moves past each
  copy made, so a copy the user deleted is not made again.

## Translations

- Lookup order: remote table, bundled current language, bundled default.
- Keys are an enum generated from `translations/en.json`; a missing key is a
  compile error, and generation fails when the languages do not match.
- `Translator.strings` emits an immutable `Strings` snapshot. Views read
  text from the current snapshot.

## Design system

- `design/tokens.json` generates `Tokens` and `TextStyles` for Kotlin and
  Swift: colours, spacing, sizes, fonts and every text style.
- The font files live once in `design/res/font`. Android reads the folder as
  resources; the iOS project bundles the same files.
- Components are implemented once per platform with the same names and
  parameters. Screens are built only from components and tokens.
- Neither app shows native default chrome. iOS hides the navigation bar and
  uses the same `BackButton` as Android; the swipe-back gesture is kept.

## The talking face

- The face is curve data in shared Kotlin (`core/mascot`), taken from the
  original drawings: a marker zigzag with a soft fog behind it, the features
  on top. The lines are felt-tip outlines worked out from the drawn curves,
  the same every time, so they never flicker.
- While talking, the face swaps between four whole mouth drawings on a fixed
  beat. They are never blended. A blink squashes the eyes.
- `MascotModel` decides when the face shows, which quip it says and emits the
  frame to draw about thirty times a second. Both platforms only draw that
  frame, so timing and motion cannot differ between them.
- It runs only while Home is the visible screen with no sheet or dialog open.
- Quips come from `InsightsApi`. The fake hands out seeded lines in turn. The
  Supabase version calls the `quip` Edge Function, which returns one quip per
  user, day and language.
- Patterns are found in SQL (`get_findings`): each expense type is compared
  only with its own history, over the last complete month. Every finding has a
  stable key, so the same one is never said twice.
- `get_money_state` says whether money ran tight. Then the face only
  encourages, or gives a plain heads-up when an indulgence type went up, and
  speaks at most every third day.
- General remarks are lines written in advance (`quip/lines.ts`). The model
  writes the ribbing about indulgence types and spending above usual, and the
  encouragement in a tight month, which it gets with no facts at all.
- A model line is kept only if every number in it was in the facts and it
  claims nothing the finding does not say. Otherwise, or without a model key,
  the written line is used.
- The face says each quip once and then stays quiet for a while, so the
  function is not called every few seconds.

## Kotlin to Swift

- SKIE makes sealed types switchable (`onEnum(of:)`), enums real Swift
  enums and flows async sequences.
- `FlowView` renders a Kotlin `StateFlow` in SwiftUI. Text fields keep a
  local copy of their text, because the flow round trip is asynchronous.
- Avoid shared type names that clash with SwiftUI (`Tab`, `State`, `Color`).

## Versions

Kotlin is held at the newest version SKIE supports. Check SKIE before
raising it. Version numbers live only in `app/gradle/libs.versions.toml`.
