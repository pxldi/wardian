# Keepwell: content plan

The owner decided the direction on 2026-12-05 (PLAN.md, "Long-term direction"): no end, a climb like
Clash of Clans, timed habits with events, goals that own buildings, hard battles with bosses. This
file turns that into content. Everything below is a proposal until the owner says yes, and every
number is a target that `PlaythroughTest` will check once it is built.

## The Hearth

The town hall becomes the Hearth. The village's troops are hearth constructs, so they come from the
same fire. The Hearth's level replaces the age. Each level has a number and a name of its own, shown
together: "Hearth 4 · Flame". The owner approved the scheme and the names on 2026-12-05, and the
rename has shipped.

| Level | Name | Today | Target day |
|---|---|---|---|
| 1 | Spark | Hamlet | 0 |
| 2 | Kindling | Town | 7 |
| 3 | Ember | Keep | 19 |
| 4 | Flame | first drop | 45 |
| 5 | Blaze | second drop | 74 |
| 6 | Bonfire | third drop | 93 |
| 7 | Beacon | | |
| 8 | Pyre | | |
| 9 | Furnace | | |
| 10 | Hearthfire | | |
| 11 | Sunfire | | |
| 12 | Starfire | | |

Each content drop adds one level and its name, so a new name is needed every few weeks and the list
never has to be finished in advance. After level 6 each level should take about three weeks to
reach, which is also the drop cadence, so a player who keeps their habits reaches the top level
around the time the next drop lands.

The flame on the Hearth grows and changes colour with the level: amber, then gold, then white. The
active-day gate stays: each level needs more days kept, as the ages do now.

### The fog edge

The blight fog stands round the village. Every Hearth level pushes it back and opens more ground,
which is how the village expands. The plot is 32 tiles across; the open square is 20 tiles at
Spark, 22 at Kindling and 24 at Ember (built), then 2 more every second level up to 32. Nothing new
can be built under the fog, but what stood there before stays. The fog is a grey-lavender blanket
with a bank of cloud puffs along its edge, and raiders in a defence walk out of it.

### Height after level 3

`docs/ART.md` gives each level 0.2 more height up to the 1.6 cap, which fits three levels. From
level 4 on, buildings stay at the cap and change their material instead, in bands of three levels,
as walls already do:

