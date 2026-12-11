# Project map

Directory level only. Paths under `app/` share the package
`io.github.mikhuov.expenses`.

```
design/
  tokens.json           source of every colour, space, size, font and text style
  res/font/             the font files, used by both apps
  OFL-*.txt             the font licences
  app-ui-draft.html     static sketch of every planned screen
translations/
  en.json, fi.json      bundled text; en.json defines the keys
docs/
  architecture.md       how the app is built and why
  project-map.md        this file
app/
  build.gradle.kts      the two generator tasks
  gradle/libs.versions.toml   every version number
  core/                 shared Kotlin, no UI
    api/                ApiResult, field errors, error code to message key, Rpc (calls a database function)
    routing/            Route, MainTab, Navigator, NavigationState
    session/            SessionState, SessionManager, AuthProvider, the fake, session storage
                        (Keychain store in iosMain, Keystore store in androidMain)
    i18n/               Translator, Strings, generated keys and bundled text
    format/             money, amount input and date formatting
    month/ expenses/ types/ income/ recurring/ settings/
                        one per backend area: wire types, the API interface, its fake
                        and its Supabase version (types/ also holds TypeColour)
    insights/           quips: InsightsApi, the fake and the Supabase version
    importing/          CSV: reading and writing the file, ImportApi, the fake and the Supabase version
    config/             backend settings and the one Supabase client
    offline/            the saved copy of every read, the queue of expense changes and its sync
                        (file stores in androidMain and iosMain)
    mascot/             the talking face as curve data, felt-tip outlines, four mouth drawings, blink
  features/             shared Kotlin, one screen model per feature, no UI
    app/                AppGraph, SessionGraph, RootState (the composition root), Haptics
    signin/ home/ settings/
    expense/            the expense form, its date sheet and delete dialog;
                        ExpenseForms keeps one form model per open form
    month/              the Month tab and the sheet that changes one month's income
    calendar/           the month grid shared by the date sheet and the Month tab
    recurring/          the Recurring tab, the monthly expense form, its pickers and dialogs
    types/              the expense types screen and Settings chips, the type sheet and its delete dialog
    income/             the income sources list, the source sheet and its delete dialog
    forms/              what the forms share: a save in progress and its refusal, day options
    offline/            waiting expense changes merged into the lists, their tags
    importing/          the import screen: checking a file, adding it
    mascot/             when the face appears, what it says, its animation frames
  androidApp/           Compose
    design/             generated Tokens, text styles, components, layout
    screens/            one file per screen
    support/            choosing a file and sharing one through the system, playing haptics
    App.kt              root, shell, route registry, transitions
  iosApp/               SwiftUI
    project.yml         source of the Xcode project (the .xcodeproj is generated)
    build-shared.sh     builds the Kotlin framework during an Xcode build
    Sources/Design/     generated Tokens, text styles, components
    Sources/Screens/    one file per screen
    Sources/MainShell.swift   shell, route registry
    Sources/Support/    FlowView (observes a Kotlin flow), Localizer, swipe back, choosing and sharing files, haptics
```

supabase/
  config.jsonc          local stack settings
  migrations/           schema changes, one file each
  functions/            Edge Functions, one folder each (`quip`: lines.ts written lines, model.ts Groq)
  tests/                database tests

## Where a new thing goes

| Adding | Goes in |
|---|---|
| A screen | Model and state in `features/<name>/`, a route in `core/routing/Route.kt`, a view in `androidApp/screens/` and `iosApp/Sources/Screens/`, a case in both route registries |
| Data for a screen | Wire types, an API interface, its fake and its Supabase version in `core/<name>/`; wired in `features/app/AppGraph.kt` |
| A component | Both `design/Components` files, same name and parameters |
| A colour or size | `design/tokens.json`, then regenerate |
| Visible text | Every file in `translations/`, then regenerate |
