# Keepwell: plan

Keepwell is an open-source Android habit game. Habits, task steps and focus sessions become the resources of a small village. The village grows through the levels of its hearth, trains an army and takes the places on a campaign map. Battles are deploy-and-watch and only ever start when you start them.

GPL-3.0. No account, no ads, no tracking, no paywall. Releases go to GitHub Releases, installable with Obtainium. There is no store release for now.

## 1. What the market shows

| App | Rating (source) | Core loop | Top complaint |
|---|---|---|---|
| Monke – Habit Game (Android) | 3.0 from 132 reviews, 10K+ installs (Play, read 2026-12-04) | Habits and focus earn bananas, which buy decorations on islands; unlockable monke characters; editable world | Every feature needs a subscription ($9.99/month, $39.99/year or lifetime on iOS). An Android reviewer couldn't find the upgrade screen. |
| Monke (iOS) | 4.8, about 2K ratings (App Store) | Same, plus Live Activity, leagues, Discord guilds, hardcore focus with app blocking | Paywall right after install |
| Finch | about 4.9 (Play, per aggregators) | Self-care pet bird that grows with your goals | Premium upsell; "feels like feeding the app" (Slate) |
| Focus Friend | 4.4 Android, 4.3 iOS (Appbot, Sep 2025) | Bean knits while you focus, socks buy room decor; the bean is sad if you quit | Paid skins; some say it doesn't help |
| Forest | about 4.4 from 800K reviews (Play mirror) | Tree grows while you focus, dies if you leave | Bugs after updates, subscription pricing |
| Habitica | about 4.7 from 71K ratings (AppBrain) | RPG avatar; tasks deal damage and earn gold | Complex, no offline mode, sync errors. It is open source (GPL-3.0). |

I could not read live Play reviews for Finch, Forest or Habitica. Those ratings come from third-party mirrors.

Lessons:
1. People love the companion and the world. They hate paywalls and punishment, and the paid apps get 1-star reviews for both. A free GPL app that never takes away what you built has a clear position.
2. Forest's "your tree dies" and Monke's hardcore banana penalty work for some people and drive others away. Keepwell uses a gentle cost instead: leaving focus early pays half, a defence repairs everything, and nothing in the village is confiscated.
3. Monke treats starting as a side feature, but procrastination is a starting problem. Keepwell pays for pressing "start" before any work is done.

## 2. Game design

### Core loop
```
habit / task step / focus minute ──► resources and embers ──► build, train, research
        ▲                                                          │
        │                       buildings yield on active days ◄───┤
        │                                                          ▼
        └── iron, tribute ◄────────── campaign battles you start ◄─ army
```

### Earning (implemented in `core/Game.kt`, tested in `RulesTest.kt`)
| Action | Pays |
|---|---|
| Habit done | 10 + momentum (days kept in the last 14, capped at 10) of the habit's resource: food or timber |
| First habit after a missed day | +5 comeback bonus |
| Press "just 2 minutes" on a task | +2 embers, before any work is done |
| Finish a task step | +5 embers |
| Focus session finished | 1 ember per minute, +20% |
| Focus session left early | half the minutes done |
| Any focus time | builders work 5× faster while it runs |
| Each active day | every building's yield, plus tribute from every place taken |
| Timed habit kept in its window | +9 embers, and the trader's cart comes with one offer a day |

Momentum loses one point per miss and never resets to zero. Nothing lowers your store except spending.

### The village (`core/Village.kt`)
A 32 by 32 tile plot under the blight fog, which leaves 20 tiles across open at Hearth 1, 22 at Hearth 2 and 24 at Hearth 3. That is far more than the buildings need, so they stand apart on grass; when the game picks a spot it leaves a tile free all round. Dirt paths run from every door to the hall (`core/Paths.kt`). The town hall's level is the age: Hamlet, Town, Keep. Each age raises how many of each building you may have and how high they go. Reaching the Town age needs 3 active days and the Keep age 10, so ages follow showing up, not only resources.