| Levels | Look |
|---|---|
| 1 to 3 | timber and thatch (today's models) |
| 4 to 6 | stone walls, slate roofs |
| 7 to 9 | dressed stone with gold trim |
| 10 to 12 | emberstone, glowing seams |

Inside a band, small parts mark the level: one, two or three banners.

## The core

The core comes before any drop. It is the base the drops build on.

**Four resources** (save version 6). The village had eight resources; it now has four, as Clash of
Clans does: timber builds (its gold), food feeds the army and pays for the Hearth and the forge (its
elixir), iron comes from war (its dark elixir), and embers come from focus, task steps and timed
habits (its gems). Stone became timber, lore food and each relic 25 iron. Work became embers one for
one, and each old ember 3 new ones, the work the trader charged for one. The quarry became a lumber camp and the library a farm, so the lumber
camp and farm allow as many as the two did together. Habits yield food or timber. Places that paid a
relic on taking pay only their spoils: iron pays for research, so a relic's worth of iron on top
sped the campaign up by about five days. The trader no longer sells embers: a timed
habit kept in its window pays 9 embers on the spot, and goal buildings are raised with 36, then 90
embers. A harder version pays 30. Older saves are converted on load and lose nothing. The notes
below keep the names of the time they were written in.

1. **Hearth and fog edge** (done). Rename the town hall and ages. The Wonder goes. A save that has a
   Wonder, or a Wonder site, gets its full cost back, relics included. Relics get new uses: Hearth
   levels from 4 on and outposts need them. Code facts: `Kind.Wonder` is in saves. `counts`,
   `maxLevel`, `Walls.COUNTS` and `Campaign.waves(age)` are tables with three entries that become
   per-level tables. Troop enum names are save ids and keep their names.
2. **Army camps** (done). Camps hold the army, and troops stand and wander in them. Houses get a
   new job: each house gives one builder, and each house level makes every builder 5% faster. A
   camp holds 6, 8 or 10 troops by level; the Hearth allows 1, 2 and 3 camps and 1, 2 and 3 houses,
   so the army room (10, 20, 34) and the builders (2, 3, 4) per Hearth level stay as they were. A
   new village starts with one house. An older save gets free camps for the room its houses gave.
3. **Timed habits and the trader.** A habit gets a target time and a window, for example 7:00 with
   6:45 to 7:15. It can be ticked only inside the window. While the window is open, a trader's cart
   stands by the Hearth. The trader sells **embers**, a new resource found nowhere else, plus one
   rotating offer such as a cheap troop or a builder's hour. Embers level goal buildings (next
   point). The owner confirmed:
   - A missed window counts as a missed day for momentum.
   - The comeback bonus applies as usual.
   - A window that would run past midnight ends at 23:59.
   - There is no smallest version any more: a day counts only when the habit itself is done.
     Days kept with it in old saves stay kept.

   Built (`core/Trader.kt`, `TimedHabitTest`), waiting for review. A window is the target time
   with 10, 15 or 30 minutes either side and never crosses midnight. The cart stands from the
   window's start until 20 minutes after its end. The trader sells embers only to an owner who kept
   a timed habit in its window that day, 3 per habit, at 5 food or 3 work each, so opening the
   app in the window is not enough. The rotating offer changes daily and does not need the habit
   kept: a clay brute (4 food), a builder's hour (20 food, 10 timber), 5 iron (40 stone) or 20 lore
   (30 timber). All these prices are provisional; the owner will balance them later.
4. **Goal buildings.** Setting up a goal gives a building for it. The first ones:

   | Goal | Building | What it gives |
   |---|---|---|
   | Sleep and waking | Bell tower | rings at the wake time; builders work faster for an hour after it rings |
   | Exercise | Training yard | troops have more health |
   | Study and reading | Scriptorium | more lore |
   | Any other goal | Standing stone | a small boost to all yields |

   A goal building levels with how well the goal's habits are kept. A goal with a timed habit levels
   with embers from its event instead. Each Hearth level needs every goal building at a minimum
   level, so for an owner with a timed routine the routine is part of the climb. If a timed habit
   is deleted, its building keeps its level and from then on levels by days kept. Its count of days
   kept starts at zero.

   Built (`core/Goals.kt`, `GoalsTest`), waiting for review. A habit's editor has a goal (none,
   sleep, exercise, study, other), and the goal's building stands as soon as one habit has it. It
   is not in the build list and needs no builder. Without a timed habit it reaches level 2 at 7 days
   kept and level 3 at 21; with one it costs 12 and then 30 embers. Hearth 2 needs every goal
   building at level 1, Hearth 3 at level 2, later levels at 3. A goal with no habit left keeps its
   building and gates nothing. Effects by level 1, 2, 3: the bell rings when a sleep habit is kept
   and builders work 1.5, 2 or 2.5 times as fast for the next hour (not on top of focus); the
   training yard gives troops 5, 10 or 15 % more health; the scriptorium copies 4, 7 or 10 lore a
   day; the standing stone adds 5, 8 or 12 % to every daily yield. The ember costs, day thresholds
   and effect sizes are provisional; the owner will balance them later. A second playthrough with a
   timed wake-up habit and a study goal, paying for embers in spare work first, reaches Hearth 2 on day 9
   and Hearth 3 on day 19, as the plain one does.
