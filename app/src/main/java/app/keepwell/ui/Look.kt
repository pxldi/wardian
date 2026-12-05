package app.keepwell.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import app.keepwell.audio.Audio
import app.keepwell.audio.Sfx
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.keepwell.core.GameState
import app.keepwell.core.Kind
import app.keepwell.core.Res
import app.keepwell.core.Stock
import app.keepwell.core.Troop
import app.keepwell.core.Village
import app.keepwell.ui.kit.coachTarget
import app.keepwell.ui.kit.Amount
import app.keepwell.ui.kit.Corners
import app.keepwell.ui.kit.CssRadial
import app.keepwell.ui.kit.FramedPanel
import app.keepwell.ui.kit.Kw
import app.keepwell.ui.kit.KwBrush
import app.keepwell.ui.kit.KwColors
import app.keepwell.ui.kit.PanelStyle
import app.keepwell.ui.kit.KwFill
import app.keepwell.ui.kit.KwIcon
import app.keepwell.ui.kit.KwIconImage
import app.keepwell.ui.kit.KwTextShadow
import app.keepwell.ui.kit.ParchmentSheet
import app.keepwell.ui.kit.Ring
import app.keepwell.ui.kit.StorageBar
import app.keepwell.ui.kit.kwFrame
import app.keepwell.ui.kit.rowCard
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

// Icons. Things in the world use the kit's 3D renders; the kit has no building or troop
// portraits yet, so those borrow the nearest world icon until it does.

val Res.icon: KwIcon
    get() = when (this) {
        Res.Food -> KwIcon.Food
        Res.Timber -> KwIcon.Timber
        Res.Iron -> KwIcon.Iron
        Res.Embers -> KwIcon.Embers
    }

/** The storage bar fill. */
val Res.fill: KwFill
    get() = when (this) {
        Res.Food -> KwFill.Food
        Res.Timber -> KwFill.Timber
        Res.Iron -> KwFill.Iron
        Res.Embers -> KwFill.Embers
    }

val Kind.icon: KwIcon
    get() = when (this) {
        Kind.Hall -> KwIcon.Flame
        Kind.House -> KwIcon.Builder
        Kind.Camp -> KwIcon.Army
        Kind.Farm -> KwIcon.Food
        Kind.Lumber -> KwIcon.Timber
        Kind.Barracks -> KwIcon.Yard
        Kind.Tower -> KwIcon.Defend
        // The kit has no mortar icon yet; it shares the tower's, as both shoot raiders.
        Kind.Mortar -> KwIcon.Defend
        Kind.Forge -> KwIcon.Work
        Kind.Watermill -> KwIcon.Menhir
        Kind.BellTower -> KwIcon.Belltower
        Kind.TrainingYard -> KwIcon.Yard
        Kind.Scriptorium -> KwIcon.Scriptorium
        Kind.StandingStone -> KwIcon.Menhir
    }

@Suppress("UnusedReceiverParameter")
// The kit has a portrait for the wisp only; the others share the army helmet until theirs are drawn.
val Troop.icon: KwIcon get() = if (this == Troop.Wisp) KwIcon.Wisp else KwIcon.Army

fun compact(n: Int): String = when {
    n >= 10_000 -> "${n / 1000}k"
    n >= 1_000 -> "%.1fk".format(n / 1000f)
    else -> "$n"
}

fun String.capitalised() = replaceFirstChar { it.uppercase() }

// Storage bars.

/**
 * How full a storage bar looks. The game has no storage cap, so a bar is full when the store
 * covers the dearest next build: the next level of every building and every building still open.
 * This is display only and changes no rule.
 */
fun storeFraction(s: GameState, r: Res): Float {
    val next = buildList {
        for (b in s.buildings) if (b.level < b.kind.levels.size) add(b.kind.levels[b.level].cost[r])
        for (k in Kind.entries) if (Village.count(s, k) < Village.maxCount(s, k)) add(k.levels[0].cost[r])
    }
    val dearest = next.maxOrNull() ?: 0
    return if (dearest <= 0) 1f else (s.store[r].toFloat() / dearest).coerceIn(0.04f, 1f)
}

