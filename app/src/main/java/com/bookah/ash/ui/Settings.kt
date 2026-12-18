package com.bookah.ash.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookah.ash.data.ExportFormat
import com.bookah.ash.data.SmokeMath
import java.time.ZoneId

private val DAY_END = listOf(21, 22, 23, 0, 1, 2)

private val EVERY = listOf(0 to "Off", 1 to "Daily", 7 to "Weekly", 30 to "Monthly")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(vm: AshViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val askReason by vm.askReason.collectAsStateWithLifecycle()
    val export by vm.export.collectAsStateWithLifecycle()
    val exporting by vm.exporting.collectAsStateWithLifecycle()
    val quitLine by vm.quitLine.collectAsStateWithLifecycle()
    val dayEndHour by vm.dayEndHour.collectAsStateWithLifecycle()
    var quitLineText by remember { mutableStateOf(quitLine) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (e: SecurityException) {
                // Some providers don't offer lasting access; the export will then report it.
            }
            // Let go of the previous folder's permission.
            export.folder?.takeIf { it != uri }?.let { old ->
                try {
                    context.contentResolver.releasePersistableUriPermission(old, flags)
                } catch (e: SecurityException) {
                }
            }
            val name = DocumentFile.fromTreeUri(context, uri)?.name
            vm.updateExport {
                it.copy(folder = uri, folderName = name, everyDays = if (it.everyDays == 0) 7 else it.everyDays, lastError = null)
            }
        }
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
                .padding(bottom = 16.dp),
        ) {
            Text("Settings", style = textLg.copy(fontWeight = FontWeight.Medium), modifier = Modifier.semantics { heading() })

            SwitchRow(
                title = "Ask what's going on",
                detail = "After you log a smoke, offer reasons like coffee or stress so you can see your triggers.",
                checked = askReason,
                onChange = { vm.setAskReason(it) },
            )

            Text(
                "My day ends around",
                style = textSm.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(top = 28.dp).semantics { heading() },
            )
            Text(
                "With a plan, Ash spreads the smokes you have left evenly until this time, and works it out again after every smoke.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            Chips(DAY_END.map { "%02d:00".format(it) }, DAY_END.indexOf(dayEndHour).coerceAtLeast(0)) { i ->
                vm.setDayEndHour(DAY_END[i])
            }

            Text(
                "Quit line",
                style = textSm.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(top = 28.dp).semantics { heading() },
            )
            Text(
                "Free phone support from a quit line raises your chances. Add your country's number and the " +
                    "craving helper shows a Call button. In Greece it's 1142.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )
            BasicTextField(
                value = quitLineText,
                onValueChange = {
                    quitLineText = it.filter { c -> c.isDigit() || c in "+ -()" }.take(20)
                    vm.setQuitLine(quitLineText)
                },
                singleLine = true,
                textStyle = textBase,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                cursorBrush = SolidColor(Ash.ink),
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().semantics { contentDescription = "Quit line number" },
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
                        if (quitLineText.isEmpty()) Text("Phone number", style = textBase.copy(color = Ash.faint))
                        inner()
                    }
                },
            )

            Text(
                "Export",
                style = textSm.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(top = 28.dp).semantics { heading() },
            )
            Text(
                "Saves your smokes and purchases as files in a folder you choose, on a schedule. " +
                    "For Nextcloud: install the Nextcloud app, then in the folder picker open the menu (☰) " +
                    "and pick your Nextcloud account and folder. Any other cloud app or a folder on the phone works too.",
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 4.dp),
            )

            SubLabel("Folder")
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Ash.paper)
                    .border(1.dp, Ash.line, RoundedCornerShape(8.dp))
                    .clickable { pickFolder.launch(export.folder) }
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .semantics { contentDescription = "Export folder, ${export.folderName ?: "none chosen"}. Tap to choose." },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    export.folderName ?: "Choose a folder",
                    style = textBase.copy(color = if (export.folder == null) Ash.faint else Ash.ink),
                )
            }

            SubLabel("How often")
            Chips(EVERY.map { it.second }, EVERY.indexOfFirst { it.first == export.everyDays }.coerceAtLeast(0)) { i ->
                vm.updateExport { it.copy(everyDays = EVERY[i].first) }
            }
            if (export.everyDays > 0 && export.folder == null) {
                Text("Choose a folder to start.", style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 6.dp))
            }

            SubLabel("Format")
            Chips(ExportFormat.entries.map { it.label }, export.format.ordinal) { i ->
                vm.updateExport { it.copy(format = ExportFormat.entries[i]) }
            }
            Text(
                when (export.format) {
                    ExportFormat.JSON -> "One file with everything — best for backup."
                    ExportFormat.CSV -> "Spreadsheet files: a day-by-day summary with your plan limit, every smoke, and purchases."
                    ExportFormat.BOTH -> "A JSON backup plus spreadsheets: day-by-day summary with plan limits, smokes, purchases."
                },
                style = textSm.copy(color = Ash.muted),
                modifier = Modifier.padding(top = 6.dp),
            )

            SwitchRow(
                title = "Keep every export",
                detail = if (export.keepAll) "New dated files each time, e.g. ash-export-2026-12-12.json."
                else "Replaces the same files each time (ash-export.json).",
                checked = export.keepAll,
                onChange = { on -> vm.updateExport { it.copy(keepAll = on) } },
            )

            Box(
                Modifier
                    .padding(top = 20.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (export.folder != null) Ash.accent else Ash.mist)
                    .clickable(enabled = export.folder != null && !exporting) { vm.exportNow() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (exporting) "Exporting…" else "Export now",
                    style = textSm.copy(
                        color = if (export.folder != null) Ash.accentFg else Ash.muted,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
            val zone = ZoneId.systemDefault()
            val status = when {
                export.lastError != null -> export.lastError
                export.lastAt != null -> "Last export: ${SmokeMath.formatWithTime(export.lastAt!!, zone)}."
                else -> null
            }
            status?.let {
                Text(
                    it,
                    style = textSm.copy(color = Ash.muted),
                    modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (export.everyDays > 0 && export.folder != null) {
                Text(
                    "Android runs scheduled exports when it suits the battery, so the time can drift a little.",
                    style = textSm.copy(color = Ash.faint),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SubLabel(text: String) {
    Text(text, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .padding(top = 20.dp)
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = textBase)
            Text(detail, style = textSm.copy(color = Ash.muted), modifier = Modifier.padding(top = 2.dp))
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ash.accentFg,
                checkedTrackColor = Ash.accent,
                uncheckedThumbColor = Ash.faint,
                uncheckedTrackColor = Ash.paper,
                uncheckedBorderColor = Ash.line,
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(if (on) Ash.accent else Ash.paper)
                    .border(1.dp, if (on) Ash.accent else Ash.line, CircleShape)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 16.dp)
                    .semantics { contentDescription = label + if (on) ", selected" else "" },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = textSm.copy(color = if (on) Ash.accentFg else Ash.ink))
            }
        }
    }
}
