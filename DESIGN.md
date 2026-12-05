---
name: Keepwell
description: A habit game where your days build a cel-shaded village in 3D and your army takes the lands around it.
colors:
  bronze-hi: "#f2d08a"
  bronze: "#c8913a"
  rim-gold: "#e2b867"
  outline: "#3a240c"
  ink: "#3a2414"
  ink-muted: "#6e5030"
  ink-faint: "#7a5a36"
  light-cream: "#fff3d6"
  short: "#b32a2a"
  parchment-hi: "#f9efd6"
  parchment: "#ecd8ad"
  parchment-lo: "#dcbd88"
  wood-hi: "#5b3b22"
  wood: "#3a2515"
  crimson-hi: "#d9564a"
  crimson-lo: "#7a1c1e"
  gold-hi: "#f6d67a"
  gold-lo: "#b07a1c"
  ember-hi: "#ffa94a"
  ember-lo: "#c9501a"
  blue-hi: "#5b98e0"
  blue-lo: "#1f437b"
  off-hi: "#d8c9a8"
  off-lo: "#a8946c"
  wax: "#a8232a"
  coin: "#e2b44f"
  brass: "#ecd29a"
  smoke: "#ad120a06"
  live-text: "#b4441a"
  fill-food: "#f6d36a"
  fill-timber: "#d39a63"
  fill-iron: "#dfe5ea"
  fill-embers: "#ffc46a"
typography:
  hero:
    fontFamily: "Grenze Gotisch"
    fontSize: "58sp"
    fontWeight: 700
    lineHeight: "58sp"
  display:
    fontFamily: "Grenze Gotisch"
    fontSize: "38sp"
    fontWeight: 700
    lineHeight: "38sp"
  banner:
    fontFamily: "Grenze Gotisch"
    fontSize: "24sp"
    fontWeight: 700
    lineHeight: "24sp"
  sheet-title:
    fontFamily: "Grenze"
    fontSize: "24sp"
    fontWeight: 700
    lineHeight: "28sp"
  title-large:
    fontFamily: "Grenze"
    fontSize: "21sp"
    fontWeight: 700
    lineHeight: "22sp"
  title:
    fontFamily: "Grenze"
    fontSize: "19sp"
    fontWeight: 700
    lineHeight: "20sp"
  button:
    fontFamily: "Grenze"
    fontSize: "21sp"
    fontWeight: 700
    lineHeight: "24sp"
  button-small:
    fontFamily: "Grenze"
    fontSize: "16sp"
    fontWeight: 700
    lineHeight: "18sp"
  number:
    fontFamily: "Grenze"
    fontSize: "15sp"
    fontWeight: 700
    lineHeight: "18sp"
  section:
    fontFamily: "Alegreya SC"
    fontSize: "14sp"
    fontWeight: 700
    letterSpacing: "0.06em"
  label:
    fontFamily: "Alegreya SC"
    fontSize: "13sp"
    fontWeight: 700
    letterSpacing: "0.05em"
  body:
    fontFamily: "Alegreya"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "18sp"
  body-small:
    fontFamily: "Alegreya"
    fontSize: "13sp"
    fontWeight: 500
    lineHeight: "16sp"
rounded:
  chip: "8dp"
  field: "10dp"
  small: "11dp"
  row: "12dp"
  button: "14dp"
  card: "16dp"
  sheet: "20dp"
spacing:
  hair: "2dp"
  xs: "4dp"
  s: "6dp"
  m: "8dp"
  l: "12dp"
  xl: "16dp"
  xxl: "20dp"
  sheet: "16dp"
components:
  button-crimson:
    backgroundColor: "{colors.crimson-hi} to {colors.crimson-lo}"
    textColor: "#ffffff"
    typography: "{typography.button}"
    rounded: "{rounded.button}"
    height: "50dp"
  button-gold:
    backgroundColor: "{colors.gold-hi} to {colors.gold-lo}"
    textColor: "{colors.ink}"
    typography: "{typography.button}"
    rounded: "{rounded.button}"
    height: "50dp"
  button-small:
    typography: "{typography.button-small}"
    rounded: "{rounded.small}"
    height: "36dp"
  ember-pill:
    backgroundColor: "#ff9c34 to {colors.ember-lo}"
    textColor: "#ffffff"
    typography: "{typography.title}"
    rounded: "{rounded.card}"
    height: "58dp"
  sheet:
    backgroundColor: "{colors.parchment}"
    textColor: "{colors.ink}"
    typography: "{typography.sheet-title}"
    rounded: "{rounded.sheet}"
  row-card:
    backgroundColor: "#a6fffaec"
    textColor: "{colors.ink}"
    typography: "{typography.title}"
    rounded: "{rounded.row}"