/** The storage bars in the HUD's top right, for the resources this screen spends. */
@Composable
fun StoreBars(s: GameState, keys: List<Res>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
        for (r in keys) {
            val shown by animateIntAsState(s.store[r], tween(700), label = r.name)
            StorageBar(
                r.icon, compact(shown), storeFraction(s, r), r.fill,
                Modifier.coachTarget("bar:${r.name}").clearAndSetSemantics { contentDescription = "${s.store[r]} ${r.label}" },
            )
        }
    }
}

/** Mist over the top and bottom of a full-bleed scene, so the HUD reads on bright grass and cloud. */
@Composable
fun Mist(top: Dp = 190.dp, bottom: Dp = 260.dp) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(top).background(Brush.verticalGradient(0f to Color(0xBF140E14), 0.65f to Color(0x401E1822), 1f to Color.Transparent)))
        if (bottom > 0.dp) Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottom)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99140E12)))),
        )
    }
}

// Costs and amounts.

/** A cost as icons and numbers. Amounts the store cannot cover show in red. */
@Composable
fun CostRow(cost: Stock, store: Stock?, modifier: Modifier = Modifier, iconSize: Dp = 18.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for ((r, n) in cost.parts) Amount(r.icon, "$n", short = store != null && store[r] < n, iconSize = iconSize)
    }
}

/** Body text on parchment. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = KwColors.InkMuted, small: Boolean = false) {
    BasicText(text, modifier, style = (if (small) Kw.type.bodySmall else Kw.type.body).copy(color = color))
}

/** Body text on the dark village, with the drop that keeps it readable over cloud. */
@Composable
fun LightNote(text: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier, style = Kw.type.body.copy(color = KwColors.LightCream, shadow = KwTextShadow.OnDark))
}

/** A thing in a brass medal, as rows lead with in the mockups. */
@Composable
fun Medal(icon: KwIcon, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).kwFrame(Corners.Circle, KwBrush.disc(KwColors.BrassHi, KwColors.Brass, KwColors.BrassLo), rings = listOf(Ring(1.5.dp, KwColors.BronzeMid))),
        contentAlignment = Alignment.Center,
    ) { KwIconImage(icon, size * 0.7f) }
}

/** A square tile with a thing and a count badge, as the army and troops-spent rows show. */
@Composable
fun UnitTile(icon: KwIcon, count: Int, modifier: Modifier = Modifier, size: Dp = 52.dp, dark: Boolean = true) {
    Box(modifier.size(size + 5.dp)) {
        Box(
            Modifier.size(size).kwFrame(Corners(11.dp), CssRadial(0.5f, 0.35f, false, listOf(0f to KwColors.SelectedHi, 1f to Color(0xFFE8CF9C))), rings = listOf(Ring(1.dp, KwColors.RowLine))),
            contentAlignment = Alignment.Center,
        ) { KwIconImage(icon, size * 0.8f) }
        Box(
            Modifier.align(Alignment.BottomEnd)
                .kwFrame(Corners(11.dp), if (dark) KwBrush.vertical(KwColors.WoodHi, KwColors.Wood) else KwBrush.vertical(KwColors.BannerHi, KwColors.BannerLo), rings = listOf(Ring(1.5.dp, KwColors.BronzeHi)))
                .padding(horizontal = 6.dp, vertical = 1.dp),
        ) { BasicText("$count", style = Kw.type.number.copy(fontSize = Kw.type.number.fontSize * 0.93f, color = Color.White)) }
    }
}

