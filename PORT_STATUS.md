# TurtleLauncher — Compose removal status

`TurtleLauncher` is a full XML/View port of Zalith Launcher 2. This document records
exactly where the port stands so work can resume without re-deriving it.

## Acceptance criteria (from the user)

| Requirement | Status |
|---|---|
| Based on `ZalithLauncher/ZalithLauncher2` | ✅ shallow clone at repo root |
| Every UI view is XML/View-based | ✅ app module has **0** Compose imports |
| Material 3 for all UI | ✅ `Theme.Material3.DayNight` + `Widget.Turtle.*` style vocabulary |
| Compose removed from the build | ✅ `compose = false`, no Compose deps, no Compose plugin |
| Rename → `TurtleLauncher` / `Endiq` / `com.endiq.turtlelauncher` | ✅ incl. JNI symbols & keystores |
| Full 1:1 port of every composable | ⏳ incremental — see "What is left" |

## Verified state of the app module

```
Compose imports in ZalithLauncher/src ............ 0
Unresolved imports from quarantined code ......... 0
build.gradle.kts buildFeatures.compose ........... false
Layout files .................................... 28
Source files in build ........................... 660 .kt
Files quarantined in legacy-compose/ ............ 255 .kt
```

> ⚠️ **Nothing has been compiled.** No Android SDK, no JDK 17, no Gradle in this
> environment (`keytool` is JDK 11 only). Everything below is statically verified by
> symbol analysis, never by a build. Expect compile fixes on the first real build.

## Compose-replacement API map

Do not reinvent these; they already exist and are used throughout the tree.

| Compose | Replacement | File |
|---|---|---|
| `mutableStateOf` / `mutableIntStateOf` / `mutableFloatStateOf` | `observable()` / `observableInt()` / `observableFloat()` / `observableBool()` | `utils/ui/ObservableValue.kt` |
| `Offset` | `Point2D` (packed-Long `Parcelable`) | `utils/ui/Point2D.kt` |
| `IntSize` | `android.util.Size` | — |
| `IntRect` | `android.graphics.Rect` | — |
| `Color` (compose) | `@ColorInt Int` | — |
| `AnnotatedString` / `buildAnnotatedString` / `withStyle` | `SpannableStringBuilder` + `styled()` | `ui/screens/game/elements/log_parser/Highlighter.kt` |
| `stringResource(...)` | `context.getString(...)` | — |
| `compositionLocalOf` | plain registry object (`FestivalRegistry`) | `utils/festival/_Local.kt` |
| `FiniteAnimationSpec` / `tween` / `Easing` | durations + project-local `fun interface Easing` | `utils/animation/{AnimationUtils,_Easing}.kt` |
| `@Composable` layout in a handler | `createGameContentView(parent): View` | `game/launch/handler/AbstractHandler.kt` |
| Compose nav back stack | single-Activity + Navigation Component | `res/navigation/nav_main.xml` |

## Architecture

Single-activity + Navigation Component. Nested Compose stacks became flat `<fragment>`
destinations; Compose dialogs became `<dialog>` fragments or `MaterialAlertDialogBuilder`.

**App shell:** `MainActivity` (`BaseViewActivity` + `NavHostFragment` + `BottomNavigationView`)

**Screens ported to fragments:** home, versions, accounts, download, multiplayer,
settings (+ about, renderer, game, control, launcher), common web screen, game overlay,
control editor.

**Activities rewritten this session:**

- `SplashActivity` — was `setContent { SplashScreen(...) }`; now `activity_splash.xml`
  with a progress indicator, status line and an arch-mismatch error card.
  `SplashOperation` converted from a `TitledNavKey` back-stack key to a plain `enum`.
- `ErrorActivity` — was `setContent { ErrorScreen(...) }`; now `activity_error.xml`.
  `ShareLinkOperation` was extracted to `crashlogs/` as a UI-free sealed interface.
- `ControlEditorActivity` — now hosts `ControlEditorFragment` (canvas + save FAB).
- `VMActivity` — the game surface was already a `TextureView`; only the Compose overlay
  was replaced by `GameOverlayFragment` (`fragment_game_overlay.xml`).

**New View widgets:**

- `LogPanelView` — RecyclerView log tail fed by `LoggerBridge.setListener`, coloured by
  the already-converted `LogHighlighter`.
- `ControlCanvasView` — custom `View` that draws, hit-tests, drags and resizes the control
  layout widgets; mutations go through `EditorViewModel.moveWidget/resizeWidget`.
- `InputMagnifierState` — Compose-free state for the text-input magnifier.
- `LocalFileRevisions` — `ConcurrentHashMap` + listener list replacing snapshot state.

## What is left

1. **Compile fixes.** Highest priority. The whole tree is compile-unverified.
2. **Support library modules are still Compose.** `LayerController`, `CardGrid`, `Guide`,
   `ColorPicker` and `PetLib` still declare the Compose plugin. The app no longer
   *imports* their Compose UI, but their *logic* (which the app does use —
   `ObservableControlLayout`, `GridCard`, `GuideKey`, `PetPreview`) is interleaved with
   Compose types. Each needs a View rewrite before `kotlin.compose` can leave the root
   `build.gradle.kts`.
3. **Screens not yet re-implemented** (files live in `legacy-compose/`, ~255 files):
   version detail + settings, version export/import, game launch flow, mod/resource-pack
   browsers, add-on download detail, account login sheets, skin/cape changer, control
   editor sub-menus (widget editor, layer editor, style cabinet), file manager, note
   weaver panel, sponsors, launcher upgrade.
4. **Nav actions still missing** in `nav_main.xml`: `action_settings_to_*`, `nav_web`.
5. **Version catalog cleanup** — unused Compose aliases in `gradle/libs.versions.toml`
   can be deleted once the support modules are converted.
6. **Snapshot size** — `.git` is 369 MB; consider `git gc --aggressive` or a fresh
   history before shipping.

## Licensing (GPL-3.0 §7)

- (a) Distinct name: **Turtle Launcher** / Endiq — done.
- (b) Notices: `xml_main_footer_unofficial` shown on splash, home and about.
- (c) Source headers preserved on every copied file.
- (d) No proprietary legal documents bundled (`legal-docs.sha256` intentionally absent).
