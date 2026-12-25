package com.allowance.budget.ui

import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.allowance.budget.AppVM
import com.allowance.budget.BuildConfig
import com.allowance.budget.R
import com.allowance.budget.Txt
import com.allowance.budget.daysIn
import com.allowance.budget.dayOf
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.State
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import java.time.LocalDate
import java.util.Locale

val LocalVM = staticCompositionLocalOf<AppVM> { error("No AppVM") }
val LocalTxt = staticCompositionLocalOf<Txt> { error("No Txt") }

@Composable
fun AllowanceApp(vm: AppVM) {
    val ctx = LocalContext.current
    val config = LocalConfiguration.current
    val txt = remember(config) { Txt(ctx) }
    vm.txt = txt
    AllowanceTheme(vm.colors, vm.theme) {
        val glass = vm.style == "glass"
        val nav = rememberBackdrop()
        val sheet = rememberBackdrop()
        val top = rememberBackdrop()
        // Cards sit on the still colour field, so a see-through tint looks the same as blurring it and costs
        // nothing; only things with moving content behind them sample a backdrop.
        val layers = if (glass) Layers(null, nav, sheet, top) else Layers(null, null, null, null)
        CompositionLocalProvider(
            LocalVM provides vm, LocalTxt provides txt, LocalGlass provides glass, LocalLayers provides layers,
        ) { Root(vm, layers) }
    }
}

@Composable
private fun Root(vm: AppVM, L: Layers) {
    // Each level is a backdrop source holding everything below it; glass on a level samples the one beneath.
    // The upper levels only record while something is shown on them: recording costs a little every frame.
    val sheetLevel = vm.sheet != null || vm.panelOpen || vm.langPicker
    val topLevel = vm.toast != null
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().backdropSource(L.top.takeIf { topLevel })) {
            Box(Modifier.fillMaxSize().backdropSource(L.sheet.takeIf { sheetLevel })) {
                Box(Modifier.fillMaxSize().backdropSource(L.nav)) {
                    Background(Modifier.fillMaxSize())
                    CompositionLocalProvider(LocalCardBackdrop provides null) {
                        val o = vm.ob
                        if (o != null) Onboarding(vm, o) else MainScreens(vm)
                    }
                }
                if (vm.ob == null) NavBar(vm, L.nav, Modifier.align(Alignment.BottomCenter))
            }
            CompositionLocalProvider(LocalCardBackdrop provides null) {
                NotePanel(vm, L.sheet)
                SheetHost(vm, L.sheet)
                LangDialog(vm, L.sheet)
            }
        }
        CompositionLocalProvider(LocalCardBackdrop provides null) {
            ToastHost(vm, L.top, Modifier.align(Alignment.BottomCenter))
        }
    }
    // Back: the topmost thing closes first (later handlers win).
    BackHandler(enabled = vm.ob == null && vm.tab != "today") { vm.go("today") }
    BackHandler(enabled = (vm.ob?.i ?: 0) > 0) { vm.obBack() }
    BackHandler(enabled = vm.sheet != null) { vm.sheet = null }
    BackHandler(enabled = vm.panelOpen) { vm.panelOpen = false }
    BackHandler(enabled = vm.langPicker) { vm.langPicker = false }
}

/** Plain surface in Material and in the full black theme; a soft field of colour for the glass to bend in Liquid Glass. */
@Composable
private fun Background(modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val st = LocalStateColors.current
    val glass = LocalGlass.current
    val dark = LocalDark.current
    val black = LocalBlack.current
    Box(
        modifier.background(cs.surface).then(
            if (!glass || black) Modifier else Modifier.drawBehind {
                val w = size.width
                val h = size.height
                fun blob(c: Color, x: Float, y: Float, r: Float) {
                    val center = Offset(x * w, y * h)
                    drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), center, r * w), r * w, center)
                }
                val a = if (dark) 0.45f else 0.8f // faint enough that cards and controls stand out from it
                blob(cs.primary.copy(alpha = 0.55f * a), 0.1f, 0.08f, 0.8f)
                blob(st.safe.fill.copy(alpha = 0.5f * a), 0.98f, 0.3f, 0.75f)
                blob(st.danger.fill.copy(alpha = 0.4f * a), 0.12f, 0.64f, 0.85f)
                blob(cs.tertiary.copy(alpha = 0.35f * a), 0.92f, 0.92f, 0.8f)
            },
        ),
    )
}

// ---------- main screens ----------