/**
 * A row card that answers a tap and, optionally, a long press. The kit's rows take a plain click,
 * so this keeps the editor's long press and the accessibility labels.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TapRow(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    clickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    faded: Boolean = false,
    live: Boolean = false,
    vertical: Dp = 8.dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (faded) Modifier.kwFrame(Corners(12.dp), KwBrush.vertical(Color(0x66FFFAEC), Color(0x66FFFAEC))) else Modifier.rowCard(live = live))
            .then(
                if (onClick != null || onLongClick != null) Modifier.combinedClickable(
                    role = Role.Button, onClickLabel = clickLabel, onClick = onClick ?: {},
                    onLongClickLabel = longClickLabel, onLongClick = onLongClick,
                ) else Modifier,
            )
            .padding(horizontal = 10.dp, vertical = vertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** A short blocking reason or warning on parchment. */
@Composable
fun Warning(text: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier, style = Kw.type.bodySmall.copy(color = KwColors.Short))
}

/**
 * A parchment sheet over everything, drawn in the app's own tree. Back, a tap on the dim layer,
 * the close button or a drag down past 120dp closes it. The body scrolls; the foot stays put.
 */
@Composable
fun Sheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    leading: (@Composable () -> Unit)? = null,
    closable: Boolean = true,
    bottomBar: (@Composable () -> Unit)? = null,
    maxHeight: Float = 1f,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    // A sheet rustles open and shut; the first composition is silent, since every sheet starts closed.
    val shown = remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible != shown.value) Audio.play(if (visible) Sfx.SheetOpen else Sfx.SheetClose)
        shown.value = visible
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(250)), exit = fadeOut(tween(200))) {
            Box(
                Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color(0x33000000), 1f to Color(0x990A0604)))
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = "Close", onClick = onDismiss),
            )
        }
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 500f)) { it },
            exit = slideOutVertically(tween(220)) { it },
        ) {
            SheetBody(onDismiss, title, leading, closable, bottomBar, maxHeight, content)
        }
    }
}

/** The sheet itself, without the animation, so screenshot tests can draw it in place. */
@Composable
fun SheetBody(
    onDismiss: () -> Unit,
    title: String,
    leading: (@Composable () -> Unit)? = null,
    closable: Boolean = true,
    bottomBar: (@Composable () -> Unit)? = null,
    /** The most of the screen's height the sheet may take, so a long list leaves the HUD above it in view. */
    maxHeight: Float = 1f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val drag = remember { Animatable(0f) }
    val closeAt = with(LocalDensity.current) { 120.dp.toPx() }
    val scope = rememberCoroutineScope()
    ParchmentSheet(
        title,
        Modifier
            .layout { m, c ->
                val p = m.measure(if (c.hasBoundedHeight) c.copy(maxHeight = (c.maxHeight * maxHeight).roundToInt()) else c)
                layout(p.width, p.height) { p.place(0, 0) }
            }
            .statusBarsPadding().padding(top = 24.dp).fillMaxWidth().wrapContentHeight()
            .offset { IntOffset(0, drag.value.roundToInt()) }
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } },
                onDragStopped = { if (drag.value > closeAt) onDismiss() else drag.animateTo(0f, spring(dampingRatio = 0.7f)) },
            )
            // The sheet takes its own touches, so they never reach the dim layer behind it.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
            .imePadding(),
        onClose = if (closable) onDismiss else null,
        leading = leading,
        bottomBar = bottomBar?.let { bar ->
            {
                Column(Modifier.background(KwBrush.vertical(KwColors.WoodBarHi, KwColors.WoodBarLo))) {
                    bar()
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            content()
            if (bottomBar == null) Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** A passing message, on dark wood so it reads over grass and cloud. */
@Composable
fun Message(text: String, modifier: Modifier = Modifier) {
    FramedPanel(modifier.padding(horizontal = 16.dp).fillMaxWidth(), style = PanelStyle.Wood, contentPadding = 14.dp) {
        BasicText(text, style = Kw.type.body.copy(color = KwColors.LightCream))
    }
}
