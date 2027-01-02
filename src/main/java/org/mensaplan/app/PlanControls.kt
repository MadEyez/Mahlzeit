package org.mensaplan.app

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

internal data class WeekLinks(val previous: LocalDate?, val next: LocalDate?)

internal fun weekLinks(start: LocalDate, online: Boolean, saved: List<LocalDate>) =
    if (online) WeekLinks(start.minusWeeks(1), start.plusWeeks(1))
    else {
        val index = saved.binarySearch(start)
        val next = if (index >= 0) index + 1 else -index - 1
        val previous = if (index >= 0) index - 1 else next - 1
        WeekLinks(saved.getOrNull(previous), saved.getOrNull(next))
    }

@Composable
internal fun WeekBar(start: LocalDate, links: WeekLinks, enabled: Boolean, modifier: Modifier,
                     layout: PlanLayout, onToday: () -> Unit, load: (LocalDate) -> Unit) {
    val last = start.plusDays(6)
    val pattern = if (start.month == last.month) "dd." else "dd.MM."
    val year = if (last.year == today().year) "" else last.label("yyyy")
    val range = start.range().substringBefore(" · ") + " · " + start.label(pattern) + "–" + last.label("dd.MM.") + year
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (layout.stackControls) Text(range, textAlign = TextAlign.Center, style = layout.label)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (layout.stackControls) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp)) {
            WeekArrow("‹", "Vorherige Woche", links.previous, enabled, load)
            if (!layout.stackControls) Text(range, Modifier.weight(1f), textAlign = TextAlign.Center, style = layout.label)
            TextButton(onClick = onToday, enabled = enabled, modifier = Modifier.minimumInteractiveComponentSize(),
                colors = ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Heute", style = layout.label) }
            WeekArrow("›", "Nächste Woche", links.next, enabled, load)
        }
    }
}

@Composable
private fun WeekArrow(symbol: String, description: String, date: LocalDate?, enabled: Boolean, load: (LocalDate) -> Unit) {
    IconButton({ date?.let(load) }, enabled = enabled && date != null,
        modifier = Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).semantics { contentDescription = description }) {
        Text(symbol, fontSize = 30.sp, lineHeight = 32.sp)
    }
}

@Composable
internal fun PlanFilter(label: String, selected: Boolean, layout: PlanLayout, toggle: () -> Unit) {
    FilterChip(selected, toggle, modifier = Modifier.minimumInteractiveComponentSize(), border = null,
        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface, selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
        shape = if (selected) RoundedCornerShape(14.dp) else CircleShape, label = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(selected, enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut()) {
                Text("✓ ", fontWeight = FontWeight.Bold)
            }
            Text(label, style = layout.label, modifier = Modifier.padding(vertical = layout.pillVertical))
        }
    })
}

@Composable
internal fun DemoStudentButton(
    active: Boolean, lockedByDevice: Boolean, enabled: Boolean,
    layout: PlanLayout, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val description = when {
        lockedByDevice -> "Geräte-Schülermodus aktiv"
        active -> "Demo-Schülermodus aktiv, mit Demo-PIN öffnen"
        else -> "Demo-Schülermodus öffnen"
    }
    FilterChip(
        selected = active,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.minimumInteractiveComponentSize().semantics { contentDescription = description },
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            disabledSelectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        shape = if (active) RoundedCornerShape(14.dp) else CircleShape,
        leadingIcon = if (active) {
            { Icon(painterResource(R.drawable.student_lock), null, Modifier.size(18.dp)) }
        } else null,
        label = {
            Text(if (lockedByDevice) "Schülermodus aktiv" else "Schülermodus",
                style = layout.label, modifier = Modifier.padding(vertical = layout.pillVertical))
        }
    )
}