@Composable
private fun MainScreens(vm: AppVM) {
    AnimatedContent(
        targetState = vm.tab,
        transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(420)) { it / 30 }) togetherWith fadeOut(tween(120)) },
        label = "tab",
    ) { t ->
        when (t) {
            "recurring" -> RecurringScreen(vm)
            "history" -> HistoryScreen(vm)
            "setup" -> SetupScreen(vm)
            else -> TodayScreen(vm)
        }
    }
}

/** A tab's scrolling column, with the header on top and room for the tab bar below. */
@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 116.dp
    Column(
        // imePadding: with the phone keyboard up, the focused field can still scroll into view.
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header()
        content()
    }
}

@Composable
private fun Header() {
    val vm = LocalVM.current
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val today = LocalDate.parse(vm.today)
    Row(Modifier.fillMaxWidth().padding(start = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            buildAnnotatedString { append("Allowance"); withStyle(SpanStyle(color = cs.primary)) { append(".") } },
            fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp, modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Muted("${t.weekday(today)}, ${today.dayOfMonth} ${t.month(today.monthValue).take(3)}", align = TextAlign.End)
            Muted(t.s(R.string.when_day, "d" to dayOf(vm.today), "n" to daysIn(vm.today.take(7))), align = TextAlign.End)
        }
        Spacer(Modifier.width(10.dp))
        Bell(vm)
    }
}

