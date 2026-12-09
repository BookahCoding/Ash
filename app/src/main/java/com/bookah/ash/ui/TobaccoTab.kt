package com.bookah.ash.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import com.bookah.ash.data.Basket
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookah.ash.data.Kind
import com.bookah.ash.data.Outlook
import com.bookah.ash.data.Purchase
import com.bookah.ash.data.PurchaseMath
import com.bookah.ash.data.Smoke
import com.bookah.ash.data.SmokeMath
import com.bookah.ash.data.TobaccoUse
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

private val MONTH_RANGES = listOf(6, 12)

/** What the purchase sheet is open for: a new purchase, or editing one. */
sealed interface SheetTarget {
    data object New : SheetTarget
    data class Edit(val group: String) : SheetTarget
}

/** The Tobacco tab: current tobacco, spending, per-month chart and the purchase list. */
fun LazyListScope.tobaccoTab(
    purchases: List<Purchase>,
    smokes: List<Smoke>,
    nowMs: Long,
    zone: ZoneId,
    months: Int,
    onMonths: (Int) -> Unit,
    onFinished: (String, Long?) -> Unit,
    onOpen: (SheetTarget) -> Unit,
) {
    val today = SmokeMath.localDate(nowMs, zone)
    val uses = PurchaseMath.uses(purchases, smokes, nowMs)
    val useById = uses.associateBy { it.purchase.id }
    val current = PurchaseMath.current(uses)
    val last = uses.lastOrNull()
    val outlook = PurchaseMath.outlook(uses)
    val spending = PurchaseMath.spending(purchases, smokes, today, zone, nowMs)

    item(key = "tobacco-top") {
        Column(Modifier.column()) {
            when {
                current != null -> CurrentTobacco(current, outlook, nowMs, zone) {
                    onFinished(current.purchase.id, System.currentTimeMillis())
                }
                last != null -> Column(Modifier.padding(top = 32.dp)) {
                    Text("No tobacco open", style = textSm.copy(color = Ash.muted))
                    Text(
                        "The last one lasted ${PurchaseMath.days(last.days)} (${smokesText(last.smokes)}).",
                        style = textBase,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        "Log your next tobacco when you buy it.",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                else -> Column(Modifier.padding(top = 32.dp)) {
                    Text("Nothing bought yet", style = textSm.copy(color = Ash.muted))
                    Text(
                        "Log tobacco, papers or filters when you buy them. Ash then shows how long each " +
                            "tobacco lasts, when it will likely run out and what smoking costs you.",
                        style = textBase,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            if (purchases.isNotEmpty()) {
                SectionTitle("Spending", Modifier.padding(top = 40.dp))
                TwoFigures(
                    PurchaseMath.money(spending.thisMonth), "This month",
                    PurchaseMath.money(spending.thisYear), "This year",
                )
                val lines = buildList {
                    add("Average ${PurchaseMath.money(spending.avgPerMonth)} a month")
                    spending.centsPerSmoke?.let { add("${PurchaseMath.moneyPerSmoke(it)} a smoke") }
                }
                Text(
                    lines.joinToString(" · "),
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 16.dp),
                )
                spending.perYear?.let {
                    Text(
                        "At this rate, about ${PurchaseMath.money(roundEuro(it), short = true)} a year.",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Spacer(Modifier.height(32.dp))
                val series = PurchaseMath.monthSeries(purchases, months, today, zone)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        SectionTitle("Per month")
                        Text(
                            "${PurchaseMath.money(series.sumOf { it.count.toLong() })} in $months months",
                            style = textSm.copy(color = Ash.muted),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Segmented(MONTH_RANGES, months, label = { "${it}m" }, describe = { "$it months" }, onSelect = onMonths)
                }
                DayChart(
                    series = series,
                    modifier = Modifier.padding(top = 16.dp),
                    valueText = { PurchaseMath.money(roundEuro(it.toLong()), short = true) },
                    tooltip = { "${it.full} · ${PurchaseMath.money(it.count.toLong())}" },
                    description = "Spending per month. This month ${PurchaseMath.money(spending.thisMonth)}.",
                )

                SectionTitle("Purchases", Modifier.padding(top = 32.dp))
                Text(
                    "Tap one to change or remove it.",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    for (group in PurchaseMath.groups(purchases, zone)) {
        item(key = "m-${group.month}") {
            Row(
                Modifier.column().padding(top = 24.dp).semantics(mergeDescendants = true) { heading() },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(group.label, style = textSm.copy(color = Ash.muted))
                Text(PurchaseMath.money(group.total), style = textSm.copy(color = Ash.muted))
            }
        }
        items(group.baskets, key = { "b-${it.group}" }) { b ->
            BasketRow(b, useById, zone, Modifier.column().animateItem()) { onOpen(SheetTarget.Edit(b.group)) }
        }
    }
}

private fun roundEuro(cents: Long) = Math.round(cents / 100.0) * 100

private fun smokesText(n: Int) = if (n == 1) "1 smoke" else "$n smokes"

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = textSm.copy(fontWeight = FontWeight.Medium),
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun TwoFigures(a: String, aLabel: String, b: String, bLabel: String) {
    Row(Modifier.padding(top = 16.dp).fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(a, style = figure(36), maxLines = 1)
            Text(aLabel, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 8.dp))
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Ash.line))
        Column(Modifier.weight(1f).padding(start = 16.dp).semantics(mergeDescendants = true) {}) {
            Text(b, style = figure(36), maxLines = 1)
            Text(bLabel, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun CurrentTobacco(use: TobaccoUse, outlook: Outlook?, nowMs: Long, zone: ZoneId, onFinished: () -> Unit) {
    val p = use.purchase
    Column(Modifier.padding(top = 32.dp)) {
        Text("Current tobacco", style = textSm.copy(color = Ash.muted))
        Text(
            listOf(p.name.ifBlank { "Tobacco" }, PurchaseMath.money(p.cents)).joinToString(" · "),
            style = textBase.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(top = 4.dp),
        )
        TwoFigures(
            PurchaseMath.days(use.days).substringBefore(' '),
            if (PurchaseMath.days(use.days).contains("hour")) "Hours open" else "Days open",
            use.smokes.toString(),
            "Smoked from it",
        )
        val today = SmokeMath.localDate(nowMs, zone)
        val note = when {
            outlook == null ->
                "Bought ${SmokeMath.formatDayFull(SmokeMath.localDate(p.at, zone))}. After a couple of tobaccos, " +
                    "Ash can tell you how long one usually lasts."
            else -> {
                val runOut = SmokeMath.localDate(outlook.runOutAt, zone)
                val left = outlook.avgSmokes - use.smokes
                val usual = "Usually lasts ${PurchaseMath.days(outlook.avgDays)} (~${outlook.avgSmokes} smokes)"
                val forecast = when {
                    runOut.isBefore(today) -> "$usual; this one is lasting longer."
                    runOut == today -> "$usual, so it likely runs out today."
                    runOut == today.plusDays(1) -> "$usual, so it likely runs out tomorrow."
                    else -> "$usual, so it likely runs out around ${SmokeMath.formatDayFull(runOut)}."
                }
                if (left > 0) "$forecast About $left smokes left." else forecast
            }
        }
        Text(note, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 16.dp))
        use.centsPerSmoke?.let {
            Text(
                "${PurchaseMath.moneyPerSmoke(it)} a smoke so far.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Box(
            Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Ash.card)
                .border(1.dp, Ash.line, RoundedCornerShape(12.dp))
                .clickable(onClick = onFinished),
            contentAlignment = Alignment.Center,
        ) {
            Text("Finished it", style = textSm.copy(fontWeight = FontWeight.Medium))
        }
    }
}

@Composable
private fun BasketRow(
    basket: Basket,
    uses: Map<String, TobaccoUse>,
    zone: ZoneId,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    fun itemTitle(p: Purchase) = listOf(p.kind.label, p.name).filter { it.isNotBlank() }.joinToString(" · ")
    val single = basket.items.size == 1
    val title = if (single) itemTitle(basket.items[0]) else basket.items.joinToString(" + ") { it.kind.label }
    val day = SmokeMath.formatDayFull(SmokeMath.localDate(basket.at, zone))
    val useLines = basket.items.mapNotNull { uses[it.id] }.map { use ->
        if (use.open) "open · ${smokesText(use.smokes)} so far"
        else buildList {
            add("lasted ${PurchaseMath.days(use.days)}")
            add(smokesText(use.smokes))
            use.centsPerSmoke?.let { add("${PurchaseMath.moneyPerSmoke(it)} a smoke") }
        }.joinToString(" · ")
    }
    val detail = (listOf(day) + useLines).joinToString(" · ")
    Column(modifier.clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = if (single) 12.dp else 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = textBase)
                Text(detail, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 2.dp))
            }
            Text(PurchaseMath.money(basket.total), style = figure(18))
        }
        if (!single) {
            Column(Modifier.padding(bottom = 12.dp)) {
                for (p in basket.items) {
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(itemTitle(p), style = textSm.copy(color = Ash.muted), modifier = Modifier.weight(1f))
                        Text(PurchaseMath.money(p.cents), style = textSm.copy(color = Ash.muted, fontFamily = DmMono))
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ash.line))
    }
}

/** One editable line in the sheet. [key] keeps Compose rows stable. */
private class Line(val key: Long, val id: String?, val kind: Kind, price: String, name: String) {
    var price by mutableStateOf(price)
    var name by mutableStateOf(name)
}

/**
 * Bottom sheet to log one shop visit with one or more items (tobacco, papers, filters, other),
 * each with its own price, or to change one.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PurchaseSheet(
    target: SheetTarget,
    existing: List<Purchase>,
    lastOf: (Kind) -> Purchase?,
    onSave: (group: String?, at: Long, lines: List<FormLine>) -> String?,
    onRemove: (String) -> Unit,
    onFinished: (String, Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val group = (target as? SheetTarget.Edit)?.group
    val editing = group != null && existing.isNotEmpty()
    val counter = remember { longArrayOf(0L) }
    fun newLine(kind: Kind): Line {
        val last = lastOf(kind)
        return Line(counter[0]++, null, kind, last?.let { PurchaseMath.priceText(it.cents) } ?: "", last?.name ?: "")
    }
    val lines = remember {
        mutableStateListOf<Line>().apply {
            if (editing) {
                existing.sortedBy { it.kind.ordinal }.forEach {
                    add(Line(counter[0]++, it.id, it.kind, PurchaseMath.priceText(it.cents), it.name))
                }
            } else {
                add(newLine(Kind.TOBACCO))
            }
        }
    }
    var at by rememberSaveable { mutableLongStateOf(existing.minOfOrNull { it.at } ?: System.currentTimeMillis()) }
    var error by remember { mutableStateOf("") }
    var pickDate by remember { mutableStateOf(false) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val total = lines.sumOf { PurchaseMath.parsePrice(it.price) ?: 0L }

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
            Text(
                if (editing) "Change purchase" else "Log a purchase",
                style = textLg.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "One line per item, each with its own price.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )

            for (line in lines) {
                key(line.key) {
                    Column(Modifier.padding(top = 16.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(line.kind.label, style = textSm.copy(fontWeight = FontWeight.Medium))
                            if (lines.size > 1) {
                                IconButton(
                                    onClick = { lines.remove(line); error = "" },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove ${line.kind.label.lowercase()} line",
                                        tint = Ash.muted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Row(
                            Modifier.padding(top = 4.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.weight(1f)) {
                                Field(
                                    value = line.name,
                                    onChange = { line.name = it },
                                    placeholder = when (line.kind) {
                                        Kind.TOBACCO -> "Name, e.g. Golden Virginia 30g"
                                        Kind.PAPERS -> "Name (optional)"
                                        Kind.FILTERS -> "Name (optional)"
                                        Kind.OTHER -> "What, e.g. lighter"
                                    },
                                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    description = "${line.kind.label} name",
                                )
                            }
                            Box(Modifier.width(104.dp)) {
                                Field(
                                    value = line.price,
                                    onChange = { line.price = it; error = "" },
                                    placeholder = "€ 0.00",
                                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    description = "${line.kind.label} price in euros",
                                    mono = true,
                                )
                            }
                        }
                        val existingItem = line.id?.let { id -> existing.firstOrNull { it.id == id } }
                        if (existingItem != null && existingItem.kind == Kind.TOBACCO && line.kind == Kind.TOBACCO) {
                            val fin = existingItem.finishedAt
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (fin != null) "Finished ${whenText(fin, zone)}" else "Not marked finished",
                                    style = textSm.copy(color = Ash.muted),
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    onFinished(existingItem.id, if (fin != null) null else System.currentTimeMillis())
                                    onDismiss()
                                }) {
                                    Text(
                                        if (fin != null) "Mark open" else "Finished it",
                                        style = textSm.copy(fontWeight = FontWeight.Medium),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text("Add an item", style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (k in Kind.entries) {
                    Box(
                        Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(Ash.paper)
                            .border(1.dp, Ash.line, CircleShape)
                            .clickable { lines.add(newLine(k)); error = "" }
                            .padding(horizontal = 14.dp)
                            .semantics { contentDescription = "Add ${k.label.lowercase()}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+ ${k.label}", style = textSm)
                    }
                }
            }

            Label("When")
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Ash.paper)
                    .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
                    .clickable { pickDate = true }
                    .padding(horizontal = 12.dp)
                    .semantics { contentDescription = "Date, ${whenText(at, zone)}. Tap to change." },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(whenText(at, zone), style = textBase)
            }

            Row(
                Modifier.padding(top = 20.dp).fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Total", style = textBase.copy(fontWeight = FontWeight.Medium))
                Text(PurchaseMath.money(total), style = figure(22))
            }

            if (error.isNotEmpty()) {
                Text(
                    error,
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }

            Row(Modifier.padding(top = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editing && group != null) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Ash.line, RoundedCornerShape(12.dp))
                            .clickable { onRemove(group); onDismiss() },
                        contentAlignment = Alignment.Center,
                    ) { Text("Remove", style = textSm.copy(fontWeight = FontWeight.Medium)) }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ash.accent)
                        .clickable {
                            val result = onSave(
                                if (editing) group else null,
                                at,
                                lines.map { FormLine(it.id, it.kind, it.price, it.name) },
                            )
                            if (result == null) onDismiss() else error = result
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (editing) "Save" else "Add purchase",
                        style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium),
                    )
                }
            }
        }
    }

    if (pickDate) {
        val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone)
        val todayUtc = LocalDate.now(zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = local.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
                override fun isSelectableYear(year: Int) = year <= LocalDate.now(zone).year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        // Keep the time of day; if that would be in the future today, use now.
                        val picked = date.atTime(local.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
                        at = minOf(picked, System.currentTimeMillis())
                    }
                    pickDate = false
                }) { Text("OK", style = textSm.copy(fontWeight = FontWeight.Medium)) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel", style = textSm) } },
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
                    selectedYearContainerColor = Ash.accent,
                    selectedYearContentColor = Ash.accentFg,
                ),
            )
        }
    }
}

private fun whenText(at: Long, zone: ZoneId): String {
    val day = SmokeMath.localDate(at, zone)
    val today = LocalDate.now(zone)
    val dayText = when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> SmokeMath.formatDayFull(day)
    }
    return "$dayText, ${SmokeMath.formatClock(at, zone)}"
}

@Composable
private fun Label(text: String) {
    Text(text, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardOptions,
    description: String,
    mono: Boolean = false,
) {
    val style = if (mono) figure(18).copy(letterSpacing = textBase.letterSpacing) else textBase
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = style,
        keyboardOptions = keyboard,
        cursorBrush = SolidColor(Ash.ink),
        modifier = Modifier.semantics { contentDescription = description },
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
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = Ash.faint))
                inner()
            }
        },
    )
}
