package app.keepwell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.keepwell.core.Actions
import app.keepwell.core.Building
import app.keepwell.core.Camps
import app.keepwell.core.Construction
import app.keepwell.core.GameState
import app.keepwell.core.Ground
import app.keepwell.core.Kind
import app.keepwell.core.Models
import app.keepwell.core.Paths
import app.keepwell.core.Prop
import app.keepwell.core.Village
import app.keepwell.stage.Actor
import app.keepwell.stage.Fog
import app.keepwell.stage.Poses
import app.keepwell.stage.Scene
import app.keepwell.stage.SceneBuilder
import app.keepwell.ui.kit.Kw
import app.keepwell.ui.kit.KwColors

/**
 * The village in 3D. Ready troops wander their army camps ([Camps.pose]); [placing] shows a ghost and its
 * footprint, green where it fits and red where it does not. [selected] gets a footprint frame.
 */
@Composable
fun VillageScene(
    s: GameState,
    modifier: Modifier = Modifier,
    cam: IsoCam = rememberIsoCam(),
    placing: Placement? = null,
    placeFits: Boolean = true,
    selected: Int? = null,
    /** Tiles of a wall line being laid, shown as ghost wall. */
    wallDraft: List<Pair<Int, Int>> = emptyList(),
    wallFits: Boolean = true,
    selectedWall: Pair<Int, Int>? = null,
    /** Things that stand in the village for a while, such as the trader's cart. */
    props: List<Prop> = emptyList(),
    onTap: ((Int, Int, Ground) -> Unit)? = null,
    overlay: @Composable BoxScope.(IntSize) -> Unit = {},
) {
    val scene = remember(s, placing, placeFits, selected, wallDraft, wallFits, selectedWall, props) {
        villageScene(s, placing, placeFits, selected, wallDraft, wallFits, selectedWall, props)
    }
    val walkers = scene.actors.size
    IsoStage(
        cam, scene, modifier,
        onFrame = { nanos, poses ->
            val t = nanos / 1e9f
            for (i in 0 until walkers) stroll(poses, Camps.pose(s, i, t), i, t)
        },
        onTap = onTap,
        overlay = { size ->
            for (c in s.sites) key(c.id, c.upgrade) { SiteChip(cam, size, s, c, s.focus != null, placing?.moving == c.id) }
            overlay(size)
        },
    )
}

/** Everything the village shows, as Godot draws it. */
fun villageScene(
    s: GameState,
    placing: Placement? = null,
    placeFits: Boolean = true,
    selected: Int? = null,
    wallDraft: List<Pair<Int, Int>> = emptyList(),
    wallFits: Boolean = true,
    selectedWall: Pair<Int, Int>? = null,
    props: List<Prop> = emptyList(),
): Scene {
    val g = SceneBuilder()
    g.model("ground", "ground", 0f, 0f, 0f)
    val paths = Paths.tiles(s)
    for ((x, z) in paths) {
        g.model("path:$x:$z", "path", x + 0.5f, 0.004f, z + 0.5f)
        // A link runs to the next path tile in +x and +z; the one before draws the link in -x and -z.
        if (x + 1 to z in paths) g.model("pathx:$x:$z", "path_link", x + 1f, 0.004f, z + 0.5f)
        if (x to z + 1 in paths) g.model("pathz:$x:$z", "path_link", x + 0.5f, 0.004f, z + 1f, rotY = 90f)
    }
    // From each door tile on the network up to its building's door.
    for (b in s.buildings) {
        val (x, z) = Paths.door(b)
        if (x to z !in paths) continue
        g.model("door:${b.id}", "path_link", x + 0.5f, 0.004f, z.toFloat(), rotY = 90f)
    }
    for (b in s.buildings) {
        if (placing?.moving == b.id) continue
        Models.building(b).let { g.model("b:${b.id}", it, b.cx, 0f, b.cz, drop = true, fire = Models.fire(it)) }
    }
    for (c in s.sites) {
        if (placing?.moving == c.id) continue
        site(g, c)
    }
    for (p in props) g.model("prop:${p.model}:${p.x}:${p.z}", p.model, p.x, 0f, p.z, rotY = p.turn)
    val posts = s.walls.associate { (it.x to it.z) to Models.wall(it.level) }
    wallPieces(g, "wall", posts)
    if (wallDraft.isNotEmpty()) {
        val ghost = wallDraft.filter { it !in posts }.associateWith { Models.wall(1) }
        wallPieces(g, "draft", ghost + posts.filterKeys { it in wallDraft }, only = ghost.keys)
        for ((x, z) in wallDraft) g.footprint("draftframe:$x:$z", x, z, 1, if (wallFits) GhostOk else GhostBad)
    }
    selectedWall?.let { (x, z) -> g.footprint("wallframe", x, z, 1, SelectFrame) }
    placing?.let { p ->
        // The id the building will get, so the ghost shows the look it will be built in.
        val ghost = Building(p.moving ?: s.nextId, p.kind, 1, p.x, p.z)
        Models.building(ghost).let { g.model("ghost", it, ghost.cx, 0.02f, ghost.cz, fire = Models.fire(it)) }
        g.footprint("ghostframe", p.x, p.z, p.kind.size, if (placeFits) GhostOk else GhostBad)
    }
    selected?.let { id ->
        s.buildings.firstOrNull { it.id == id }?.let { g.footprint("selframe", it.x, it.z, it.kind.size, SelectFrame) }
            ?: s.sites.firstOrNull { it.id == id }?.let { g.footprint("selframe", it.x, it.z, it.kind.size, SelectFrame) }
    }
    val troops = Camps.troops(s).take(MAX_WALKERS)
    val fog = Village.open(Village.hearth(s)).takeIf { it < Village.SIZE }?.let { Fog(it, Village.SIZE) }
    return Scene(g.items, troops.mapIndexed { i, t -> Actor(i, Models.unit(t.unit)) }, fog)
}

