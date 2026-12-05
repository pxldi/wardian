# UI kit

The Compose kit for the painted look the owner approved: parchment sheets in bronze rims, wood
headers and tab bars, crimson and gold enamel buttons, a HUD of storage bars and corner tiles over
the village. The reference is the mockup set in `.impeccable/mocks/hand` (`screens.py`,
`campaign_ui.py`, `fantasy4.py`). One CSS px there is one dp here, at 390 dp wide.

Code: `app/src/main/java/app/keepwell/ui/kit/`. Every screen is built from it. It takes plain values
(strings, numbers, icons, callbacks), never game state, so a screen maps its state onto it.

## Screen rules

- A screen shows only the currencies it can spend. The village HUD shows food, timber and embers,
  plus iron once there is some. The trader shows the currencies it takes. The bell tower shows embers alone.
  The army sheet shows food, timber and iron. If nothing on the screen costs a currency, its bar
  is not there.
- The Today screen shows no storage bars.
- Locked campaign places are fully hidden: no marker, no name, no lock. `PlaceMarker` has no
  locked state for that reason.

## Tokens

| File | What |
| --- | --- |
| `KwTokens.kt` | `KwColors` (palette by material: bronze, ink, parchment, wood, enamel, wax, coin, glass), `KwFill` (bar fills per resource), `KwSpace`, `KwRadius` |
| `KwPaint.kt` | `Corners`, `Ring`, `BoxShadow`, `kwFrame` (CSS box-shadow lists: drop shadows, outer rings, fill, inset shadows), `CssRadial` (CSS radial gradients), `KwBrush`, `KwShadow` |
| `KwType.kt` | `KwFonts`, `KwTypography`, `KwTheme`, `Kw.type` |
| `KwIcon.kt` | The 43 hand-drawn icons, generated |

Type:

| Face | Use | Styles |
| --- | --- | --- |
| Grenze Gotisch | display titles | `hero` 58, `display` 38, `displaySmall` 34, `banner` 24 |
| Grenze | buttons, titles, numbers | `sheetTitle` 24, `titleLarge` 21, `title` 19, `titleSmall` 17, `button` 21, `buttonSmall` 16, `tile` 17, `amount` 16, `number` 15 |
| Alegreya SC | small-caps labels | `section` 14, `label` 13, `caption` 11 |
| Alegreya | running text | `bodyLarge` 15, `body` 14, `bodySmall` 13 |

The fonts come from Google Fonts through the downloadable fonts provider
(`KwFonts.Downloadable`, certificates in `res/values/kw_font_certs.xml`). Each family lists the
device serif after the download, so text stays serif until the font arrives, and on phones
without Play services. `KwTheme` defaults to `KwFonts.Fallback` (serif only); screens pass
`KwFonts.Downloadable`.

## Components

