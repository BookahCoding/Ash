package com.bookah.ash.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookah.ash.data.Plan
import com.bookah.ash.data.PlanMath
import com.bookah.ash.data.PlanStatus
import com.bookah.ash.data.PurchaseMath
import com.bookah.ash.data.SmokeMath
import com.bookah.ash.data.Swaps
import com.bookah.ash.data.Tips
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private fun day(d: LocalDate) = d.format(shortDay)

/** "45 min", "5 hours", "3 days". */
internal fun durationText(ms: Long): String {
    val mins = ms / 60_000
    return when {
        mins < 60 -> if (mins == 1L) "1 min" else "$mins min"
        mins < 24 * 60 -> (mins / 60).let { if (it == 1L) "1 hour" else "$it hours" }
        else -> PurchaseMath.days(ms / 86_400_000.0)
    }
}

/** The card at the top of the Smokes tab: today's limit, countdown or smoke-free time. */
@Composable
fun PlanCard(
    plan: Plan?,
    status: PlanStatus?,
    nowMs: Long,
    cravingsBeaten: Int,
    centsPerSmoke: Double?,
    onCraving: () -> Unit,
    onPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Ash.card)
            .border(1.dp, Ash.line, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        if (plan == null || status == null) {
            Text("Ready to quit?", style = textBase.copy(fontWeight = FontWeight.Medium))
            Text(
                "Pick a quit day or a 1 to 4 week plan to cut down. Ash keeps your daily limit and helps with cravings.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )
            Buttons(primary = "Make a plan", onPrimary = onPlan, secondary = "Craving?", onSecondary = onCraving)
            return@Column
        }
        when (status) {
            is PlanStatus.NotStarted -> {
                Text(
                    if (plan.taperDays == 0) "Quit day ${day(plan.quitDate)}" else "Plan starts ${day(plan.startDate)}",
                    style = textBase.copy(fontWeight = FontWeight.Medium),
                )
                Text(
                    status.firstLimit?.let { "First limit: $it a day. Quit day ${day(plan.quitDate)}." }
                        ?: "Use the days before to get ready — see the checklist in your plan.",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            is PlanStatus.Cutting -> {
                Text(
                    "Day ${status.day} of ${status.totalDays} · quit day ${day(plan.quitDate)}",
                    style = textSm.copy(color = Ash.muted),
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                    Text("${status.smoked}", style = figure(36))
                    Text(
                        " of ${status.limit} today",
                        style = textBase.copy(color = Ash.muted),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Bar(status.smoked.toFloat() / status.limit.coerceAtLeast(1), over = status.smoked > status.limit)
                val left = status.limit - status.smoked
                Text(
                    when {
                        left > 0 -> "$left left · about one every ${PlanMath.spacing(status.limit)}"
                        left == 0 -> "That's today's limit."
                        else -> "${-left} over today's limit. Don't make it up tomorrow — just aim for tomorrow's number."
                    },
                    style = textSm,
                    modifier = Modifier.padding(top = 8.dp),
                )
                status.next?.let {
                    Text(
                        "From ${day(it.start)}: ${it.limit} a day.",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                } ?: Text(
                    "Last step. Quit day ${day(plan.quitDate)} — get ready with the checklist in your plan.",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            is PlanStatus.Countdown -> {
                Text(
                    when (status.daysToQuit) {
                        1L -> "Quit day is tomorrow"
                        else -> "Quit day in ${status.daysToQuit} days"
                    },
                    style = textBase.copy(fontWeight = FontWeight.Medium),
                )
                Text(
                    "${day(plan.quitDate)}. Use the days before to get ready — the checklist is in your plan.",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            is PlanStatus.Quit -> {
                val free = (nowMs - status.smokeFreeSince).coerceAtLeast(0)
                Text(if (status.slips == 0) "Smoke-free" else "Smoke-free again", style = textSm.copy(color = Ash.muted))
                Text(SmokeMath.formatElapsed(free), style = figure(36), modifier = Modifier.padding(top = 6.dp))
                val money = centsPerSmoke?.let { PurchaseMath.money(Math.round(it * status.avoided), short = false) }
                Text(
                    listOfNotNull(
                        "${status.avoided} smokes not smoked",
                        money?.let { "$it saved" },
                    ).joinToString(" · "),
                    style = textSm,
                    modifier = Modifier.padding(top = 8.dp),
                )
                PlanMath.nextMilestone(free)?.let {
                    Text(
                        "In ${durationText(it.afterMs - free)}: ${it.text.replaceFirstChar { c -> c.lowercase() }}.",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (status.slips > 0) {
                    Text(
                        "${status.slips} ${if (status.slips == 1) "slip" else "slips"} since quit day. A slip isn't a relapse: " +
                            "note what set it off and keep going.",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        if (cravingsBeaten > 0) {
            Text(
                "$cravingsBeaten ${if (cravingsBeaten == 1) "craving" else "cravings"} beaten",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            "Tip: ${Tips.at(nowMs)}",
            style = textSm.copy(color = Ash.muted),
            modifier = Modifier.padding(top = 10.dp),
        )
        Buttons(primary = "Craving?", onPrimary = onCraving, secondary = "Plan & tips", onSecondary = onPlan)
    }
}

@Composable
private fun Bar(fraction: Float, over: Boolean) {
    Box(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(Ash.mist.copy(alpha = 0.5f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .clip(CircleShape)
                .background(if (over) Ash.ink else Ash.accent),
        )
    }
}

@Composable
private fun Buttons(primary: String, onPrimary: () -> Unit, secondary: String, onSecondary: () -> Unit) {
    Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Ash.accent)
                .clickable(onClick = onPrimary),
            contentAlignment = Alignment.Center,
        ) { Text(primary, style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium)) }
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Ash.line, RoundedCornerShape(12.dp))
                .clickable(onClick = onSecondary),
            contentAlignment = Alignment.Center,
        ) { Text(secondary, style = textSm.copy(fontWeight = FontWeight.Medium)) }
    }
}

private val OPTION_TEXT = mapOf(
    0 to ("Quit on a set day" to
        "Pick a day soon and stop completely. Reviews find this works at least as well as cutting down, " +
        "and one large trial found it worked better."),
    7 to ("Cut down over 1 week" to "Quick: three steps down, then quit. Easiest if you smoke 10 or fewer a day."),
    14 to ("Cut down over 2 weeks" to "Like the big UK trial: cut about three quarters over two weeks, then quit."),
    21 to ("Cut down over 3 weeks" to "Two small steps a week, so no single day is a big jump."),
    28 to ("Cut down over 4 weeks" to "The gentlest. The quit day is fixed now, so it can't drift."),
)

/** Choose or review a plan, plus the tips. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanSheet(
    plan: Plan?,
    suggestedBaseline: Int?,
    reasons: List<String>,
    onStart: (Plan) -> Unit,
    onEnd: () -> Unit,
    onReasons: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var option by remember { mutableIntStateOf(plan?.taperDays ?: 21) }
    var baselineText by remember { mutableStateOf((plan?.baseline ?: suggestedBaseline ?: 10).toString()) }
    var start by remember { mutableStateOf(plan?.startDate ?: today.plusDays(1)) }
    var quitDay by remember { mutableStateOf(plan?.quitDate ?: today.plusDays(7)) }
    var picking by remember { mutableStateOf<String?>(null) } // "start" or "quit"
    val baseline = baselineText.toIntOrNull()?.coerceIn(1, 80)
    val draft = when {
        option == 0 -> Plan(today, 0, baseline ?: suggestedBaseline ?: 10, quitDay)
        baseline == null -> null
        else -> Plan(start, option, baseline, start.plusDays(option.toLong()))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = Ash.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp),
        ) {
            if (plan != null) {
                Title(if (plan.taperDays == 0) "Your quit day" else "Your plan")
                Text(
                    if (plan.taperDays == 0) "Quit day ${day(plan.quitDate)}."
                    else "${OPTION_TEXT[plan.taperDays]?.first ?: "Cut down"} from ${plan.baseline} a day. Quit day ${day(plan.quitDate)}.",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
                Schedule(plan)
                OutlineButton("End plan", Modifier.padding(top = 16.dp)) { onEnd(); onDismiss() }
            } else {
                Title("Make a plan")
                Text(
                    "Choose how you want to stop. Whichever you pick, medicine and support raise your chances (see tips below).",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
                for (o in PlanMath.OPTIONS) {
                    val (title, detail) = OPTION_TEXT.getValue(o)
                    val on = o == option
                    Column(
                        Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Ash.paper else Ash.card)
                            .border(if (on) 2.dp else 1.dp, if (on) Ash.accent else Ash.line, RoundedCornerShape(12.dp))
                            .clickable { option = o }
                            .padding(12.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "$title. $detail" + if (on) " Selected." else ""
                            },
                    ) {
                        Text(title, style = textBase.copy(fontWeight = if (on) FontWeight.Medium else FontWeight.Normal))
                        Text(detail, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 2.dp))
                    }
                }

                if (option == 0) {
                    Label("Quit day")
                    DateBox(day(quitDay)) { picking = "quit" }
                    Text(
                        "Many services suggest a day within the next two weeks, so you have time to prepare but it doesn't drift.",
                        style = textSm.copy(color = Ash.faint),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else {
                    Label("Smokes a day now")
                    NumberBox(baselineText, { baselineText = it.filter(Char::isDigit).take(2) })
                    Text(
                        suggestedBaseline?.let { "From your last 7 days: about $it a day." } ?: "Ash needs a few days of logging to suggest this.",
                        style = textSm.copy(color = Ash.faint),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Label("Start")
                    DateBox(day(start)) { picking = "start" }
                }
                draft?.let { Schedule(it) }
                Box(
                    Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (draft != null) Ash.accent else Ash.mist)
                        .clickable(enabled = draft != null) {
                            draft?.let { onStart(it) }
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (option == 0) "Set quit day" else "Start plan",
                        style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium),
                    )
                }
            }

            ReasonsEditor(reasons, onReasons)
            Tips()
        }
    }

    picking?.let { which ->
        val initial = if (which == "start") start else quitDay
        val todayUtc = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    if (which == "quit") utcTimeMillis > todayUtc else utcTimeMillis >= todayUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == "start") start = d else quitDay = d
                    }
                    picking = null
                }) { Text("OK", style = textSm.copy(fontWeight = FontWeight.Medium)) }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel", style = textSm) } },
            colors = DatePickerDefaults.colors(containerColor = Ash.card),
        ) {
            DatePicker(
                state = state,
                colors = DatePickerDefaults.colors(
                    containerColor = Ash.card,
                    selectedDayContainerColor = Ash.accent,
                    selectedDayContentColor = Ash.accentFg,
                    todayDateBorderColor = Ash.accent,
                    todayContentColor = Ash.ink,
                ),
            )
        }
    }
}

@Composable
private fun Schedule(plan: Plan) {
    Column(Modifier.padding(top = 16.dp)) {
        Text("Daily limits", style = textSm.copy(fontWeight = FontWeight.Medium), modifier = Modifier.semantics { heading() })
        for (s in PlanMath.steps(plan)) {
            val range = if (s.start == s.end) day(s.start) else "${day(s.start)} – ${day(s.end)}"
            ScheduleRow(range, "${s.limit} a day", PlanMath.spacing(s.limit)?.let { "one every $it" } ?: "")
        }
        ScheduleRow(day(plan.quitDate), "Quit day", "0")
        if (plan.taperDays > 0) {
            Text(
                "Spacing assumes about 16 waking hours. Unused smokes don't carry over to the next day.",
                style = textSm.copy(color = Ash.faint),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun ScheduleRow(a: String, b: String, c: String) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(a, style = textSm, modifier = Modifier.weight(1f))
            Text(b, style = textSm.copy(fontWeight = FontWeight.Medium), modifier = Modifier.width(80.dp))
            Text(c, style = textSm.copy(color = Ash.muted), modifier = Modifier.width(110.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ash.line))
    }
}

@Composable
private fun ReasonsEditor(reasons: List<String>, onChange: (List<String>) -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(Modifier.padding(top = 28.dp)) {
        Title("Your reasons to quit", small = true)
        Text(
            "Ash shows these when a craving hits. Write them in your own words.",
            style = textSm.copy(color = Ash.muted),
            modifier = Modifier.padding(top = 4.dp),
        )
        for (r in reasons) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("• $r", style = textBase, modifier = Modifier.weight(1f))
                IconButton(onClick = { onChange(reasons - r) }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove reason: $r", tint = Ash.muted, modifier = Modifier.size(16.dp))
                }
            }
        }
        fun add() {
            if (text.isNotBlank()) onChange(reasons + text.trim())
            text = ""
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                TextBox(
                    text, { text = it }, "e.g. Breathe easier when I run",
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    KeyboardActions(onDone = { add() }),
                    "New reason to quit",
                )
            }
            OutlineButton("Add", Modifier.padding(start = 8.dp).width(72.dp)) { add() }
        }
    }
}

/** Tips from stop-smoking services (NHS, HSE, WHO) and Cochrane reviews. */
@Composable
private fun Tips() {
    Column(Modifier.padding(top = 28.dp)) {
        Title("Tips that raise your chances", small = true)
        TipSection(
            "Medicine and support",
            listOf(
                "The best quit aids help about twice as many people stop as trying with no aid (around 14 in 100 vs 6 in 100 in a large Cochrane analysis).",
                "Varenicline and cytisine are among the most effective. They need a prescription, so ask your doctor.",
                "Nicotine replacement from the pharmacy: a patch plus a fast form (gum, lozenge or spray) works nearly as well, and better than one form alone. " +
                    "Starting it before quit day may help a little more.",
                "Nicotine vapes also help people quit. If you use one, aim to stop smoking completely, not to do both.",
                "Free phone support from a quit line also helps. Add your country's number in Settings (in Greece it's 1142).",
            ),
        )
        TipSection(
            "Which smokes to cut first",
            listOf(
                "Autopilot smokes you'd barely miss (boredom, phone, \"just because\"): cut these first.",
                "Habit smokes tied to coffee, meals, the car or breaks: cut them next, each with a swap.",
                "The ones you really need, often the first of the day: keep for last.",
                "Push the first smoke of the day later every few days, and never straight out of bed.",
            ),
        )
        TipSection(
            "Handling cravings",
            Swaps.FOUR_DS.map { "${it.first}: ${it.second}" } + listOf(
                "A few minutes of brisk walking or other exercise cuts cravings fast.",
                "Use the Craving? button: a 5-minute timer, your reasons and swaps for your own triggers.",
            ),
        )
        TipSection(
            "Before quit day",
            listOf(
                "Tell family and friends your date, and ask smokers not to offer.",
                "The evening before: bin cigarettes, tobacco, lighters and ashtrays. Wash the car and jackets that smell of smoke.",
                "Stock up on gum, water and any nicotine replacement you chose.",
                "Plan what you'll do instead at your top triggers (see Triggers on the Smokes tab).",
            ),
        )
        TipSection(
            "What to expect",
            listOf(
                "Withdrawal is strongest in the first 3 days and usually fades over 2 to 4 weeks.",
                "More hunger, irritability, poor sleep and low mood are common at first. They pass.",
                "Cut down on alcohol for the first weeks — it's one of the biggest triggers for slips.",
            ),
        )
        TipSection(
            "If you slip",
            listOf(
                "Log it anyway. Honest data helps you see what set it off.",
                "One cigarette is a slip, not a relapse. Don't think \"I've blown it\" — just don't have the next one.",
                "Before quit day, going over a limit doesn't break the plan. Don't make it up tomorrow; aim for tomorrow's number.",
            ),
        )
        Text(
            "Based on advice from the NHS, Ireland's HSE, the WHO and Cochrane reviews. Not medical advice: talk to a " +
                "doctor or pharmacist about medicines, especially if you're pregnant or have a health condition.",
            style = textSm.copy(color = Ash.faint),
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun TipSection(title: String, lines: List<String>) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clickable { open = !open }
                .semantics { contentDescription = title + if (open) ", expanded" else ", collapsed" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = textBase, modifier = Modifier.weight(1f))
            Text(if (open) "–" else "+", style = textLg.copy(color = Ash.muted))
        }
        if (open) {
            for (l in lines) {
                Text("• $l", style = textSm, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(Ash.line))
    }
}

/**
 * "Ride it out": a 5-minute timer with paced breathing, your reasons and swaps for your own
 * most common triggers. Ends with "It passed" or "I smoked".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CravingSheet(
    reasons: List<String>,
    topTriggers: List<String>,
    quitLine: String,
    onBeaten: () -> Unit,
    onSmoked: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var left by remember { mutableIntStateOf(300) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1000)
            left--
        }
    }
    // Breathe in for 4 s, out for 6 s.
    val inBreath = (300 - left) % 10 < 4
    val scale by animateFloatAsState(if (inBreath) 1f else 0.6f, tween(if (inBreath) 4000 else 6000), label = "breath")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = Ash.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Title("Ride it out")
            Text(
                "Cravings peak and pass in a few minutes. Breathe with the circle.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )
            Box(Modifier.padding(top = 20.dp).size(160.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(160.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(Ash.mist.copy(alpha = 0.6f)),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (left == 0) "0:00" else "%d:%02d".format(left / 60, left % 60),
                        style = figure(36),
                        modifier = Modifier.semantics { contentDescription = "${left / 60} minutes ${left % 60} seconds left" },
                    )
                    Text(
                        if (left == 0) "Done" else if (inBreath) "Breathe in" else "Breathe out",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }

            Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
                if (reasons.isNotEmpty()) {
                    Title("Why you're quitting", small = true)
                    for (r in reasons) Text("• $r", style = textBase, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(16.dp))
                }
                Title("Try this", small = true)
                val swaps = topTriggers.mapNotNull { t -> Swaps.forTrigger(t)?.let { t to it } }.take(3)
                for ((t, s) in swaps) {
                    Text("$t: $s", style = textSm, modifier = Modifier.padding(top = 6.dp))
                }
                for ((t, s) in Swaps.FOUR_DS) {
                    Text("$t: $s", style = textSm, modifier = Modifier.padding(top = 6.dp))
                }
                if (quitLine.isNotBlank()) {
                    OutlineButton("Call quit line ($quitLine)", Modifier.padding(top = 16.dp).fillMaxWidth()) {
                        try {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(quitLine))))
                        } catch (e: Exception) {
                        }
                    }
                }
            }

            Row(Modifier.padding(top = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlineButton("I smoked", Modifier.weight(1f)) { onSmoked(); onDismiss() }
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ash.accent)
                        .clickable { onBeaten(); onDismiss() },
                    contentAlignment = Alignment.Center,
                ) { Text("It passed", style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium)) }
            }
        }
    }
}

@Composable
private fun Title(text: String, small: Boolean = false) {
    Text(
        text,
        style = (if (small) textSm else textLg).copy(fontWeight = FontWeight.Medium),
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun Label(text: String) {
    Text(text, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

@Composable
private fun OutlineButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Ash.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = textSm.copy(fontWeight = FontWeight.Medium)) }
}

@Composable
private fun DateBox(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Ash.paper)
            .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .semantics { contentDescription = "$text. Tap to change." },
        contentAlignment = Alignment.CenterStart,
    ) { Text(text, style = textBase) }
}

@Composable
private fun NumberBox(value: String, onChange: (String) -> Unit) {
    TextBox(
        value, onChange, "10",
        KeyboardOptions(keyboardType = KeyboardType.Number),
        KeyboardActions.Default,
        "Smokes a day now",
    )
}

@Composable
private fun TextBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardOptions,
    actions: KeyboardActions,
    description: String,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = textBase,
        keyboardOptions = keyboard,
        keyboardActions = actions,
        cursorBrush = SolidColor(Ash.ink),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Ash.paper)
                    .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(placeholder, style = textBase.copy(color = Ash.faint))
                inner()
            }
        },
    )
}