@Composable
internal fun DemoActionChip(
    label: String, description: String, enabled: Boolean,
    layout: PlanLayout, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.minimumInteractiveComponentSize().semantics { contentDescription = description },
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = CircleShape,
        label = { Text(label, style = layout.label, modifier = Modifier.padding(vertical = layout.pillVertical)) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DemoStudentSheet(
    vm: PlanModel, openArchive: () -> Unit, openWidgets: () -> Unit, close: () -> Unit
) {
    var editRights by remember { mutableStateOf(false) }
    var changePin by remember { mutableStateOf(false) }
    var changeMode by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Schülermodus (Demo)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Simulierte PIN und Rechte nur für Mia und Ben. Echter Geräteschutz und Konten bleiben unverändert.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DemoAccount.entries.forEach { entry ->
                val selected = vm.demoAccount == entry
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface
                ) {
                    Row(Modifier.fillMaxWidth()
                        .clickable(enabled = !selected && !vm.busy, onClickLabel = "Demokonto wechseln") {
                            close()
                            vm.switchDemoAccountUnlocked(entry)
                        }.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Initial(entry.label, entry.accent)
                        Column(Modifier.weight(1f)) {
                            Text(if (selected) "Aktives Demokonto" else "Demokonto", style = MaterialTheme.typography.labelMedium)
                            Text("${entry.label} · Offline-Demo", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(if (selected) "✓" else "›", fontSize = if (selected) 20.sp else 24.sp)
                    }
                }
            }
            HorizontalDivider()
            TextButton({ close(); openArchive() }, enabled = !vm.busy) { Text("Archiv") }
            TextButton({ close(); openWidgets() }, enabled = !vm.busy) { Text("Widget-Vorschau") }
            HorizontalDivider()
            if (!vm.student) DirectBookingSwitch(vm)
            Text("Zugriff in der Demo", style = MaterialTheme.typography.titleMedium)
            TextButton({
                if (vm.student) vm.disableStudentMode(close) else changeMode = true
            }, enabled = !vm.busy) {
                Text(when {
                    vm.student -> "Schülermodus deaktivieren"
                    vm.hasPin -> "Schülermodus aktivieren"
                    else -> "PIN festlegen und Schülermodus aktivieren"
                })
            }
            if (vm.hasPin) TextButton({ changePin = true }, enabled = !vm.busy) { Text("PIN ändern") }
            TextButton({ editRights = true }, enabled = !vm.busy) { Text("Rechte im Schülermodus") }
            HorizontalDivider()
            TextButton({ close(); vm.resetDemo() }, enabled = !vm.busy) {
                Text("Demo zurücksetzen", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (editRights) StudentRightsDialog(vm) { editRights = false }
    if (changePin) ChangePinDialog(vm) { changePin = false }
    if (changeMode) StudentPinDialog(vm, accountAccess = false, dismiss = { changeMode = false }, success = close)
}

@Composable
private fun DirectBookingSwitch(vm: PlanModel) {
    val checked = vm.directBooking
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) {
        vm.put("directBooking", it.toString())
    }.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Ohne Sicherheitsabfrage buchen")
            Text(if (vm.sample) "Bestellen, Umbuchen und Stornieren wirken in diesem Demokonto sofort."
                else "Für dieses Konto sind Bestellen, Umbuchen und Stornieren mit einem Tipp verbindlich.",
                style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun StudentRightsDialog(vm: PlanModel, dismiss: () -> Unit) {
    var selected by remember { mutableStateOf(vm.permissions) }
    var attempted by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { if (!vm.busy) dismiss() },
        title = { Text("Rechte im Schülermodus") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (vm.sample) "Gilt nur für Mia und Ben in der Offline-Demo. Buchungen bleiben kostenlos und unverbindlich."
                    else "Gilt für alle Konten in dieser Installation. Bestellungen und Änderungen sind verbindlich und können Kosten verursachen.")
                StudentPermission.entries.forEach { right ->
                    val checked = right in selected
                    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = !vm.busy, role = Role.Checkbox) {
                        selected = if (it) selected + right else selected - right
                    }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked, null, Modifier.padding(end = 12.dp))
                        Text(right.label)
                    }
                }
                Text(if (vm.sample) "Der Demo-Schülermodus bleibt durch die Demo-PIN geschützt."
                    else "Das Kontomenü bleibt PIN-geschützt.")
                if (attempted && vm.notice.isNotEmpty()) Text(vm.notice, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({
                attempted = true
                vm.savePermissions(selected) { dismiss() }
            }, enabled = !vm.busy) {
                Text("Speichern")
            }
        },
        dismissButton = { TextButton(dismiss, enabled = !vm.busy) { Text("Abbrechen") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Accounts(
    vm: PlanModel, openArchive: () -> Unit, startGuide: () -> Unit, close: () -> Unit
) {
    var editRights by remember { mutableStateOf(false) }
    var changePin by remember { mutableStateOf(false) }
    var changeMode by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf(vm.preference("alias")) }
    var logoutAll by remember { mutableStateOf<Boolean?>(null) }
    val others = vm.users.filter { it != vm.user }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Konten", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Initial(vm.headerName, vm.accent)
                    Column(Modifier.weight(1f)) {
                        Text("Aktives Konto", style = MaterialTheme.typography.labelMedium)
                        Text(vm.accountLabel, style = MaterialTheme.typography.titleMedium)
                    }
                    Text("✓", fontSize = 20.sp)
                }
            }
            others.forEach { name ->
                val badge by produceState<AccountBadge?>(null, name) { value = vm.switchBadge(name) }
                Row(Modifier.fillMaxWidth().clickable(enabled = badge != null, onClickLabel = "Konto wechseln") {
                    close()
                    vm.switchTo(name)
                }.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    badge?.let { Initial(it.label, it.accent) }
                        ?: Icon(painterResource(R.drawable.ic_account_circle), null, Modifier.size(38.dp))
                    Text(badge?.label ?: "Konto wird geladen …", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text("›", fontSize = 24.sp)
                }
            }
            OutlinedButton({ close(); vm.loginScreen = true; vm.notice = "" }, Modifier.fillMaxWidth()) {
                Text("+  Weiteres Konto anmelden")
            }
            HorizontalDivider()
            TextButton({ close(); openArchive() }) { Text("Archiv") }
            if (!vm.student) TextButton({ close(); startGuide() }) { Text("Anleitung") }
            HorizontalDivider()
            Text("Einstellungen", style = MaterialTheme.typography.titleMedium)
            if (!vm.student) {
                Text("Kontofarbe", style = MaterialTheme.typography.titleSmall)
                Column(Modifier.selectableGroup()) {
                    for (option in AccountAccent.entries) {
                        val selected = vm.accent == option
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected, role = Role.RadioButton) { vm.chooseAccent(option) }
                            .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Initial(vm.headerName, option, 36.dp)
                            Text(when (option) {
                                AccountAccent.DENIM -> "Denim · Kreis"
                                AccountAccent.PETROL -> "Petrol · Abgerundetes Quadrat"
                                AccountAccent.PLUM -> "Pflaume · Blatt"
                            }, Modifier.weight(1f))
                            RadioButton(selected, onClick = null)
                        }
                    }
                }
                val prices = vm.showPrices
                Row(Modifier.fillMaxWidth().toggleable(prices, role = Role.Switch) {
                    vm.put("prices", it.toString())
                }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Essenspreise anzeigen", Modifier.weight(1f))
                    Switch(checked = prices, onCheckedChange = null)
                }
                DirectBookingSwitch(vm)
            }
            TextButton({ editing = !editing }) { Text(if (editing) "Bearbeitung schließen" else "Anzeigenamen ändern") }
            AnimatedVisibility(editing) {
                Column {
                    OutlinedTextField(alias, { alias = it.take(32) }, Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text("Anzeigename auf diesem Gerät") },
                        supportingText = { Text("Leer lassen für den Namen aus meinIBS.") })
                    Button({ vm.saveAlias(alias.trim()); editing = false },
                        enabled = alias.trim() != vm.preference("alias")) { Text("Speichern") }
                }
            }
            HorizontalDivider()
            Text("Zugriff und Anmeldung", style = MaterialTheme.typography.titleMedium)
            TextButton({
                if (vm.student) vm.disableStudentMode(close) else changeMode = true
            }, enabled = !vm.busy) {
                Text(when {
                    vm.student -> "Schülermodus deaktivieren"
                    vm.hasPin -> "Schülermodus aktivieren"
                    else -> "PIN festlegen und Schülermodus aktivieren"
                })
            }
            if (vm.hasPin) TextButton({ changePin = true }, enabled = !vm.busy) { Text("PIN ändern") }
            TextButton({ editRights = true }, enabled = !vm.busy) { Text("Rechte im Schülermodus") }
            if (vm.remembered) {
                TextButton({ vm.forget(); close() }) { Text("Automatische Anmeldung deaktivieren") }
            } else if (vm.online) {
                TextButton({ close(); vm.loginScreen = true }) { Text("Für automatische Anmeldung erneut anmelden") }
            }
            HorizontalDivider()
            TextButton({ logoutAll = false }) { Text("Aktives Konto abmelden", color = MaterialTheme.colorScheme.error) }
            if (others.isNotEmpty()) TextButton({ logoutAll = true }) { Text("Alle Konten abmelden", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (editRights) StudentRightsDialog(vm) { editRights = false }
    if (changePin) ChangePinDialog(vm) { changePin = false }
    if (changeMode) StudentPinDialog(vm, accountAccess = false, dismiss = { changeMode = false }, success = close)
    logoutAll?.let { all ->
        var erase by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { logoutAll = null },
            title = { Text(if (all) "Alle Konten abmelden?" else "Konto abmelden?") },
            text = { Column {
                if (!all) Text(vm.accountLabel, style = MaterialTheme.typography.titleMedium)
                Text(if (erase) "Anmeldedaten, Archiv und Bewertungen dieses Kontos werden auf diesem Gerät gelöscht."
                    else "Gespeicherte Anmeldedaten werden entfernt. Das Archiv bleibt auf diesem Gerät erhalten.")
                if (!all) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(erase, { erase = it })
                    Text("Auch Pläne und Bewertungen dieses Kontos löschen")
                }
            } },
            confirmButton = { TextButton({ close(); vm.logout(erase, all) }) {
                Text(if (erase) "Löschen und abmelden" else "Abmelden", color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton({ logoutAll = null }) { Text("Abbrechen") } })
    }
}

@Composable
internal fun Initial(label: String, accent: AccountAccent, size: Dp = 38.dp) {
    val colors = accent.colors(LocalDark.current)
    Box(Modifier.size(size).background(colors.container, accent.shape).clearAndSetSemantics { },
        contentAlignment = Alignment.Center) {
        // A decorative monogram stays inside the badge at large system font sizes.
        val font = with(LocalDensity.current) { (size * .5f).toSp() }
        Text(accountInitial(label), color = colors.onContainer, fontFamily = planFont, fontWeight = FontWeight.Black,
            fontSize = font, lineHeight = font, maxLines = 1)
    }
}

internal enum class Appearance(val label: String) {
    SYSTEM("Systemstandard"), LIGHT("Hell"), DARK("Dunkel")
}

@Composable
internal fun AppearanceButton(vm: PlanModel) {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }, Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))) {
        Icon(painterResource(R.drawable.day_night), "Erscheinungsbild ändern")
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Erscheinungsbild") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Text(if (vm.sample) "Gilt für beide Demokonten bis zum Zurücksetzen oder Beenden der Demo."
                    else "Gilt für alle Konten in dieser Installation. Systemstandard folgt dem Design von Android.")
                Spacer(Modifier.height(12.dp))
                Appearance.entries.forEach { option ->
                    val selected = vm.appearance == option
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected, role = Role.RadioButton) { vm.chooseAppearance(option) },
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected, onClick = null)
                        Spacer(Modifier.width(14.dp))
                        Text(option.label)
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text("Fertig") } }
    )
}