---

# Design System: Keepwell

## Overview

Keepwell is a small world first and an app second. The village, the parade ground and the battlefield are full-bleed 3D scenes drawn by an embedded Godot engine through an orthographic camera at a fixed isometric angle. The campaign map is drawn in Compose. The models are cel-shaded with dark ink outlines baked in, and buildings share one height scale whatever their footprint: each level stands taller than the last and only the highest reaches the cap of 1.6 tiles, so nothing hides the village behind it. [docs/ART.md](docs/ART.md) has the modelling rules.

The controls are a painted kit laid over the world: parchment sheets in bronze rims, oak headers and foot bars, crimson, gold and ember enamel buttons, wax seals and brass coins. The kit lives in `app/src/main/java/app/keepwell/ui/kit/`, and [docs/UI.md](docs/UI.md) lists it component by component. The approved mockups are `.impeccable/review/design/*-coc.png`. One CSS px in the mockups is one dp, at 390 dp wide.

The mood is a sunny strategy board seen from above, framed like a board game box: bright grass and warm roofs in the middle, oak, brass and parchment round the edges.

## Colors

`KwColors` in `KwTokens.kt` names the palette by material. Every painted surface is a gradient from a lit top colour to a deep bottom colour.

### Surfaces
- **Parchment #f9efd6 to #dcbd88** is the body of every sheet, lit at the top centre and browned at the edge.
- **Oak #5b3b22 to #3a2515** is the sheet header, the foot bar and the tab bar.
- **Bronze #c8913a in a dark outline #3a240c** rims every sheet and card. Buttons and tiles take a gold rim #e2b867 in the same outline.
- **Dark smoke, #120a06 at 68% to 75% (`KwColors.Glass`),** carries the HUD pieces that float on the village: storage bars, chips, event trays and site timers. It has no blur.
- **Row cards** are cream #fffaec at 65% with a hairline #7a5320 at 25%. A live row is lit cream in an ember ring #ff9c34 with a soft orange glow. A selected row is a raised cream tablet in bronze.

### Enamel
- **Crimson #d9564a to #7a1c1e** is the main action: Attack, Raise, Save, Yes, and the close button.
- **Gold #f6d67a to #b07a1c** is the secondary action: Move, Map, Cancel, Buy, and the Build tile.
- **Ember #ffa94a to #c9501a** is the live thing: the start pill, Keep it now, Focus, and the ring of a timed habit whose window is open.
- **Blue #5b98e0 to #1f437b** is Defend.
- **Off #d8c9a8 to #a8946c** is a button that cannot act now. The kit has no disabled state, so the screens swap in this tone and ignore the tap.

### Text
- **Ink #3a2414** on parchment, with **ink muted #6e5030** and **ink faint #7a5a36** for detail lines and kept habits.
- **Light cream #fff3d6** on oak, enamel and the village, always with a hard black drop (`KwTextShadow.OnDark`, `OnEnamel`) so it reads over white cloud and green grass.
- **Short #b32a2a** marks a cost the store cannot pay and a one-line reason something is blocked.
- **Live text #b4441a** is for time left in an open window.

### Resources
There are four, as in Clash of Clans: timber (its gold), food (its elixir), iron (its dark elixir) and embers (its gems). Each has one icon and one bar fill (`KwFill`), used everywhere it appears: food #f6d36a, timber #d39a63, iron #dfe5ea, embers #ffc46a. The kit still holds the stone, lore and relic icons and fills from before save version 6, and the work icon now marks only the forge; the game no longer uses the rest. The work fill #a7d65a stays for progress bars that are not a resource.

### World
Grass with a lighter checker, dirt paths, warm roofs (orange, red, blue by building). One sun from the upper left, so the two visible walls of every building differ in shade. A placement ghost's footprint is #b8d534 where it fits and #ff7a59 where something is in the way; a selected building's is #e8d9b0.

## Typography

Four faces from Google Fonts, set in `KwFonts` (`KwType.kt`) and loaded through the downloadable fonts provider. Each family lists the device serif after the download, so text stays serif while the font loads and on phones without Play services.

| Face | Use | Styles (sp) |
| --- | --- | --- |
| Grenze Gotisch | display titles only | hero 58, display 38, displaySmall 34, banner 24 |
| Grenze | buttons, titles, numbers | sheetTitle 24, titleLarge 21, title 19, titleSmall 17, button 21, buttonSmall 16, tile 17, amount 16, number 15 |
| Alegreya SC | small-caps labels | section 14, label 13, caption 11 |
| Alegreya | running text | bodyLarge 15, body 14, bodySmall 13 |

