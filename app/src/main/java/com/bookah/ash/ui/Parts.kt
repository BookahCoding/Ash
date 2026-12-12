package com.bookah.ash.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bookah.ash.data.DayBar
import com.bookah.ash.data.SmokeMath
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Bars per day. Today in ink, other days in mist. Tap a bar for its date and count. */
@Composable
fun DayChart(
    series: List<DayBar>,
    modifier: Modifier = Modifier,
    valueText: (Int) -> String = { it.toString() },
    tooltip: (DayBar) -> String = { "${it.full} · ${it.count} ${if (it.count == 1) "smoke" else "smokes"}" },
    description: String? = null,
    targets: List<Int?>? = null,
) {
    val peak = maxOf(1, series.maxOfOrNull { it.count } ?: 0, targets?.filterNotNull()?.maxOrNull() ?: 0)
    val today = series.firstOrNull { it.isToday }?.count ?: 0
    val total = series.sumOf { it.count }
    val avg = SmokeMath.formatAvg(if (series.isEmpty()) 0.0 else total.toDouble() / series.size)
    val label = description ?: "Smokes per day. Today $today. Average $avg."
    val step = if (series.size > 14) 5 else if (series.size > 7) 2 else 1
    var selected by remember(series.size) { mutableIntStateOf(-1) }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = Outfit, fontSize = 11.sp, color = Ash.muted)
    val density = LocalDensity.current

    Column(
        modifier.semantics { contentDescription = label },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(144.dp)) {
            val widthPx = constraints.maxWidth.toFloat()
            val band = if (series.isEmpty()) 0f else widthPx / series.size
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .pointerInput(series) {
                        detectTapGestures { pos ->
                            if (band <= 0f) return@detectTapGestures
                            val index = (pos.x / band).toInt().coerceIn(0, series.lastIndex)
                            selected = if (selected == index) -1 else index
                        }
                    },
            ) {
                drawBars(series, peak, band, selected, measurer, labelStyle, valueText, targets)
            }
            val sel = series.getOrNull(selected)
            if (sel != null) {
                val centerX = band * selected + band / 2
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                x = (centerX - with(density) { 70.dp.toPx() })
                                    .coerceIn(0f, maxOf(0f, widthPx - with(density) { 140.dp.toPx() }))
                                    .roundToInt(),
                                y = 0,
                            )
                        }
                        .clip(RoundedCornerShape(6.dp))
                        .background(Ash.card)
                        .border(1.dp, Ash.line, RoundedCornerShape(6.dp))
                        .clickable { selected = -1 }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(
                        tooltip(sel),
                        style = textSm.copy(fontSize = 13.sp),
                        maxLines = 1,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            series.forEachIndexed { index, day ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (index % step == 0) {
                        Text(
                            day.label,
                            style = textSm.copy(color = if (day.isToday) Ash.ink else Ash.muted),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(unbounded = true),
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBars(
    series: List<DayBar>,
    peak: Int,
    band: Float,
    selected: Int,
    measurer: androidx.compose.ui.text.TextMeasurer,
    labelStyle: TextStyle,
    valueText: (Int) -> String,
    targets: List<Int?>?,
) {
    val top = 18.dp.toPx()
    val chartH = size.height - top
    val barW = minOf(22.dp.toPx(), band * 0.8f)
    val radius = 4.dp.toPx()
    series.forEachIndexed { i, day ->
        val cx = band * i + band / 2
        if (i == selected) {
            drawRect(Ash.mist.copy(alpha = 0.45f), Offset(band * i, 0f), Size(band, size.height))
        }
        if (day.count > 0) {
            val h = chartH * day.count / peak
            val left = cx - barW / 2
            val y = size.height - h
            val color = if (day.isToday) Ash.ink else Ash.mist
            drawTopRounded(left, y, barW, h, minOf(radius, h), color)
            val layout = measurer.measure(valueText(day.count), labelStyle)
            drawText(
                layout,
                topLeft = Offset(cx - layout.size.width / 2f, y - layout.size.height - 2.dp.toPx()),
            )
        }
    }
    // Plan limits: a short ink tick per day at the limit's height.
    targets?.forEachIndexed { i, t ->
        if (t == null || i >= series.size) return@forEachIndexed
        val y = size.height - chartH * t / peak
        drawLine(
            Ash.accent,
            Offset(band * i + band * 0.12f, y),
            Offset(band * (i + 1) - band * 0.12f, y),
            1.5.dp.toPx(),
        )
    }
    drawLine(Ash.line, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
}

private fun DrawScope.drawTopRounded(left: Float, top: Float, w: Float, h: Float, r: Float, color: Color) {
    val path = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = left, top = top, right = left + w, bottom = top + h,
                topLeftCornerRadius = CornerRadius(r, r),
                topRightCornerRadius = CornerRadius(r, r),
                bottomLeftCornerRadius = CornerRadius.Zero,
                bottomRightCornerRadius = CornerRadius.Zero,
            ),
        )
    }
    drawPath(path, color)
}

/** "Add time": pick a past date and time and log it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTimeForm(nowMs: Long, onSubmit: (Long) -> String?) {
    val zone = ZoneId.systemDefault()
    var picked by rememberSaveable { mutableLongStateOf(nowMs - nowMs % 60_000) }
    var error by rememberSaveable { mutableStateOf("") }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val pickedDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(picked), zone)

    Column(Modifier.padding(top = 8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Ash.card)
                .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
                .clickable { showDate = true }
                .padding(horizontal = 12.dp)
                .semantics { contentDescription = "Date and time, ${formatPick(picked, zone)}. Tap to change." },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(formatPick(picked, zone), style = textBase)
        }
        if (error.isNotEmpty()) {
            Text(
                error,
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Ash.card)
                .border(1.dp, Ash.line, RoundedCornerShape(12.dp))
                .clickable { error = onSubmit(picked) ?: "" },
            contentAlignment = Alignment.Center,
        ) {
            Text("Add this time", style = textSm.copy(fontWeight = FontWeight.Medium))
        }
    }

    if (showDate) {
        // The Material date picker works in UTC midnight millis.
        val todayUtc = LocalDate.now(zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = pickedDt.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
                override fun isSelectableYear(year: Int) = year <= LocalDate.now(zone).year
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        picked = date.atTime(pickedDt.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
                    }
                    showDate = false
                    showTime = true
                }) { Text("Next", style = textSm.copy(fontWeight = FontWeight.Medium)) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text("Cancel", style = textSm) }
            },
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

    if (showTime) {
        val state = rememberTimePickerState(
            initialHour = pickedDt.hour,
            initialMinute = pickedDt.minute,
            is24Hour = true,
        )
        BasicAlertDialog(onDismissRequest = { showTime = false }) {
            Surface(shape = RoundedCornerShape(28.dp), color = Ash.card) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Time",
                        style = textSm.copy(color = Ash.muted),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    )
                    TimePicker(
                        state = state,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = Ash.paper,
                            selectorColor = Ash.accent,
                            timeSelectorSelectedContainerColor = Ash.mist,
                            timeSelectorSelectedContentColor = Ash.ink,
                            timeSelectorUnselectedContainerColor = Ash.paper,
                            timeSelectorUnselectedContentColor = Ash.ink,
                        ),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showTime = false }) { Text("Cancel", style = textSm) }
                        TextButton(onClick = {
                            picked = pickedDt.toLocalDate()
                                .atTime(LocalTime.of(state.hour, state.minute))
                                .atZone(zone).toInstant().toEpochMilli()
                            error = ""
                            showTime = false
                        }) { Text("OK", style = textSm.copy(fontWeight = FontWeight.Medium)) }
                    }
                }
            }
        }
    }
}

/** Version and "Check for updates" against the latest GitHub release. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<com.bookah.ash.data.UpdateResult.Available?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun open(url: String) {
        try {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)),
            )
        } catch (e: Exception) {
            status = "No browser found to open the download."
        }
    }

    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = Ash.card,
            modifier = Modifier.widthIn(max = 384.dp).border(1.dp, Ash.line, RoundedCornerShape(32.dp)),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("Ash", style = textLg.copy(fontWeight = FontWeight.Medium))
                Text(
                    "Version ${com.bookah.ash.BuildConfig.VERSION_NAME}. Your log stays on this phone.",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (status.isNotEmpty()) {
                    Text(
                        status,
                        style = textSm,
                        modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Row(Modifier.padding(top = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Ash.card)
                            .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Text("Close", style = textSm.copy(fontWeight = FontWeight.Medium)) }
                    val pending = update
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Ash.accent)
                            .clickable(enabled = !busy) {
                                if (pending != null) {
                                    open(pending.apkUrl)
                                    return@clickable
                                }
                                busy = true
                                status = "Checking…"
                                scope.launch {
                                    when (val r = com.bookah.ash.data.UpdateChecker.check(com.bookah.ash.BuildConfig.VERSION_CODE)) {
                                        is com.bookah.ash.data.UpdateResult.Available -> {
                                            update = r
                                            status = "Version ${r.version} is available. Download it, then open the file to update. Your log is kept."
                                        }
                                        com.bookah.ash.data.UpdateResult.UpToDate -> status = "You have the latest version."
                                        is com.bookah.ash.data.UpdateResult.Failed -> status = r.message
                                    }
                                    busy = false
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (pending != null) "Download" else "Check for updates",
                            style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = Ash.card,
            modifier = Modifier.widthIn(max = 384.dp).border(1.dp, Ash.line, RoundedCornerShape(32.dp)),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("Clear history?", style = textLg.copy(fontWeight = FontWeight.Medium))
                Text(
                    "This deletes every smoke and purchase stored on this phone.",
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 8.dp),
                )
                Row(Modifier.padding(top = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Ash.card)
                            .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Text("Cancel", style = textSm.copy(fontWeight = FontWeight.Medium)) }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Ash.accent)
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Clear history", style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium))
                    }
                }
            }
        }
    }
}
