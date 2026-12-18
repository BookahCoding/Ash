package com.bookah.ash.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bookah.ash.data.Smoke
import com.bookah.ash.data.Plan
import com.bookah.ash.data.PlanMath
import com.bookah.ash.data.Tips
import com.bookah.ash.data.PurchaseMath
import com.bookah.ash.data.SmokeMath
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RANGES = listOf(7, 14, 30)

/** Current time that ticks while the screen is visible and jumps forward on return. */
@Composable
fun rememberTickingNow(intervalMs: Long): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, intervalMs) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = System.currentTimeMillis()
                val wait = if (intervalMs == 1000L) 1000 - (now % 1000) else intervalMs
                delay(wait)
            }
        }
    }
    return now
}

@Composable
fun AshScreen(vm: AshViewModel = viewModel()) {
    val smokes by vm.smokes.collectAsStateWithLifecycle()
    val purchases by vm.purchases.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val justAdded by vm.justAdded.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val context = LocalContext.current
    val nowMs = rememberTickingNow(30_000)
    val today = SmokeMath.localDate(nowMs, zone)

    var range by rememberSaveable { mutableStateOf(14) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var clearOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    val pager = rememberPagerState(pageCount = { Tab.entries.size })
    val scope = rememberCoroutineScope()
    val tab = Tab.entries[pager.currentPage]
    val update by vm.update.collectAsStateWithLifecycle()
    var months by rememberSaveable { mutableStateOf(6) }
    var sheet by remember { mutableStateOf<SheetTarget?>(null) }
    val askReason by vm.askReason.collectAsStateWithLifecycle()
    // Smoke whose "What's going on?" sheet is open; [reasonJustLogged] means it opened right after logging.
    var reasonFor by remember { mutableStateOf<String?>(null) }
    var reasonJustLogged by remember { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val triggers = remember(smokes, today) { SmokeMath.triggerStats(smokes, today, zone) }
    val plan by vm.plan.collectAsStateWithLifecycle()
    val dayEndHour by vm.dayEndHour.collectAsStateWithLifecycle()
    val cravings by vm.cravings.collectAsStateWithLifecycle()
    val myReasons by vm.myReasons.collectAsStateWithLifecycle()
    val quitLine by vm.quitLine.collectAsStateWithLifecycle()
    val planStatus = plan?.let { PlanMath.status(it, smokes, today, zone, nowMs) }
    var planOpen by rememberSaveable { mutableStateOf(false) }
    var cravingOpen by rememberSaveable { mutableStateOf(false) }
    val centsPerSmoke = remember(purchases, smokes, today) {
        PurchaseMath.spending(purchases, smokes, today, zone, System.currentTimeMillis()).centsPerSmoke
    }

    val todayCount = SmokeMath.countOnDay(smokes, today, zone)
    val yesterdayCount = SmokeMath.yesterdayByNow(smokes, nowMs, zone)
    val week = SmokeMath.weekCount(smokes, today, zone)
    val series = remember(smokes, range, today) { SmokeMath.daySeries(smokes, range, today, zone) }
    val totalInRange = series.sumOf { it.count }
    val rangeNote = if (totalInRange == 0) "No smokes in this range" else "$totalInRange in $range days"
    val recent = remember(smokes, today) { SmokeMath.recentGroups(smokes, today, zone) }
    val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val showCompare = smokes.any { it.at < startOfToday }

    LaunchedEffect(notice?.id) {
        val current = notice ?: return@LaunchedEffect
        delay(4500)
        vm.dismissNotice(current.id)
    }

    Box(Modifier.fillMaxSize().background(Ash.paper)) {
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().padding(top = maxOf(20.dp, insets.calculateTopPadding())),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.column()) {
                    Header(
                        today = SmokeMath.formatDayFull(today),
                        clearEnabled = smokes.isNotEmpty() || purchases.isNotEmpty(),
                        onClear = { clearOpen = true },
                        onAbout = { aboutOpen = true },
                        onSettings = { settingsOpen = true },
                    )
                    TabSwitch(tab) { scope.launch { pager.animateScrollToPage(it.ordinal) } }
                    update?.let { u ->
                        UpdateBanner(
                            version = u.version,
                            onDownload = { openUrl(context, u.apkUrl) },
                            onDismiss = { vm.dismissUpdate() },
                        )
                    }
                }
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
                key = { Tab.entries[it] },
            ) { page ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 112.dp + insets.calculateBottomPadding()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            if (Tab.entries[page] == Tab.TOBACCO) {
                tobaccoTab(
                    purchases = purchases,
                    smokes = smokes,
                    nowMs = nowMs,
                    zone = zone,
                    months = months,
                    onMonths = { months = it },
                    onFinished = { id, at -> vm.setFinished(id, at) },
                    onOpen = { sheet = it },
                )
            } else {
            item(key = "smokes-top") {
                Column(Modifier.column()) {
                    PlanCard(
                        plan = plan,
                        status = planStatus,
                        nowMs = nowMs,
                        cravingsBeaten = cravings.size,
                        centsPerSmoke = centsPerSmoke,
                        onCraving = { cravingOpen = true },
                        onPlan = { planOpen = true },
                        pace = plan?.let { PlanMath.pace(it, smokes, nowMs, zone, dayEndHour) },
                        modifier = Modifier.padding(top = 20.dp),
                    )
                    SinceLast(smokes, plan, dayEndHour)
                    Counts(todayCount, week, plan?.let { PlanMath.limitOn(it, today) })
                    if (showCompare) {
                        Text(
                            SmokeMath.vsYesterday(todayCount, yesterdayCount, nowMs, zone),
                            style = textSm.copy(color = Ash.muted),
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                    TipCard(nowMs, Modifier.padding(top = 24.dp))
                    Spacer(Modifier.height(32.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Per day",
                                style = textSm.copy(fontWeight = FontWeight.Medium),
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(rangeNote, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 4.dp))
                        }
                        Segmented(RANGES, range, label = { "${it}d" }, describe = { "$it days" }) { range = it }
                    }
                    DayChart(
                        series = series,
                        modifier = Modifier.padding(top = 16.dp),
                        targets = plan?.let { p -> series.map { PlanMath.limitOn(p, it.date) } },
                    )
                    TriggersSection(triggers, Modifier.padding(top = 32.dp))
                    Spacer(Modifier.height(32.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Times",
                            style = textSm.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.semantics { heading() },
                        )
                        TextButtonPlain(if (adding) "Close" else "Add time") { adding = !adding }
                    }
                    if (adding) {
                        AddTimeForm(
                            nowMs = System.currentTimeMillis(),
                            onSubmit = { at ->
                                val error = vm.addPast(at)
                                if (error == null) {
                                    adding = false
                                    if (askReason) {
                                        reasonFor = vm.justAdded.value
                                        reasonJustLogged = true
                                    }
                                }
                                error
                            },
                        )
                    }
                    if (recent.groups.isEmpty()) {
                        Text(
                            "Nothing yet. The button below logs one for right now.",
                            style = textSm.copy(color = Ash.muted),
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }

            for (group in recent.groups) {
                item(key = "g-${group.key}") {
                    Text(
                        group.label,
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.column().padding(top = 24.dp).semantics { heading() },
                    )
                }
                items(group.items, key = { it.id }) { smoke ->
                    TimeRow(
                        smoke = smoke,
                        label = SmokeMath.clockLabel(smoke.at, group.items, zone),
                        zone = zone,
                        modifier = Modifier.column().animateItem(),
                        onRemove = { vm.remove(smoke.id) },
                        onOpen = {
                            reasonFor = smoke.id
                            reasonJustLogged = false
                        },
                    )
                }
            }

            if (recent.older > 0) {
                item(key = "older") {
                    val n = recent.older
                    Text(
                        "$n older ${if (n == 1) "smoke is" else "smokes are"} still in the graph.",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.column().padding(top = 16.dp),
                    )
                }
            }
            }
            }
            }
        }

        Dock(
            label = if (tab == Tab.TOBACCO) "Log a purchase" else "Log a smoke",
            notice = notice,
            onLog = {
                if (tab == Tab.TOBACCO) {
                    sheet = SheetTarget.New
                    false
                } else {
                    val logged = vm.logNow()
                    if (logged && askReason) {
                        reasonFor = vm.justAdded.value
                        reasonJustLogged = true
                    }
                    logged
                }
            },
            onUndo = { vm.undo() },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    reasonFor?.let { id ->
        val smoke = smokes.firstOrNull { it.id == id }
        if (smoke == null) {
            // Undone or removed while the sheet was open.
            reasonFor = null
        } else {
            ReasonSheet(
                smoke = smoke,
                suggestions = remember(smokes.size) { SmokeMath.suggestions(smokes) },
                justLogged = reasonJustLogged,
                onSave = { tags, note -> vm.setReason(id, tags, note, quiet = reasonJustLogged) },
                onTurnOff = { vm.setAskReason(false) },
                onDismiss = { reasonFor = null },
            )
        }
    }

    if (planOpen) {
        PlanSheet(
            plan = plan,
            suggestedBaseline = remember(smokes, today) { PlanMath.baseline(smokes, today, zone) },
            reasons = myReasons,
            onStart = { vm.startPlan(it) },
            onEnd = { vm.endPlan() },
            onReasons = { vm.setMyReasons(it) },
            onDismiss = { planOpen = false },
        )
    }

    if (cravingOpen) {
        CravingSheet(
            reasons = myReasons,
            topTriggers = triggers.counts.map { it.tag },
            quitLine = quitLine,
            onBeaten = { vm.cravingBeaten() },
            onSmoked = {
                if (vm.logNow() && askReason) {
                    reasonFor = vm.justAdded.value
                    reasonJustLogged = true
                }
            },
            onDismiss = { cravingOpen = false },
        )
    }

    if (settingsOpen) {
        SettingsSheet(vm = vm, onDismiss = { settingsOpen = false })
    }

    sheet?.let { target ->
        PurchaseSheet(
            target = target,
            existing = (target as? SheetTarget.Edit)?.let { t -> purchases.filter { it.group == t.group } }.orEmpty(),
            lastOf = { vm.lastOf(it) },
            onSave = { group, at, lines -> vm.saveBasket(group, at, lines) },
            onRemove = { vm.removeBasket(it) },
            onFinished = { id, at -> vm.setFinished(id, at) },
            onDismiss = { sheet = null },
        )
    }

    if (aboutOpen) {
        AboutDialog(onDismiss = { aboutOpen = false })
    }

    if (clearOpen) {
        ClearDialog(
            onDismiss = { clearOpen = false },
            onConfirm = {
                clearOpen = false
                vm.clearAll()
            },
        )
    }
}

/** Centered column, max 448dp wide, 20dp side padding (".shell"). */
internal fun Modifier.column(): Modifier =
    this.widthIn(max = 448.dp).fillMaxWidth().padding(horizontal = 20.dp)

@Composable
private fun Header(
    today: String,
    clearEnabled: Boolean,
    onClear: () -> Unit,
    onAbout: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Ash",
            style = textBase.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.semantics { heading() },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(today, style = textSm.copy(color = Ash.muted))
            MoreMenu(clearEnabled = clearEnabled, onClear = onClear, onAbout = onAbout, onSettings = onSettings)
        }
    }
}

@Composable
private fun MoreMenu(clearEnabled: Boolean, onClear: () -> Unit, onAbout: () -> Unit, onSettings: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = Ash.muted)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = Ash.card,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.border(1.dp, Ash.line, RoundedCornerShape(12.dp)),
        ) {
            DropdownMenuItem(
                text = { Text("Clear history", style = textSm) },
                enabled = clearEnabled,
                colors = MenuDefaults.itemColors(textColor = Ash.ink, disabledTextColor = Ash.faint),
                onClick = {
                    open = false
                    onClear()
                },
            )
            DropdownMenuItem(
                text = { Text("Settings", style = textSm) },
                colors = MenuDefaults.itemColors(textColor = Ash.ink),
                onClick = {
                    open = false
                    onSettings()
                },
            )
            DropdownMenuItem(
                text = { Text("About & updates", style = textSm) },
                colors = MenuDefaults.itemColors(textColor = Ash.ink),
                onClick = {
                    open = false
                    onAbout()
                },
            )
        }
    }
}