| Building | Does |
|---|---|
| Hearth (was the town hall) | Its level sets what you may build; each level has a name: 1 Spark, 2 Kindling, 3 Ember |
| House | One builder each, up to 1, 2, 3 houses at Hearth 1 to 3; each level up makes every builder 5% faster |
| Army camp | Holds the army: 6, 8 or 10 places by level, up to 1, 2, 3 camps; troops wander its yard |
| Farm, lumber camp | Yield food and timber on each active day |
| Workshop | Wakes clay brutes and wicker archers; level 2 wakes moss colossi |
| Tower | Shoots raiders in a defence |
| Forge (Hearth 2) | Researches troop levels 2 and 3 with food and iron |
| Watermill (Hearth 2) | Farms yield half again as much; needs iron |
| Bell tower, training yard, scriptorium, standing stone | Come with a habit's goal (sleep, exercise, study, any other) and level with it (`core/Goals.kt`) |

Buildings are placed by hand and can be moved for free, also while they are being built.

Walls (`Walls` in `core/Village.kt`) work as in Clash of Clans: you lay them a tile at a time in straight lines (tap where a line starts, then where it ends; the next line starts where the last ended), they go up at once without builders, and you upgrade one tile or its whole straight row: timber palisade, stone, dressed stone. Each age allows more tiles (16, 36, 60) and a higher level. Taking a wall down pays nothing back.

Building takes real time: 5 to 15 minutes for a first-level farm, house or tower, up to 8 hours for the level 3 hearth. The Hearth gives one builder and each house one more. A new village starts with one house, so it has two builders, and each Hearth level allows one more house. Each builder works on one site. Builders keep working while the app is closed and work 5 times faster for every minute a focus session runs, so a 25-minute session is worth two hours of building. An upgrade leaves the building working at its old level until it is done. Nothing calls you back when a building is ready; the village shows it the next time you open the app.

### Troops and battles (`core/Battle.kt`)
Your troops are hearth constructs the workshop wakes: clay brutes fight up close, wicker archers shoot from range, moss colossi are fast and go for towers. The raiders come out of the blight: fog wolves, rot imps, bog slingers, mire trolls and blight champions, whose blows hit up to three troops standing close. Bog spiders spit web from range, and a webbed troop walks and strikes at half speed for 3 seconds. Bat swarms fly over walls, and only archers and other flyers can hit them. From Hearth 4 (Flame) the workshop wakes lantern wisps, flying lights that mend the troops near them and never fight. Taking Varn and reaching Flame opens the second campaign, the Drowned Marsh: seven places that end at the Mire Mother's nest. The Mire Mother spits web and calls up two spiderlings every 8 seconds, at most 12 in a battle. Marsh raiders fight at level 4, so its last places want troops researched to level 4, which the forge teaches from Flame. Before a defence the village screen shows a scout report: which raiders come and how many. The City of Varn ends the first campaign with a boss, the Blight King: a giant raider wrapped in fog, and troops inside his fog walk and strike at half speed. A battle is a deterministic simulation in ticks of 0.1 s with a 90-second limit. In an attack you pick a troop and tap the grass to drop one; you cannot drop next to the enemy's buildings. Walls block attackers: a troop walks round when the way round is at most 7 tiles longer than straight through and breaks the first wall in its way otherwise. Archers shoot over walls. Walls do not count towards stars. The Hill fort and the City of Varn have raider walls. Stars: one for half the buildings, one for the main building, one for all of them. Spoils are the destroyed share; the relic comes only with the place itself. Every troop you send onto the field is spent, win or lose; the ones you keep back stay in camp. A defence spends nobody.

### Campaign (`core/Campaign.kt`)
Seven places on one map, each opened by taking the one before: Wolf den, Old Mill outpost, Imp camp (repeatable, pays iron each time), Ford tower, Hill fort, Abbey ruins and the City of Varn. The last place of each campaign, the City of Varn and the Mire Mother's nest, also waits until 10 of the last 14 days were kept (`core/Gates.kt`). Defenders fight at the level of the place's age. Each place has a scouts' line that says which troops fit it, and from the Ford tower on, the army has to fit: the Ford tower has three heavy towers for the moss colossi, and at Varn a camp of clay brutes bogs down in the king's fog while wicker archers shoot him from outside it. Taken places pay tribute on every active day.