Grenze Gotisch never carries anything a player must read quickly. Section labels are centred small caps between groups of rows. Body text explains in one or two short sentences.

## Layout

- A screen has three layers: the world, the mist, the kit. `Mist` darkens the top 190 dp and the bottom 260 dp of a scene so the HUD reads on bright grass and cloud.
- There is no tab bar. The village HUD follows a base builder's layout:
  - Top left: the profile badge (the Hearth's flame in a bronze medallion, its level on a gold coin, the Hearth's name on a crimson banner). Event trays stack under it.
  - Top right: storage bars for the currencies this screen can spend. The village shows food, timber and embers, plus iron once there is some. The trader shows food, timber and iron. A goal building shows embers alone. The Battle sheet shows food, timber and iron. The Today sheet and the editor show none.
  - Bottom corners: the Battle tile (crimson, with an orange pip while today's defence still pays) and the Build tile (gold).
  - Between them: the Today chip (a wax seal per habit) over the ember start pill.
  - Above that row: the Army chip and the builders chip.
- Today, Battle, Build, the trader, the building, site, wall and goal sheets, the growth sheet and the editor slide up over the village. Army and the campaign map are full screens. A running focus session has its own screen.
- Inside a sheet: 16 dp side padding, rows full width with 6 dp between them, a section label over each group.

## Elevation & Depth

Depth comes from the world and from paint. Nothing is blurred. Every painted surface goes through `kwFrame`, which draws the mockups' CSS box shadows in order: drop shadows, then rings outward from the edge, then the fill, then inset shadows.
- Sheets and cards: a bronze ring of 2 dp and an outline ring of 3.5 dp (`KwShadow.SheetRings`), and a drop of 10 dp blurred 24 dp.
- Buttons: a gold rim and an outline, a drop of 5 dp, and gloss (a light inset at the top, a dark inset at the bottom).
- Corner tiles: a thicker rim of 2.5 dp and 4.5 dp.
- Discs (coins, medals, steppers, wax seals) are radial gradients lit from the upper left.

An open sheet dims the village under it with a scrim from 20% black at the top to 60% at the foot.

## Shapes

Radii from `KwRadius`: 8 dp chips, 10 dp input wells, 11 dp small buttons, 12 dp rows, 14 dp buttons, 16 dp cards and the ember pill, 20 dp for the top of a sheet. Medals, coins, seals and the stepper buttons are circles. In the world, footprints are square frames of thin bars on the ground.

## Components

[docs/UI.md](docs/UI.md) lists every kit component with its file. This section says how the screens use them.

### Start Pill (signature)
The glowing ember pill in the middle of the village: a small-caps kicker ("Begin · +2 embers", or the time left) over the next step's name. A tap starts the now-task, a second tap finishes the step. With no task waiting it opens the editor for a new one.

### Sheets
`ParchmentSheet` has an oak header with the title, an optional note or back button at the left and the red close button at the right, then a parchment body. Its optional oak foot holds `SheetTabs` (Today: Habits, Tasks, Focus; Build: Buildings, Walls) or the sheet's buttons in a `SheetFoot`. A sheet slides up on a spring and stops at its content's height. The Build sheet stops at 68% of the screen so the storage bars stay in view.

### Buttons
`KwButton` comes in five tones and three sizes (Small 36 dp, Regular 50 dp, Large 58 dp), with an optional leading icon and a trailing cost ("Raise · 30 embers"). `GhostButton` is the quiet text action in a foot bar, such as Delete. `CornerTile` is the square Battle and Build tile.

### Rows
A row card has a leading slot (wax seal, medal, thumbnail, icon), a title over a detail line, and a trailing amount, cost or button. A tap does the row's action; a long press opens the editor where there is one. A habit row leads with a `WaxSeal`: an open dashed slot, a crimson kept seal, a faint missed slot, or today's slot ringed in ember.

### Timed Habit
A timed habit whose window is open leads the Today list on a live card: a timer medal, the name, "Open 06:45 to 07:15 · 27 min left", its reward and the embers it brings, an ember Keep it now button, and a line that opens the trader while his cart is here. A closed window fades its row.

### Event Trays
Dark smoke tablets under the profile, each with a gold icon disc, a title and one short line ("Trader · A sack of iron", "Raiders · Up to 8 iron", "Ready for more · Stretch"). The copy stays short because the storage bars sit beside them. A tap opens what the tray offers.

### Goal Buildings
The bell tower, training yard, scriptorium and standing stone share one sheet: the building in a brass medal with its level coin, what it does now, the last seven days of its goal as wax seals, progress to the next level as a labelled bar in embers or in days kept, the cap until a harder version is taken, and the Hearth's need.

### Placement
Tapping a building in the Build sheet puts a ghost of it on the first free spot with a footprint frame. A tap on the ground moves it. An oak panel at the bottom confirms or cancels.

### Building Sites
A building under way stands in a timber scaffold with a timber footprint frame. A new building rises from a fifth of its height to full height as the work goes on; an upgrade keeps its old model. A dark smoke chip over the site shows the time left and an ember progress bar. While a focus session runs, the time turns gold and carries "×5".

### Battle
The fight draws its own scene over everything. A top bar shows the target, the share destroyed, the time left and the stars. A bottom bar holds the troop chips with how many are left, Call them back or Leave, and Speed. The result card is a parchment `FramedPanel` with the stars, the spoils, the troops spent and, after a defeat, what the scouts say.

### Campaign Map
A drawn map: grass, a river, pines, hills and roads. `PlaceMarker` plaques name the places: Taken with stars, Again with a raid-again line, Next in crimson with an arrow. Locked places are not shown at all. The plaques avoid each other and the markers. A tap opens the place's card with what holds it, its spoils and Attack.

### Army
A full screen with the troop list (Train) and a Forge tab (level, health, Research). Each blocked action says why in one line.

### First-run tour
A new game opens on the welcome (mockup `welcome-coc`): the Hearth's flame in its medallion, the
wordmark, one line, a grid of first habits and the ember "Light the hearth". After it, each step is
a `CoachMark` on dark oak in the middle of the village, or at the top while a sheet is open, and a
`CoachPointer` rings the real control to use. Nothing is blocked: the player does every step with
the game's own controls. Every coach mark has Skip step and End tour.

### Launcher Icon
A bronze lantern with a three-tongue flame on a teal night, rendered in Blender from the game's lantern model at the game's camera angle. README.md describes the pipeline.

## Icons

`KwIcon` names every icon and `KwIconImage` draws it. A component never needs to know which kind sits behind the name.
- **Things in the world are 3D renders**: resources, items, units and buildings. `tools/ui/icons3d.py` installs 256 px renders as WebP in the density buckets for a 48 dp base.
- **UI glyphs stay vector**: close, back, forward, plus, info, settings, edit, lock, notify, day, focus, today. Their SVG sources are in `tools/ui/icons`, and `tools/ui/svg2vd.py` converts them.
- **A building's icon always comes from the game's own model**, rendered from the game's camera like the launcher icon, so the thumbnail and the village show the same building.
- No emoji and no symbol characters in text. Arrows, crosses, plus and minus and play marks are drawn or taken from the icon set.

## Do's and Don'ts

### Do:
- Keep the world visible on every main screen.
- Show a cost as icons and numbers, red where the store is short.
- Say why something is blocked in one short line ("Build a forge first").
- Keep one crimson or ember action per sheet foot; the rest are gold.
- Show only the currencies the screen can spend.
- Put text on the village on dark smoke or give it the hard drop.

### Don't:
- Don't put gems, speed-ups for sale or anything that pressures the owner to come back at a set hour. Build times are shown, but no notification calls the owner back when a building is ready.
- Don't destroy the village: a defence repairs everything, win or lose. Troops sent into an attack are spent, as in other base builders; the home village never loses anything.
- Don't use flags or emblems tied to real armies or movements on banners and markers.
- Don't paint a surface outside `kwFrame`, add a tab bar, or blur the world behind a panel.
- Don't use Grenze Gotisch for anything a player has to read quickly.

### Gaps (known, not built)
- `KwButton` has no disabled state. Screens fake one with the Off tone.
- `EmberPill` has no line limit, so the start banner uses its own one-line copy.
- A `KwButton` with a label, an icon and a cost wraps when three share a foot bar. The goal sheet moves Move into the body when Raise and Trader both show.
- `BuildingCard` holds one cost. Most buildings cost two or three things, so the Build sheet uses its own row.
- Kit rows have no long press and no semantics. The screens wrap them.
- `KwFill` has no relic fill.
- The building icons are still stand-ins from the kit's render set (`tools/ui/icons3d`), not renders of the game's models. The farm shows food, the standing stone and the watermill share the menhir, and the barracks and the training yard share the yard.
- No troop portraits except the wisp. Every other troop shows the army helmet.
- The screenshot goldens use the serif fallback, because Robolectric cannot reach the font provider.