@Composable
private fun Bell(vm: AppVM) {
    val cs = MaterialTheme.colorScheme
    val n = vm.unseenCount()
    val swing = remember { Animatable(0f) }
    var last by remember { mutableIntStateOf(0) }
    LaunchedEffect(n) {
        if (n > last) swing.animateTo(0f, keyframes { durationMillis = 900; 14f at 135; -12f at 270; 8f at 405; -5f at 540; 2f at 675 })
        last = n
    }
    Box {
        GlassBox(
            LocalCardBackdrop.current, 14.dp, cardTint(), solid = cs.surfaceContainerHigh,
            modifier = Modifier.size(44.dp).clickable { if (vm.panelOpen) vm.panelOpen = false else vm.openPanel() },
        ) {
            Icon(AppIcons.Bell, LocalTxt.current.s(R.string.bell), Modifier.align(Alignment.Center).size(21.dp).graphicsLayer { rotationZ = swing.value }, tint = cs.onSurface)
        }
        if (n > 0) {
            Text(
                if (n > 9) "9+" else "$n", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).clip(CircleShape)
                    .background(LocalStateColors.current.debt.ink).border(2.dp, cs.surface, CircleShape)
                    .widthIn(min = 20.dp).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

// ---------- tab bar ----------

private val TABS = listOf("today", "recurring", "add", "history", "setup")

@Composable
private fun NavBar(vm: AppVM, backdrop: Backdrop?, modifier: Modifier) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val label = mapOf("today" to R.string.nav_today, "recurring" to R.string.nav_recurring, "history" to R.string.nav_history, "setup" to R.string.nav_setup)
    // How many times each tab was picked: each bump plays that tab icon's little animation.
    val plays = remember { mutableStateMapOf<String, Int>() }
    fun pick(k: String) { plays[k] = (plays[k] ?: 0) + 1; vm.go(k) }
    val add = { vm.sheet = com.allowance.budget.Sheet.Add(if (vm.tab == "history") vm.openDay else null, "spend") }
    if (!LocalGlass.current) {
        // Material 3: a navigation bar with the add button as a floating action button above it.
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            FloatingActionButton(onClick = add, modifier = Modifier.padding(end = 16.dp, bottom = 16.dp), containerColor = cs.primaryContainer) {
                Icon(AppIcons.Plus, t.s(R.string.add_aria), tint = cs.onPrimaryContainer)
            }
            NavigationBar {
                TABS.filter { it != "add" }.forEach { k ->
                    NavigationBarItem(
                        selected = vm.tab == k, onClick = { pick(k) },
                        icon = { TabIcon(k, plays[k] ?: 0, LocalContentColor.current, Modifier.size(24.dp)) }, label = { Text(t.s(label[k]!!)) },
                    )
                }
            }
        }
        return
    }
    // Liquid Glass: a floating capsule with a droplet that slides to the current tab. Held, or on its way to
    // a tapped tab, the droplet is a clear lens lying on the bar, with the tabs under it in the accent colour.
    val moves = TABS.associateWith { rememberTabPlay(it, plays[it] ?: 0) } // shared by the bar and the lens
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp)) {
        val bar = rememberBackdrop() // the bar's glass alone, without the tabs
        val lit = rememberBackdrop() // the tabs in the accent colour, only seen through the lens
        BoxWithConstraints(Modifier.fillMaxWidth().height(70.dp)) {
                val cw: Dp = (maxWidth - 12.dp) / 5
                val cwPx = with(LocalDensity.current) { cw.toPx() }
                val idx = TABS.indexOf(vm.tab).coerceAtLeast(0)
                val haptic = LocalHapticFeedback.current
                val scope = rememberCoroutineScope()
                // The droplet's left edge in px: it follows the finger while held, and springs onto a tab otherwise.
                val x = remember { Animatable(idx * cwPx) }
                val lift = remember { Animatable(1f) }
                val squish = remember { Animatable(1f) }
                var dragging by remember { mutableStateOf(false) }
                var hover by remember { mutableIntStateOf(idx) }
                val settle = spring<Float>(dampingRatio = 0.62f, stiffness = 340f)
                val rise = spring<Float>(dampingRatio = 0.5f, stiffness = 500f)
                val land = spring<Float>(dampingRatio = 0.5f, stiffness = 400f)
                var lastIdx by remember { mutableIntStateOf(idx) }
                LaunchedEffect(idx, cwPx) {
                    if (dragging) return@LaunchedEffect
                    val to = idx * cwPx
                    // After a drag the droplet is already there; otherwise it travels as the lens and lands.
                    val travels = idx != lastIdx && abs(x.value - to) > cwPx / 2
                    lastIdx = idx
                    scope.launch { lift.animateTo(if (travels) 1.18f else 1f, if (travels) rise else land) }
                    var landed = !travels
                    x.animateTo(to, settle) {
                        if (!landed && !dragging && abs(value - to) < cwPx * 0.1f) {
                            landed = true
                            scope.launch { lift.animateTo(1f, land) }
                        }
                    }
                }
                LaunchedEffect(idx) { squish.snapTo(1.16f); squish.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
                fun slotAt(px: Float) = (px / cwPx).toInt().coerceIn(0, TABS.size - 1)
                // Droplet centred under the finger, with a rubber band past either end.
                fun leftFor(px: Float): Float {
                    val l = px - cwPx / 2
                    val max = cwPx * (TABS.size - 1)
                    return when {
                        l < 0 -> l * 0.25f
                        l > max -> max + (l - max) * 0.25f
                        else -> l
                    }
                }
                // Hold the current tab (or slide it sideways) to pick the droplet up, slide it over the tab you
                // want, and let go: the app switches to the tab under your finger. A quick tap is still a tap.
                val drag = Modifier.pointerInput(idx, cwPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (slotAt(down.position.x) != idx) return@awaitEachGesture
                        val slop = viewConfiguration.touchSlop
                        val tapped = withTimeoutOrNull(170L) {
                            var up = false
                            while (!up) {
                                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                                if (c == null || !c.pressed) up = true
                                else if (abs(c.position.x - down.position.x) > slop) break
                            }
                            up
                        }
                        if (tapped == true) {
                            // A tap on the current tab: the lens lifts and settles where it is.
                            scope.launch { lift.animateTo(1.18f, rise); lift.animateTo(1f, land) }
                            return@awaitEachGesture
                        }
                        dragging = true
                        hover = idx
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch { lift.animateTo(1.18f, rise) }
                        var lastX = down.position.x
                        while (true) {
                            val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            c.consume() // the tabs underneath don't see this as a tap
                            lastX = c.position.x
                            if (!c.pressed) break
                            scope.launch { x.snapTo(leftFor(lastX)) }
                            val h = slotAt(lastX)
                            if (h != hover) {
                                hover = h
                                if (TABS[h] != "add") haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        // Let go over the + button and the droplet goes back where it was.
                        val target = slotAt(lastX).let { if (TABS[it] == "add") idx else it }
                        dragging = false
                        scope.launch { lift.animateTo(1f, land) }
                        scope.launch { x.animateTo(target * cwPx, settle) }
                        if (target != idx) pick(TABS[target])
                    }
                }
                val up = ((lift.value - 1f) / 0.18f).coerceIn(0f, 1f) // 0 resting, 1 held
                val cover = (up * 2.5f).coerceAtMost(1f) // the lens is solid early on, so the tabs don't show double
                // The tab lights up once the droplet is over it.
                val near by remember(idx, cwPx) { derivedStateOf { abs(x.value - idx * cwPx) < cwPx / 2 } }
                GlassBox(
                    backdrop, 34.dp, cs.surfaceContainerHigh.copy(alpha = 0.6f), modifier = Modifier.fillMaxSize().backdropSource(bar),
                    blur = 4.dp, refraction = 20.dp,
                ) {}
                Box(Modifier.fillMaxSize().padding(6.dp).then(drag)) {
                    Box(
                        Modifier.offset { IntOffset(x.value.roundToInt(), 0) }.width(cw).fillMaxHeight()
                            .graphicsLayer {
                                scaleX = squish.value * lift.value
                                scaleY = (2f - squish.value) * (1f + (lift.value - 1f) * 0.45f)
                            }
                            .graphicsLayer { alpha = 1f - cover } // the lens below takes over while held
                            .clip(RoundedCornerShape(28.dp))
                            .background(cs.primaryContainer.copy(alpha = 0.72f - 0.22f * up))
                            .border(
                                (1f + up).dp,
                                Brush.linearGradient(listOf(Color.White.copy(alpha = if (LocalDark.current) 0.3f + 0.3f * up else 0.8f + 0.2f * up), Color.White.copy(alpha = 0.06f + 0.14f * up))),
                                RoundedCornerShape(28.dp),
                            ),
                    )
                    // Once the lens covers it, the current tab goes plain: only the lens shows the accent.
                    NavTabs(vm.tab.takeIf { near && cover < 0.5f }, false, moves, { t.s(label[it]!!) }, add, ::pick)
                }
                if (up > 0.01f) {
                    Box(Modifier.fillMaxSize().clearAndSetSemantics {}.backdropSource(lit, show = false).padding(6.dp)) {
                        NavTabs(null, true, moves, { t.s(label[it]!!) }, null, null)
                    }
                    // The lens: a little wider than a tab and a little taller than the bar, centred on the droplet.
                    // It is taller than the space it's in, and requiredSize centres it there by itself: with size()
                    // it would be cut to the bar's height, and an offset for the full height would push it up.
                    val lw = cw * (1f + 0.28f * up)
                    val lwPx = with(LocalDensity.current) { lw.toPx() }
                    val pad = with(LocalDensity.current) { 6.dp.toPx() }
                    Box(
                        Modifier
                            .offset { IntOffset((pad + x.value + cwPx / 2f - lwPx / 2f).roundToInt(), 0) }
                            .requiredSize(lw, 70.dp + 6.dp * up)
                            .graphicsLayer { alpha = cover }
                            .magnifier(listOf(backdrop, bar, lit), zoom = 1f + 0.1f * up, dark = LocalDark.current),
                    )
                }
        }
    }
}

/**
 * The row of tabs. [current] is highlighted; [lit] draws every tab in the accent colour, for the lens.
 * Without [add] and [pick] it is only a picture.
 */
@Composable
private fun NavTabs(current: String?, lit: Boolean, moves: Map<String, State<Float>>, label: (String) -> String, add: (() -> Unit)?, pick: ((String) -> Unit)?) {
    val cs = MaterialTheme.colorScheme
    val accent = LocalAccentInk.current
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        TABS.forEach { k ->
            if (k == "add") {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(cs.primary.copy(alpha = 0.9f))
                            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.1f))), CircleShape)
                            .then(if (add != null) Modifier.clickable(onClick = add) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { Icon(AppIcons.Plus, LocalTxt.current.s(R.string.add_aria), tint = cs.onPrimary, modifier = Modifier.size(26.dp)) }
                }
            } else {
                val on = lit || k == current
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(26.dp)).then(if (pick != null) Modifier.clickable { pick(k) } else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    TabIcon(k, moves.getValue(k), if (on) accent else cs.onSurfaceVariant)
                    Text(
                        label(k), fontSize = 11.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (lit) accent else if (on) cs.onSurface else cs.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
        }
    }
}