5. **Habit growth.** After about three good weeks on a habit, the game suggests a harder version: 1
   page becomes 5, wake 15 minutes earlier. Saying yes gives an ember bonus and raises the goal
   building's level cap. Saying no costs nothing.

   Built (`core/Growth.kt`, `GrowthTest`), waiting for review. "Good weeks" means kept on 6 of every
   7 days asked over the last 21 (18 days for a daily habit). The harder version is a timed sleep
   habit 15 minutes earlier, else the first number in the name raised (1 to 5, then up by half in
   fives), else one more day a week, else the owner writes it in the editor. Yes pays 10 embers
   and raises the goal building's cap by one. The owner confirmed that goal buildings stop at level 2 until then. Yes
   or no, the next suggestion waits 21 days.
6. **Consistency gates.** Some steps need days kept, as the Hearth already does. For example, the
   last place of each campaign opens only after 10 of the last 14 days were kept.

   Built (`core/Gates.kt`, `GatesTest`), waiting for review. A gate is "kept of the last days,
   today included", counted on active days. The rule lives apart from the campaign so other steps
   can use it. The one gate so far is on the place that ends a campaign: one that no other place
   follows and that is not repeatable, so the City of Varn and the Mire Mother's nest, and each new campaign's last
   place without more code. The plain playthrough still takes Varn on day 44; a player who keeps
   every other day takes the abbey but never the city.
7. **Harder battles and the first boss** (done). Defence waves come from a table per Hearth level.
   Each place has a scouts' line and a fitting army. A camp is full only when every camp the
   Hearth allows stands at its best level, and the bot waits for that. The Ford tower has three
   heavy towers for the moss colossi; blight champions' blows hit three troops. The City of Varn
   ends the first campaign with **the Blight King** (800 health, 1280 at level 3), whose fog slows
   troops within 2.6 tiles to half speed. Archers outrange it. A full camp of clay brutes takes no
   star from Varn, and the fitting army takes two only after forge research. The ordinary raider
   once called "Blight king" is now "blight champion".
8. **Nudges.** If nothing is done by noon, raiders gather at the fog edge. The owner chooses
   whether to fight them, and they leave at midnight if nobody does. Holding them pays a little
   iron. This keeps the rule that the owner starts every fight.

   Built (`core/Nudges.kt`, `NudgesTest`), waiting for review. "Nothing done" means no habit kept
   that day, and an owner with no habits is never nudged. The raiders are one wave, 5 to 7 units by
   Hearth level, standing inside the fog edge as props. They take nothing. Keeping a habit after
   noon does not send them away; only a fight does. The fight is optional and ignoring them costs
   nothing. Holding them pays iron in proportion to the share of buildings left standing, up to
   2 + 2 per Hearth level (4, 6, 8) and at least 1, once a day, so a well-built defence pays more.
   The amounts are provisional. A noon notification on its own "Nudges" channel says they are there; it reads the
   save when it fires and stays quiet once a habit is kept.

Models for the core: about 14. These are a restyled Hearth for levels 1 to 3, an army camp, the
trader's cart, three levels each of the bell tower, training yard and scriptorium, a standing stone,
and the Blight King.

## Drops

Each drop adds one Hearth level, higher levels for some buildings, at least one unit and a piece of
campaign. Every model is built by our own Blender scripts, so a drop should stay at about 6 to 8 new
models.

### Drop 1: Flame (Hearth 4)

Shipped. The plain player takes Varn on about day 44, raises the Hearth to
Flame the next day and needs about three weeks for the marsh (see `PlaythroughTest`). Flame also
opens troop level 4 at the forge, which the marsh's last places need.

### Pacing: something every day or two

`PlaythroughTest` counts what the plain player gets each day: a building or upgrade finished, a
troop or research level, a troop unlocked, a place taken, a Hearth level. The longest stretch with
none of these may be 1 day in the first two weeks, 2 days up to Flame and 3 days after it. The
Hearth levels wait for active days (6, 18 and 45) more than for resources, so the stock in between
goes into the many small upgrades.

- Level 4, in the stone band, for the Hearth, houses, towers and walls. (Done. Granite and stone,
  and the Hearth's flame turns pale blue. Flame also allows a fourth house, a fourth camp and a
  fifth tower.)