@Composable
private fun SinceLast(smokes: List<Smoke>, plan: Plan?, dayEndHour: Int) {
    val latest = SmokeMath.latestAt(smokes)
    val nowMs = rememberTickingNow(1000)
    val zone = ZoneId.systemDefault()
    val elapsed = if (latest == null) "—" else SmokeMath.formatElapsed(nowMs - latest)
    Column(
        Modifier
            .padding(top = 32.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text("Since last", style = textSm.copy(color = Ash.muted))
        Text(elapsed, style = figure(56), maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 8.dp))
        Text(
            if (latest == null) "Log one and this starts over."
            else SmokeMath.lastWhen(latest, SmokeMath.localDate(nowMs, zone), zone),
            style = textSm.copy(color = Ash.muted),
            modifier = Modifier.padding(top = 12.dp),
        )
        plan?.let { PlanMath.todayLine(it, smokes, nowMs, zone, dayEndHour) }?.let {
            Text(it, style = textSm, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** A quitting tip that changes every half hour; "Another tip" steps through the list. */
@Composable
private fun TipCard(nowMs: Long, modifier: Modifier = Modifier) {
    var shuffle by remember { mutableIntStateOf(0) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Ash.card)
            .border(1.dp, Ash.line, RoundedCornerShape(12.dp))
            .padding(start = 14.dp, top = 12.dp, end = 4.dp, bottom = 4.dp),
    ) {
        Text("Tip", style = textSm.copy(color = Ash.muted))
        Text(
            Tips.at(nowMs, shuffle),
            style = textBase,
            modifier = Modifier.padding(top = 4.dp, end = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButtonPlain("Another tip") { shuffle++ }
        }
    }
}

@Composable
private fun Counts(today: Int, week: Int, limit: Int?) {
    Row(
        Modifier
            .padding(top = 32.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            AnimatedContent(
                targetState = today,
                transitionSpec = {
                    (fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 6 }) togetherWith fadeOut(tween(0))
                },
                label = "today",
            ) { value ->
                Text("$value", style = figure(36))
            }
            Text(
                when (limit) {
                    null -> "Today"
                    0 -> "Today · smoke-free day"
                    else -> "Today · limit $limit"
                },
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Ash.line))
        Column(Modifier.weight(1f).padding(start = 16.dp).semantics(mergeDescendants = true) {}) {
            Text("$week", style = figure(36))
            Text("This week", style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 8.dp))
        }
    }
}

enum class Tab { SMOKES, TOBACCO }

@Composable
private fun TabSwitch(selected: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Ash.mist)
            .padding(4.dp),
    ) {
        for (t in Tab.entries) {
            val on = t == selected
            val name = if (t == Tab.SMOKES) "Smokes" else "Tobacco"
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(if (on) Ash.card else Color.Transparent)
                    .clickable { onSelect(t) }
                    .semantics { contentDescription = "$name tab" + if (on) ", selected" else "" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    style = textSm.copy(
                        color = if (on) Ash.ink else Ash.muted,
                        fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun Segmented(
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    describe: (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Ash.mist)
            .padding(4.dp),
    ) {
        for (value in options) {
            val isOn = value == selected
            Box(
                Modifier
                    .height(32.dp)
                    .widthIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(if (isOn) Ash.card else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 12.dp)
                    .semantics { contentDescription = describe(value) + if (isOn) ", selected" else "" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(value),
                    style = textSm.copy(
                        color = if (isOn) Ash.ink else Ash.muted,
                        fontWeight = if (isOn) FontWeight.Medium else FontWeight.Normal,
                    ),
                )
            }
        }
    }
}

@Composable
private fun TextButtonPlain(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = textSm.copy(fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun TimeRow(
    smoke: Smoke,
    label: String,
    zone: ZoneId,
    modifier: Modifier,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    val reason = (smoke.tags + listOfNotNull(smoke.note.ifBlank { null })).joinToString(" · ")
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clickable(onClickLabel = "Add or change the reason", onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = figure(18))
                Text(
                    reason.ifEmpty { "Add reason" },
                    style = textSm.copy(color = if (reason.isEmpty()) Ash.faint else Ash.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp).weight(1f),
                )
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Remove smoke at ${SmokeMath.formatClock(smoke.at, zone)}",
                    tint = Ash.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ash.line))
    }
}

@Composable
private fun Dock(
    label: String,
    notice: Notice?,
    onLog: () -> Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(150), label = "press")
    Box(
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.38f to Ash.paper,
                    1f to Ash.paper,
                ),
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .widthIn(max = 408.dp)
                .fillMaxWidth()
                .height(56.dp)
                .scale(scale)
                .clip(RoundedCornerShape(16.dp))
                .background(if (pressed) Ash.accentPress else Ash.accent),
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(interactionSource = interaction, indication = null) {
                        if (onLog()) {
                            val effect = if (Build.VERSION.SDK_INT >= 30) {
                                HapticFeedbackConstants.CONFIRM
                            } else {
                                HapticFeedbackConstants.VIRTUAL_KEY
                            }
                            view.performHapticFeedback(effect)
                        }
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Ash.accentFg, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = textBase.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium))
            }
            AnimatedVisibility(visible = notice != null, enter = fadeIn(), exit = fadeOut()) {
                Row(Modifier.fillMaxHeight()) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Ash.accentFg.copy(alpha = 0.28f)))
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .clickable(onClick = onUndo)
                            .padding(horizontal = 20.dp)
                            .semantics { contentDescription = "Undo. ${notice?.label ?: ""}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Undo", style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium))
                    }
                }
            }
        }
    }
}

internal val dateTimeLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", Locale.ENGLISH)

internal fun formatPick(at: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(at).atZone(zone).format(dateTimeLabel)

@Composable
private fun UpdateBanner(version: String, onDownload: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Ash.card)
            .border(1.dp, Ash.line, RoundedCornerShape(12.dp))
            .padding(start = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Version $version is available.", style = textSm, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .height(44.dp)
                .clickable(onClick = onDownload)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Download", style = textSm.copy(fontWeight = FontWeight.Medium)) }
        IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss update notice", tint = Ash.muted, modifier = Modifier.size(18.dp))
        }
    }
}

/** Opens a link in the browser (used for APK downloads). */
internal fun openUrl(context: android.content.Context, url: String) {
    try {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
    } catch (e: Exception) {
        // No browser; nothing more to do.
    }
}