private const val MAX_WALKERS = 18

/**
 * How tall each building stands, in tiles. docs/ART.md caps every building's highest level at 1.6
 * and each level below it 0.2 lower, so this is that cap less a little. Taps and labels use it.
 */
fun heightOf(kind: Kind, level: Int): Float =
    // From level 4 on, buildings keep the level 3 height and change material (docs/CONTENT.md).
    if (kind == Kind.Hall) hearthFlame(level)
    else 1.5f - 0.2f * (minOf(kind.levels.size, 3) - level.coerceIn(1, kind.levels.size)).coerceAtLeast(0)

/** The Hearth is a low ring, but its flame (godot/fire.gd) stands this tall, and a tap on it counts. */
private fun hearthFlame(level: Int) = minOf(0.75f + 0.4f * (level - 1), 2.2f) * 0.8f

/**
 * The building or site the owner tapped, by id. A tap on a roof lands on the ground behind the
 * building, so this walks back along the view ray: [g] moved t tiles towards the camera on both
 * axes is where the ray stands about t tiles high. The building nearest the camera wins.
 */
fun pickAt(s: GameState, g: Ground): Int? {
    var t = 1.9f
    while (t >= 0f) {
        val x = kotlin.math.floor(g.x + t).toInt()
        val z = kotlin.math.floor(g.z + t).toInt()
        fun inside(bx: Int, bz: Int, size: Int) = x in bx until bx + size && z in bz until bz + size
        s.buildings.firstOrNull { inside(it.x, it.z, it.kind.size) && heightOf(it.kind, it.level) >= t }?.let { return it.id }
        s.sites.firstOrNull { !it.upgrade && inside(it.x, it.z, it.kind.size) && siteHeight(it) >= t }?.let { return it.id }
        t -= 0.25f
    }
    return null
}

/** The wall tile the owner tapped. Walls are low, so the view ray is walked back only a little. */
fun pickWall(s: GameState, g: Ground): Pair<Int, Int>? {
    var t = 0.5f
    while (t >= 0f) {
        val x = kotlin.math.floor(g.x + t).toInt()
        val z = kotlin.math.floor(g.z + t).toInt()
        if (s.walls.any { it.x == x && it.z == z }) return x to z
        t -= 0.25f
    }
    return null
}

private fun siteHeight(c: Construction) = maxOf(heightOf(c.kind, c.level) * rise(c), 0.9f)

/** How far a new building has risen: a fifth at the start, all of it when done. */
private fun rise(c: Construction) = 0.2f + 0.8f * c.progress

private val Timber = 0xFFC8925A.toInt()

/**
 * A building under way. A new one rises out of its footprint inside a timber scaffold; an upgrade
 * keeps the building as it is and only gets the scaffold.
 */
