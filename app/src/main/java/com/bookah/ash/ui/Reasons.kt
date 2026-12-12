package com.bookah.ash.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.bookah.ash.data.Smoke
import com.bookah.ash.data.SmokeMath
import com.bookah.ash.data.TriggerStats
import java.time.ZoneId

/**
 * "What's going on?" — pick one or more reasons for a smoke and add a note if you like.
 * The smoke is already saved; closing the sheet just leaves it without a reason.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReasonSheet(
    smoke: Smoke,
    suggestions: List<String>,
    justLogged: Boolean,
    onSave: (tags: List<String>, note: String) -> Unit,
    onTurnOff: () -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val chosen = remember { mutableStateListOf<String>().apply { addAll(smoke.tags) } }
    // Chips: suggestions plus any of this smoke's own tags that aren't among them.
    val options = remember { mutableStateListOf<String>().apply { addAll((suggestions + smoke.tags).distinct()) } }
    var note by remember { mutableStateOf(smoke.note) }
    var own by remember { mutableStateOf("") }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun addOwn() {
        val tag = own.trim().replaceFirstChar { it.uppercase() }
        if (tag.isEmpty()) return
        val existing = options.firstOrNull { it.equals(tag, ignoreCase = true) } ?: tag.also { options.add(it) }
        if (existing !in chosen) chosen.add(existing)
        own = ""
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
            Text(
                "What's going on?",
                style = textLg.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (justLogged) "Logged at ${SmokeMath.formatClock(smoke.at, zone)}. Pick any that fit — or just close this."
                else "Smoke at ${SmokeMath.formatWithTime(smoke.at, zone)}.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )

            FlowRow(
                Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (tag in options) {
                    val on = tag in chosen
                    Box(
                        Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (on) Ash.accent else Ash.paper)
                            .border(1.dp, if (on) Ash.accent else Ash.line, CircleShape)
                            .clickable { if (on) chosen.remove(tag) else chosen.add(tag) }
                            .padding(horizontal = 14.dp)
                            .semantics { contentDescription = tag + if (on) ", selected" else "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(tag, style = textSm.copy(color = if (on) Ash.accentFg else Ash.ink))
                    }
                }
            }

            Text("Your own reason", style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SheetField(
                        value = own,
                        onChange = { own = it },
                        placeholder = "e.g. Phone call",
                        description = "Your own reason",
                        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        actions = KeyboardActions(onDone = { addOwn() }),
                    )
                }
                Box(
                    Modifier
                        .padding(start = 8.dp)
                        .width(72.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
                        .clickable(enabled = own.isNotBlank()) { addOwn() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Add", style = textSm.copy(fontWeight = FontWeight.Medium, color = if (own.isBlank()) Ash.faint else Ash.ink))
                }
            }
            Text(
                "It's kept as a reason you can pick next time.",
                style = textSm.copy(color = Ash.faint),
                modifier = Modifier.padding(top = 4.dp),
            )

            Text("Note (optional)", style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            SheetField(
                value = note,
                onChange = { note = it },
                placeholder = "Anything else about this one",
                description = "Note",
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )

            Box(
                Modifier
                    .padding(top = 24.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Ash.accent)
                    .clickable {
                        if (own.isNotBlank()) addOwn()
                        onSave(chosen.toList(), note)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Save", style = textSm.copy(color = Ash.accentFg, fontWeight = FontWeight.Medium))
            }
            if (justLogged) {
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onTurnOff()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Don't ask after logging", style = textSm.copy(color = Ash.muted))
                }
            }
        }
    }
}

@Composable
private fun SheetField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    description: String,
    keyboard: KeyboardOptions,
    actions: KeyboardActions = KeyboardActions.Default,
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

/** "Triggers" on the Smokes tab: which reasons came up most in the last 30 days. */
@Composable
fun TriggersSection(stats: TriggerStats, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            "Triggers",
            style = textSm.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.semantics { heading() },
        )
        if (stats.counts.isEmpty()) {
            Text(
                "Pick a reason when you log a smoke, and the most common ones show up here.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )
            return@Column
        }
        Text(
            "Last 30 days · ${stats.tagged} of ${stats.total} smokes have a reason",
            style = textSm.copy(color = Ash.muted),
            modifier = Modifier.padding(top = 4.dp),
        )
        val peak = stats.counts.first().count
        for (t in stats.counts.take(6)) {
            val share = if (stats.tagged > 0) Math.round(t.count * 100.0 / stats.tagged) else 0
            Column(
                Modifier
                    .padding(top = 12.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${t.tag}: ${t.count} smokes, $share percent of smokes with a reason"
                    },
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(t.tag, style = textSm)
                    Text("${t.count} · $share%", style = textSm.copy(color = Ash.muted, fontFamily = DmMono))
                }
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Ash.mist.copy(alpha = 0.5f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(t.count.toFloat() / peak)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (t == stats.counts.first()) Ash.ink else Ash.mist),
                    )
                }
            }
        }
        if (stats.counts.size > 6) {
            Text(
                "+ ${stats.counts.size - 6} more",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