| Component | File | Notes |
| --- | --- | --- |
| `FramedPanel` | `KwSurfaces.kt` | parchment or wood card in a bronze rim |
| `ParchmentSheet` | `KwSurfaces.kt` | wood header, title, `CloseButton`, optional `leading` (`HeaderNote`, `BackButton`) and `bottomBar` |
| `SheetTabs`, `SheetFoot` | `KwSurfaces.kt` | the wood bar at a sheet's foot, with tabs or with buttons |
| `SectionLabel`, `Modifier.rowCard` | `KwSurfaces.kt` | centred small caps; the card rows sit on (plain, selected, live) |
| `KwButton` | `KwButtons.kt` | tones Crimson, Gold, Ember, Blue, Off; sizes Small, Regular, Large; leading icon and trailing cost |
| `GhostButton` | `KwButtons.kt` | quiet text action such as Delete |
| `EmberPill` | `KwButtons.kt` | the glowing start pill in the village |
| `CornerTile` | `KwButtons.kt` | Battle, Build, Army tiles with an optional pip |
| `StorageBar`, `IconDisc` | `KwHud.kt` | HUD storage bar with fill and overhanging icon |
| `ProfileBadge`, `FlameMedallion`, `LevelCoin` | `KwHud.kt` | flame medallion, level coin, crimson name banner |
| `ResourceChip`, `Amount` | `KwHud.kt` | chip on dark glass; icon and amount inline, red when short |
| `EventTray` | `KwHud.kt` | collapsible tray under the profile; caller owns `expanded` |
| `WaxSeal`, `HabitRow`, `ListRow`, `RowText` | `KwRows.kt` | seal states Open, Kept, Missed, Now |
| `BuildingCard` | `KwRows.kt` | thumbnail card; states Ready, Busy (progress fill), Short, Locked |
| `LockBadge`, `StatTile`, `LabeledProgressBar` | `KwRows.kt` | |
| `KwToggle`, `KwStepper`, `StepButton` | `KwControls.kt` | |
| `SegmentedChoice`, `ChoiceCard` | `KwControls.kt` | |
| `StarRating` | `KwControls.kt` | optional raised middle star for results |
| `PlaceMarker` | `KwControls.kt` | campaign plaques: Taken, Again, Next |
| `FieldLabel`, `FieldWell` | `KwControls.kt` | editor labels and the input well |
| `CoachMark`, `StepDots` | `KwCoach.kt` | a tour step on oak: kicker, title, body, quiet actions and one ember action; dots for the steps |
| `CoachPointer`, `Modifier.coachTarget` | `KwCoach.kt` | ember ring and bobbing gold arrow at a control tagged by name; it takes no touches |

`KitSamples.kt` holds one sample per component. It feeds the `@Preview`s, the screenshot tests
and the contact sheet.

## Rules

- No emoji and no symbol characters in text. Arrows, crosses, plus and minus, play marks are
  drawn as vectors or taken from the icon set.
- Grenze Gotisch only for display titles. Never for anything a player has to read quickly.
- Every painted surface goes through `kwFrame`, so frames, rings and shadows stay consistent.

## Icons

`KwIcon` names every icon. Behind a name is either a vector drawable or a bitmap, and
`KwIcon.painter()` returns a Painter for both, so components never care which. `KwIconImage` also
takes any Painter.

- UI glyphs stay vector: close, back, forward, plus, info, settings, edit, lock, notify, day,
  focus, today. Their SVG sources are in `tools/ui/icons`.
- Things in the world (resources, items, units, buildings) are 3D renders. `tools/ui/icons3d.py`
  takes the 256 px PNGs (kept in `tools/ui/icons3d`), writes `kw_icon_<name>.webp` into the
  density buckets for a 48 dp base (192 px at xxxhdpi), and deletes the vector of that name.
- Any world icon without a render yet stays a vector converted from its SVG.

`tools/ui/svg2vd.py` converts the SVGs into `res/drawable/kw_icon_*.xml` and rewrites `KwIcon.kt`,
skipping names that have a WebP. It keeps linear and radial gradients (bounding-box units are
moved to viewport units), fill and stroke opacity, rotations and dashed strokes. Rerun both when
the art changes, bitmaps first, and never edit a generated drawable:

    python3 tools/ui/icons3d.py .impeccable/mocks/hand/icons3d
    python3 tools/ui/svg2vd.py .impeccable/mocks/hand/icons

`KitIconTest` renders every icon; `python3 tools/ui/icon_diff.py sheet.png` compares the vector
ones with the SVGs rendered by rsvg-convert.

## Screenshot tests

Goldens are in `app/src/test/screenshots/` (Roborazzi on Robolectric, no device):

    ./gradlew :app:recordRoborazziDebug     # after a deliberate change
    ./gradlew :app:verifyRoborazziDebug     # fails on any changed pixel

The goldens use the serif fallback, because Robolectric cannot reach the font provider. Plain
`testDebugUnitTest`, which CI runs, renders the samples without comparing them.
`python3 tools/ui/kit_sheet.py` builds a contact sheet of the goldens beside crops of the mockups.