### Defence
The owner can start a defence at any time. Raiders come in three waves from a table per Hearth level (`Campaign.WAVES`); from Kindling on, the last waves fight at raider level 2. Your ready troops and towers hold the hall. Whatever breaks is repaired when the fight ends, win or lose. The first held defence each day pays iron and food and a banner.

### Start-helpers (anti-procrastination)
- **Now task:** one task at a time is pinned to the big button. The rest wait.
- **Split it:** a task is a list of steps, and the button always shows only the next one.
- **No smallest version:** a day counts only when the habit itself is done. Habits used to carry a smaller version that also counted; the owner removed it on 2026-12-05. Days kept that way in old saves stay kept.
- **2-minute start:** pressing start pays before any work is done.

### First run (`core/Onboarding.kt`)
A new game starts a short tour that teaches by doing: welcome and a first habit picked from five
starters (the real editor, a goal preset), keeping it for today, a first workshop, two clay brutes
trained and the Wolf den taken, then a word on the Hearth's next level and tomorrow. Every step can
be skipped. The step is saved, so a restart resumes it; a save from before the tour never shows it.
While the tour runs, and only then, the rules bend three ways: the village starts with two clay
brutes instead of four (leaving the tour before its fight gives the two back), the first workshop
is built in 15 seconds, and raiders do not gather at noon. Debug builds start the same way; the
debug menu has Replay tour (a new village) and Samples (three habits and a task).

### Pacing
`PlaythroughTest` plays a plain owner: four habits and one 25-minute focus session a day, spending on whatever it can afford, filling its camps while keeping the food for the next Hearth level, and attacking once its camps are full. It raids the bandit camp first while the next Hearth level is short of iron. It puts a builder back to work whenever one is free between 8:00 and 22:00, and its session does not speed the builders up. It trains the army each place's scouts advise, and attacks a place only once every camp its level allows stands at its best level. It reaches Hearth 2 on day 9, Hearth 3 on day 19, and takes the City of Varn on day 47. Every target falls to an army of its level and none falls to three wardens.

### Long-term direction (decided 2026-12-05, not built yet)
The game has no end, so it keeps paying for routines for as long as the owner keeps them.

**Progression like Clash of Clans.** The Wonder is gone. The climb goes on:
- more Hearth levels, each with a name;
- higher building levels;
- new buildings and new troops;
- bosses;
- more campaigns;
- outposts built on taken places;
- village expansions that open more ground.

New content comes in drops every few weeks, once the core below is solid. Nothing built is ever reset.

**Timed habits and events.** A habit can have a target time and a window, for example wake at 7:00 with a window of 6:45 to 7:15. It can be ticked only inside the window. After the window it is closed for the day. While the window is open, something happens in the village. The first event is a trader who sells goods found nowhere else. More events of this kind follow. An owner who sets up a timed routine needs those goods for some steps of the climb, so the routine is part of the progression. An owner with no timed habits never meets these steps and climbs the normal way.

**Habits grow.** After about three good weeks on a habit, the game suggests raising the bar: 1 page becomes 5, wake at 7:00 becomes 6:45. Saying yes unlocks something. Saying no costs nothing.

**Consistency gates.** Hearth levels already wait for active days. More steps work the same way, for example a campaign place that opens only after 10 of the last 14 days were kept.

**A real challenge.** Defences scale with the village, so raids get harder as it grows. Campaign places need a planned army, not just a full camp. Each campaign ends in a boss.

**Goals own buildings.** Habits keep paying resources as now. A goal also gets a building of its own: a bell tower for sleep that rings at the wake time, a training yard for exercise, a scriptorium for study. The building levels with how well its habits are kept, so each routine stands in the village.

**Nudges.** The game may push but never punishes. For example, if nothing is done by noon, raiders gather at the edge of the map. The owner chooses whether to fight them, and ignoring them costs nothing.

`docs/CONTENT.md` proposes the content: the Hearth, the core, and the first drops.

Build order for the core: timed habits with the trader, then goal buildings, habit growth, consistency gates, harder defences and campaign bosses, then nudges. Content drops come after.

### Not in v1
Gods and myth powers. App blocking and app limits (they need Accessibility or Usage Access). Other players, leagues and cloud sync.

## 3. Visual identity