// ---------- overlays ----------

private val noRipple = MutableInteractionSource()
/** The strip with the line on top of a sheet. */
private val HANDLE = 32.dp

@Composable
private fun Scrim(visible: Boolean, alpha: Float, onTap: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = alpha)).clickable(noRipple, null, onClick = onTap))
    }
}

@Composable
private fun SheetHost(vm: AppVM, backdrop: Backdrop?) {
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val s = vm.sheet
    var last by remember { mutableStateOf(s) }
    if (s != null) last = s
    val maxH = LocalConfiguration.current.screenHeightDp.dp * 0.92f
    Box(Modifier.fillMaxSize()) {
        Scrim(s != null, if (glass) 0.22f else 0.45f) { vm.sheet = null }
        AnimatedVisibility(
            s != null, modifier = Modifier.align(Alignment.BottomCenter).imePadding(),
            enter = slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it / 4 } + fadeOut(tween(200)),
        ) {
            // How far the sheet is pulled down by its handle. It never goes above where it opens; pulled far
            // enough or flicked down, it closes like Cancel does, and otherwise it springs back.
            var pull by remember { mutableFloatStateOf(0f) }
            var settling by remember { mutableStateOf<Job?>(null) }
            LaunchedEffect(s) { if (s != null) { settling?.cancel(); pull = 0f } }
            val scope = rememberCoroutineScope()
            var height by remember { mutableIntStateOf(0) }
            fun release(v: Float, far: Float, flick: Float) {
                val close = v > flick || (pull > far && v > -flick)
                if (close) vm.sheet = null
                settling = scope.launch {
                    if (close) animate(pull, height.toFloat(), animationSpec = tween(220)) { y, _ -> pull = y }
                    else animate(pull, 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { y, _ -> pull = y }
                }
            }
            // Listens on a box that stays put: measured on the moving sheet itself, the finger would seem to
            // travel only half as far. The whole strip around the line can be pulled, not just the line.
            val handle = Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.position.y - pull > HANDLE.toPx()) return@awaitEachGesture
                    settling?.cancel()
                    val speed = VelocityTracker()
                    speed.addPosition(down.uptimeMillis, down.position)
                    fun move(c: PointerInputChange, by: Float) {
                        speed.addPosition(c.uptimeMillis, c.position)
                        pull = (pull + by).coerceAtLeast(0f)
                        c.consume()
                    }
                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { c, over -> move(c, over) }
                    if (start != null) verticalDrag(start.id) { move(it, it.positionChange().y) }
                    release(if (start == null) 0f else speed.calculateVelocity().y, min(120.dp.toPx(), height * 0.3f), 400.dp.toPx())
                }
            }
            Box(handle) {
                GlassBox(
                    backdrop, 28.dp, cs.surfaceContainerLow.copy(alpha = 0.86f), solid = cs.surfaceContainerLow,
                    modifier = Modifier.offset { IntOffset(0, pull.roundToInt()) }.onSizeChanged { height = it.height }.fillMaxWidth().heightIn(max = maxH).clickable(noRipple, null) {}, blur = 22.dp, refraction = 14.dp,
                ) {
                    Column {
                        Box(Modifier.fillMaxWidth().height(HANDLE), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(40.dp, 4.dp).clip(CircleShape).background(controlLine()))
                        }
                        Column(
                            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).navigationBarsPadding()
                                .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) { last?.let { SheetContent(vm, it) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToastHost(vm: AppVM, backdrop: Backdrop?, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val msg = vm.toast
    var last by remember { mutableStateOf(msg) }
    if (msg != null) last = msg
    LaunchedEffect(msg?.id) {
        if (msg != null) {
            delay(if (msg.action != null) 5000 else 1800)
            if (vm.toast?.id == msg.id) vm.toast = null
        }
    }
    val lift = if (vm.ob != null) 24.dp else 100.dp
    AnimatedVisibility(
        msg != null, modifier = modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = lift),
        enter = fadeIn() + slideInVertically { it / 2 } + scaleIn(initialScale = 0.96f), exit = fadeOut() + scaleOut(targetScale = 0.96f),
    ) {
        val m = last ?: return@AnimatedVisibility
        GlassBox(
            backdrop, 16.dp, cs.surfaceContainerLow.copy(alpha = 0.78f), solid = cs.inverseSurface,
            modifier = Modifier.widthIn(max = 460.dp), blur = 12.dp,
        ) {
            Row(Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m.text, color = if (glass) cs.onSurface else cs.inverseOnSurface, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp))
                if (m.action != null && m.actionLabel != null) {
                    TextButton(onClick = { m.action.invoke(); vm.toast = null }) {
                        Text(m.actionLabel, fontWeight = FontWeight.Bold, color = if (glass) LocalAccentInk.current else cs.inversePrimary)
                    }
                } else Spacer(Modifier.width(10.dp))
            }
        }
    }
}