- New troop: **lantern wisp**, a flying light that heals troops near it. (Done. It opens at Flame,
  needs a level 2 workshop and only ranged foes and towers can hit it.)
- New raiders: **bog spider**, whose web slows troops, and **bat swarm**, which flies over walls.
  (Shipped ahead of the drop: both raid from Hearth 2 and 3 and guard the Hill fort and the Abbey.)
- Campaign 2, **the Drowned Marsh**: seven places that end in a boss, **the Mire Mother**, a giant
  spider who calls up small spiders. (Done. It opens at Flame once Varn has fallen; she calls two
  spiderlings every 8 seconds, at most 12 a battle.)
- New timed event: **night watch**. A bedtime habit ("in bed by 23:00") brings wisps that guard the
  village, and the next defence starts with a free wisp. (Done. A timed habit whose target time is
  20:00 or later is a bedtime habit. Kept in its window, it sets three wisps round the Hearth until
  7:00 and leaves one free wisp for the next fight at home, the noon raiders included. The wisp
  fights at the forge's wisp level and is used up whether the fight is held or lost.)

### Drop 2: Blaze (Hearth 5)

Shipped. The plain player takes the Mire Mother's nest on day 69 and raises the Hearth to Blaze on
day 74, as soon as it has 72 active days, the iron and a relic. It holds Blaze until the nest falls,
as it holds Flame until Varn. Blaze then gives it something new every day or two until day 93, 19
days. After that it has nothing left to build, so Drop 3 should land by about day 93. Every number
below is provisional.

- Level 4 for farms, lumber camps, quarries and the library. (Done. Stone band: the build turns
  timber to stone, and the farm and lumber camp get slate roofs. Each costs 20 to 30 iron and takes
  8 hours, which spreads them over the Blaze weeks.)
- New troop: **stone ram**, which goes for walls first. (Done. It opens at Blaze with a level 2
  workshop: 480 health, 16 damage, 3 places in camp, 30 food, 20 stone and 2 iron. It walks past
  troops to the nearest wall and hits walls 5 times as hard. Once no wall stands it fights like a
  brute. No campaign place is left with walls by the time the plain player reaches Blaze, so the
  ram's first real use is Campaign 3.)
- New defence: **ember mortar**, which hits an area. (Done. One at Blaze: 400 health, 26 damage to
  every raider on foot within 1.2 tiles of where the shot lands, one shot every 4 seconds, reach
  7.5 tiles. It cannot hit fliers or anything within 2 tiles. Costs 300 stone, 60 lore, 30 iron.)
- **Outposts**: taken places can be built up. A built-up outpost pays more tribute, and raiders try
  to take it back in an optional defence. (Done. From Blaze, a place that is yours and pays tribute
  can be built up at once for one relic and stone, timber, iron and work by how far out it lies.
  It then pays its tribute twice. Every third day raiders come for one outpost in turn. Holding it
  pays iron by the share left standing and food; losing or ignoring it costs nothing, and they
  leave at midnight. The plain player has 5 relics, so it builds 5 outposts.)
- Blaze also allows a sixth tower, 100 tiles of wall and a bigger raid in a defence, and the
  Hearth's flame turns violet.

### Drop 3: Bonfire (Hearth 6)

- The fog moves back further (26 tiles), and level 5 for core buildings.
- New troop: **hearth drake**, a small flying fire-lizard that breathes in a line.
- Campaign 3, **the Ashen Hills**, with the boss **the Fog Wyrm**.
- New goal building: **kitchen garden** (eating well).

### Later, one line each

- Beacon: watchtowers that show the next campaign's map, and a fourth goal building.
- Pyre: troop level 4 at the forge, the raider **rot giant**.
- Furnace: the emberstone band begins, plus a new campaign.
- Seasonal events: a winter fair with timed evening habits and a summer festival.

## Open questions for the owner

- The Hearth names, and whether a name per level is right.
- Whether houses should give builders.