A small isometric world in 3D, drawn with cel shading and ink outlines. The camera is orthographic at yaw 45 degrees and pitch 35 degrees; one finger pans, two pinch. The light bands and the outlines are baked into the models, so Godot draws them as they are. The Hearth's flame and the blight's cloud banks are drawn by Godot itself (`godot/fire.gd`, `godot/clouds.gd`). Controls are frosted glass panes over the scene, with moss chartreuse as the one action colour. `DESIGN.md` has the tokens and components.

The models are built by Blender scripts in `tools/art/` from bevelled primitives in one shared palette (`kit.py`), to the rules in `docs/ART.md`: one height scale for every building, where each level is taller than the last and only the highest reaches the cap, standing on a flat patch of trodden ground with a margin of grass inside its tiles, with no part too thin for its outline. The build fails when a model breaks the height or footprint rules. Units hang rigid parts on bones; their Idle, Walk and Attack clips are solved per frame from a walk cycle (`body.py`) and baked as keys. Buildings that repeat come in mirrored and recoloured looks, picked by id. The Hearth is a ring of hearth stones that grows with its level; the game draws its flame. The launcher icon is the Keep-age hall rendered in Blender (`tools/icon/keepwell_icon.py`).

### Motion
- A new building rises out of its footprint inside a timber scaffold, with the time left and a progress bar over it; an upgrade gets the scaffold.
- A finished building drops in with a spring.
- The Hearth's inked flame sways and flickers, throws sparks and lights the ground round it.
- The blight's cloud banks drift and part when the Hearth levels up.
- Ready troops wander the yards of their army camps and stand round the fire (`core/Camps.kt`).
- In battle, fighters bob as they walk, lean into each blow and fall over when beaten; a razed building turns to rubble; arrows and hit bars are drawn over the scene.

## 4. Tech stack

| Concern | Choice | Why |
|---|---|---|
| Language/UI | Kotlin, Jetpack Compose, Material 3 | Native, as asked |
| 3D | Godot 4.7 (Compatibility renderer) embedded as a fragment behind a transparent Compose layer; Kotlin sends the scene, camera and poses through a plugin (`stage/`), and the GLBs ship imported inside Godot's pack | Particles, shaders and cloud fog that Filament made hard; touch and game rules stay in Kotlin |
| Assets | GLB files built by Blender scripts; icon rendered by Blender | Original and GPL-clean |
| Data | One versioned JSON snapshot of the game state (kotlinx.serialization, AtomicFile) | The state is one small aggregate that the pure rules pass around |
| Reminders | Exact alarms, rescheduled on boot | Survives reboots |
| Sound | SoundPool for effects, MediaPlayer for music and ambience (`audio/`); recorded CC0 and CC BY effects in `assets/sfx` with `CREDITS.md`; licensed music from the private keepwell-audio repo, copied in at build time | Every trigger already lives in Kotlin, and Android's players stop with the activity. A build without the music runs silent |
| Focus | Foreground service with an ongoing countdown notification; leaving is detected with lifecycle `ON_STOP` | The system counts down; the app sends no per-second updates |
| Tests | JUnit for rules, battles, the campaign and a full playthrough | Rules are pure functions |
| Build/release | Gradle, AGP, GitHub Actions builds signed APKs, git-cliff release notes, Conventional Commits | Obtainium reads GitHub Releases |
| minSdk/target | 33 / 36 (compile 37) | |

Battery: the village, the parade ground and battles render every frame while on screen, because troops, the flame and the clouds move in all of them. The campaign map is a Godot scene too, so it renders every frame while open. Rendering only while something moves is open work.

## 5. Roadmap

1. **First version (this release):** village, three Hearth levels, ten buildings, three troops, forge research, seven targets, defence, habits, tasks, reminders, focus.
2. **Art pass:** modelled buildings, units and sites; walk and attack animations; cel shading and ink outlines in place of the pixel shader.
3. **Next:** a Glance widget for today's habits, backup and export to a file, sound, a light scheme.
4. **Later:** the long-term direction above, then content drops every few weeks. Also seasonal events, implementation-intention reminders ("after coffee, stretch"), tablet layout. Gods and myth powers if the war layer earns them.

## 6. Open decisions
- How strong a nudge may be before it feels like punishment.
- What each timed event gives, and which steps of the climb need it.