@Composable
private fun NotePanel(vm: AppVM, backdrop: Backdrop?) {
    val cs = MaterialTheme.colorScheme
    val t = LocalTxt.current
    val st = LocalStateColors.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    Box(Modifier.fillMaxSize()) {
        if (vm.panelOpen) Box(Modifier.fillMaxSize().clickable(noRipple, null) { vm.panelOpen = false })
        AnimatedVisibility(
            vm.panelOpen, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 62.dp, end = 16.dp, start = 16.dp),
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)),
        ) {
            val notes = remember(vm.state, vm.today) { vm.notes() }
            GlassBox(
                backdrop, 20.dp, cs.surfaceContainerLow.copy(alpha = 0.88f), solid = cs.surfaceContainerHigh,
                modifier = Modifier.widthIn(max = 360.dp).heightIn(max = 520.dp).clickable(noRipple, null) {}, blur = 20.dp,
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(6.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.s(R.string.bell), fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.panelOpen = false }) { Icon(AppIcons.Close, t.s(R.string.np_close), Modifier.size(18.dp), tint = cs.onSurfaceVariant) }
                    }
                    if (notes.isEmpty()) Muted(t.s(R.string.np_empty), Modifier.fillMaxWidth().padding(22.dp), size = 14, align = TextAlign.Center)
                    notes.forEach { n ->
                        Row(Modifier.fillMaxWidth().padding(10.dp)) {
                            val dot = when (n.kind) { "debt" -> st.debt.fill; "danger" -> st.danger.fill; else -> cs.primary }
                            Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(dot))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(n.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Muted(n.body)
                                n.action?.let { a ->
                                    Gap(8.dp)
                                    GhostButton(a.label, small = true) {
                                        vm.panelOpen = false
                                        when (a.act) {
                                            "go-setup" -> vm.go("setup")
                                            "copy-backup" -> {
                                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(vm.backupText()))
                                                vm.markBackedUp(); vm.showToast(t.s(R.string.toast_copied))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The language picker: centred, with a check on the current choice and a Cancel pill. */
@Composable
private fun LangDialog(vm: AppVM, backdrop: Backdrop?) {
    val cs = MaterialTheme.colorScheme
    val t = LocalTxt.current
    Box(Modifier.fillMaxSize()) {
        Scrim(vm.langPicker, if (LocalGlass.current) 0.25f else 0.45f) { vm.langPicker = false }
        AnimatedVisibility(
            vm.langPicker, modifier = Modifier.align(Alignment.Center).padding(24.dp),
            enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.7f), initialScale = 0.9f), exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f),
        ) {
            val current = currentLang()
            GlassBox(
                backdrop, 30.dp, cs.surfaceContainerHigh.copy(alpha = 0.88f), solid = cs.surfaceContainerHigh,
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().clickable(noRipple, null) {}, blur = 22.dp,
            ) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 18.dp)) {
                    Text(t.s(R.string.ap_lang), fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Gap(12.dp)
                    LANG_OPTIONS.forEach { tag ->
                        val on = sameLang(tag, current)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {
                                vm.langPicker = false
                                changeLang(tag)
                            }.padding(horizontal = 8.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                                if (on) Icon(AppIcons.Check, null, Modifier.size(24.dp), tint = cs.onSurface)
                            }
                            Column {
                                Text(if (tag == null) t.s(R.string.ap_system) else langName(tag), fontSize = 16.5.sp)
                                if (tag == null) Muted(langName(phoneLang()))
                            }
                        }
                    }
                    Gap(14.dp)
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(99.dp)).background(controlFill()).border(1.dp, controlLine(), RoundedCornerShape(99.dp))
                            .clickable { vm.langPicker = false }.padding(15.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(t.s(R.string.cancel), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
                }
            }
        }
    }
}

/** The languages to choose from; null follows the phone. */
val LANG_OPTIONS = listOf<String?>(null) + BuildConfig.LOCALES.toList()
/** The phone's own language, whatever the app is set to. */
fun phoneLang(): String = android.content.res.Resources.getSystem().configuration.locales[0].toLanguageTag()
fun currentLang(): String? = AppCompatDelegate.getApplicationLocales().toLanguageTags().split(",").firstOrNull()?.takeIf { it.isNotBlank() }
fun changeLang(tag: String?) =
    AppCompatDelegate.setApplicationLocales(if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))

private fun normLang(tag: String) = Locale.forLanguageTag(tag).language.let { if (it == "in") "id" else it }
fun sameLang(a: String?, b: String?) = if (a == null || b == null) a == b else normLang(a) == normLang(b)

fun langName(tag: String): String {
    val l = Locale.forLanguageTag(if (tag == "in") "id" else tag)
    return l.getDisplayName(l).replaceFirstChar { it.titlecase(l) }
}

@Composable
fun SectionDivider() = HorizontalDivider(color = dividerLine())