private fun site(g: SceneBuilder, c: Construction) {
    val b = Building(c.id, c.kind, if (c.upgrade) c.level - 1 else c.level, c.x, c.z)
    val key = "site:${c.id}:${c.upgrade}"
    if (!c.upgrade) {
        g.model("$key.model", Models.building(b), b.cx, 0f, b.cz, scaleY = rise(c))
        g.footprint("$key.frame", c.x, c.z, c.kind.size, Timber)
    }
    val size = c.kind.size.toFloat()
    val h = minOf(heightOf(c.kind, b.level), 2.4f) * if (c.upgrade) 1f else 0.85f
    val w = 0.09f
    val inset = 0.12f
    val corners = listOf(inset to inset, size - inset to inset, inset to size - inset, size - inset to size - inset)
    for ((i, corner) in corners.withIndex()) {
        g.box("$key.post$i", w, h, w, c.x + corner.first, h / 2, c.z + corner.second, Timber)
    }
    // Two rails round the top and the middle.
    for ((j, y) in listOf(h * 0.5f, h - w / 2).withIndex()) {
        val span = size - 2 * inset
        val r = w * 0.7f
        g.box("$key.rail$j.n", span, r, r, c.x + size / 2, y, c.z + inset, Timber)
        g.box("$key.rail$j.s", span, r, r, c.x + size / 2, y, c.z + size - inset, Timber)
        g.box("$key.rail$j.w", r, r, span, c.x + inset, y, c.z + size / 2, Timber)
        g.box("$key.rail$j.e", r, r, span, c.x + size - inset, y, c.z + size / 2, Timber)
    }
}

/** "45 s", "12 min", "3 h 20 min". */
fun shortTime(ms: Long): String {
    val sec = (ms + 999) / 1000
    if (sec < 60) return "$sec s"
    val min = (sec + 59) / 60
    if (min < 60) return "$min min"
    val h = min / 60
    val m = min % 60
    return if (m == 0L) "$h h" else "$h h $m min"
}

/** The time left and a progress bar, floating over a building site. */
@Composable
private fun SiteChip(cam: IsoCam, size: IntSize, s: GameState, c: Construction, focusing: Boolean, hidden: Boolean) {
    if (hidden || size.width == 0) return
    val top = minOf(heightOf(c.kind, c.level), 2.6f) + 0.35f
    Column(
        Modifier
            .layout { m, k ->
                val p = m.measure(k.copy(minWidth = 0, minHeight = 0))
                layout(p.width, p.height) {
                    val at = cam.screen(c.x + c.kind.size / 2f, top, c.z + c.kind.size / 2f, size)
                    p.place((at.x - p.width / 2).toInt(), (at.y - p.height).toInt())
                }
            }
            .clip(RoundedCornerShape(8.dp))
            .background(KwColors.GlassDeep)
            .border(1.dp, KwColors.GlassRing, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            shortTime(Actions.timeLeft(s, c, focusing)) + if (focusing) " ×${Village.FOCUS_BUILD_SPEED}" else "",
            style = Kw.type.label.copy(color = if (focusing) KwColors.GoldHi else KwColors.LightCream),
        )
        Spacer(Modifier.height(3.dp))
        Box(Modifier.width(46.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.Black.copy(alpha = 0.5f))) {
            Box(Modifier.fillMaxWidth(c.progress).height(4.dp).background(KwColors.EmberHi))
        }
    }
}

private val GhostOk = 0xFFB8D534.toInt()
private val GhostBad = 0xFFFF7A59.toInt()
private val SelectFrame = 0xFFE8D9B0.toInt()

/**
 * Wall posts at the centres of [posts]' tiles and links to the next post in +x and +z. With [only],
 * just those tiles' posts and links are drawn, the rest of [posts] only joins them.
 */
fun wallPieces(g: SceneBuilder, key: String, posts: Map<Pair<Int, Int>, String>, only: Set<Pair<Int, Int>>? = null) {
    for ((tile, model) in posts) {
        val (x, z) = tile
        val mine = only == null || tile in only
        if (mine) g.model("$key:$x:$z", model, x + 0.5f, 0f, z + 0.5f)
        val east = x + 1 to z
        val south = x to z + 1
        if (east in posts && (mine || east in only.orEmpty())) g.model("$key.x:$x:$z", Models.wallLink(model, alongX = true), x + 1f, 0f, z + 0.5f)
        if (south in posts && (mine || south in only.orEmpty())) g.model("$key.z:$x:$z", Models.wallLink(model, alongX = false), x + 0.5f, 0f, z + 1f)
    }
}

/** Poses troop [i] where [Camps.pose] says, with its walk or idle clip. */
private fun stroll(poses: Poses, p: Camps.Pose, i: Int, t: Float) {
    // Walk clips are made for 1.3 tiles a second; a stroll is slower, so its steps are too.
    poses.add(
        i, p.x.coerceIn(0.3f, Village.SIZE - 0.3f), 0f, p.z.coerceIn(0.3f, Village.SIZE - 0.3f), Math.toDegrees(p.facing.toDouble()).toFloat(),
        clip = if (p.moving) Poses.WALK else Poses.IDLE,
        time = if (p.moving) p.walked / 1.3f + i * 0.37f else t + i * 0.61f,
    )
}
