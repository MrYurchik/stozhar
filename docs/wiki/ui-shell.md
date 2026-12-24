# UI Shell: OLED Theme, Navigation and About Screen

APP-101 defines the visual shell every Stozhar screen runs inside: a pure-black
OLED theme in `:core:ui`, a five-tab bottom navigation bar in `:app`, and the
About screen with version, license and source repository link.

## OLED theme (`:core:ui`)

- `StozharOledPalette` holds the palette. `Background`, `Surface` and `Scrim`
  are pure black (`#000000`) so unused pixels stay off on OLED displays; all
  Material 3 surface-container roles also resolve to black.
- Foreground colors keep WCAG AA contrast: white text on black, `#FFC857`
  amber primary, `#8BD6C4` teal secondary and `#FFB4AB` error. The contrast
  ratios are asserted in `StozharThemeTest`.
- `StozharTypography` uses `sp` sizes with generous line heights so Ukrainian
  labels stay readable at a 200% system font scale.
- `StozharDimens` defines large touch targets: 56 dp minimum for buttons and
  rows and 72 dp minimum height for bottom-bar tabs, above the 48 dp
  accessibility floor.
- `StozharTheme` applies the color scheme and typography once at the activity
  root. `MainActivity` forces dark system-bar styles so status and navigation
  icons stay light regardless of the device's light/dark setting.

## Navigation (`:app`)

`StozharApp` is a `Scaffold` with a `NavHost` and a bottom navigation bar.
The five top-level destinations are declared in `StozharTopLevelDestination`
and appear in this order:

| Route | Label | Icon |
|---|---|---|
| `home` | Головна | `ic_tab_home` |
| `map` | Карта | `ic_tab_map` |
| `library` | Бібліотека | `ic_tab_library` |
| `assistant` | Помічник | `ic_tab_assistant` |
| `tools` | Інструменти | `ic_tab_tools` |

- `StozharBottomBar` renders the tabs as a `selectableGroup`; each tab has the
  `Role.Tab` semantics role and selected state for TalkBack and merges its
  icon and label into one focusable node. It uses a wrap-content height so
  two-line labels at 200% font scale grow the bar instead of being clipped.
- Selecting a tab navigates with `launchSingleTop`, `restoreState` and
  `saveState`, so tab state survives switching and the back stack does not
  grow unbounded.
- `about` is a secondary route without a bottom-bar entry; the bar is hidden
  there and the in-screen back button returns to the previous tab.
- `guides` and `guides/{guideId}` are secondary routes (APP-405) reached from
  the Home screen button (`home_guides_button`), allowing a critical emergency
  guide to open in two taps or fewer.
- Map, Library and Assistant render `SectionPlaceholderScreen` until
  their feature modules land; Tools renders the offline compass (`CompassScreen`
  in `:feature:tools`, APP-501) plus Flashlight, Coordinates and the
  battery saver tab (`BatterySaverScreen`, APP-504); Home carries the APP-007
  diagnostic report export and the About entry point.
- **Animation policy**: `StozharApp` collects `PowerSaveSettings.enabled`,
  provides `LocalAnimationsEnabled` (`:core:ui`) and configures the `NavHost`
  enter/exit/pop transitions as 700 ms cross-fades, or `None` while battery
  saver mode is on. While the mode is on, the Assistant tab shows
  `LocalAiDisabledScreen` instead of the development placeholder.
- Screens use `StozharScreenColumn`, a vertically scrollable container with
  20 dp horizontal padding, so content never clips at large font scales.
- Screen titles expose the Compose `heading()` semantics property; report
  export status and link failure messages use a polite `liveRegion` so TalkBack
  announces them.

## About screen (`:app`)

`AboutScreen` shows:

- the installed version as `name (code)`, read from the package manager by
  `readAppVersion` so debug (`.dev`) and alpha (`.alpha`) builds show their
  real version; the version falls back to an "unknown" string when the package
  manager query fails;
- the GPLv3 license name, a short explanation and a button opening the
  repository `LICENSE` file (`license_url` in `strings.xml`);
- the public source repository URL and a button opening it on GitHub
  (`source_repository_url` in `strings.xml`).

`openExternalLink` starts an `ACTION_VIEW` intent for the http(s) URL and
returns `false` when no browser handles it (for example an offline device
without a browser); the screen then shows an error message instead of
crashing. Links still open in airplane mode if a browser is installed, where
the browser shows its own offline state.

All user-visible text lives in `app/src/main/res/values/strings.xml` in
Ukrainian; non-translatable URLs are marked `translatable="false"`.

## Tests

- `StozharThemeTest` (`:core:ui`): pure-black base surfaces, WCAG contrast
  ratios and minimum touch-target dimensions.
- `StozharDestinationTest`: tab order, distinct labels and icons, About outside
  the bottom bar.
- `AppVersionTest`: `name (code)` formatting.
- `StozharNavigationTest` (instrumented): five accessible `Role.Tab` tabs,
  tab switching, About screen content and back navigation.
- `StozharFontScaleTest` (instrumented): the bottom tabs and the About screen
  stay visible, selectable and reachable with `fontScale = 2f` (200%).

## See also

- [architecture.md](architecture.md) — module layout and repository state
- [owner-build.md](owner-build.md) — diagnostic report export from Home
- [workflow.md](workflow.md) — checks and definition of done
