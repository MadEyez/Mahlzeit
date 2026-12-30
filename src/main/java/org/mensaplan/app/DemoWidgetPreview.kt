package org.mensaplan.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DemoWidgetPreviewSheet(vm: PlanModel, layout: PlanLayout, close: () -> Unit) {
    val accounts = vm.demoWidgetAccounts()
    if (accounts.isEmpty()) return
    var selected by remember(accounts, vm.demoAccount) {
        mutableStateOf(vm.demoAccount?.takeIf { it in accounts } ?: accounts.first())
    }
    val dark = LocalDark.current
    val todayDays = vm.demoWidgetDays(selected, wide = false)
    val twoDays = vm.demoWidgetDays(selected, wide = true)

    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Widget-Vorschau (Demo)",
                style = if (layout.stackMeal) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
            Text(
                if (vm.student)
                    "Im Schülermodus ist nur das aktive Konto sichtbar. Preise, Guthaben und freie Portalhinweise bleiben verborgen. Echte Widgets werden nicht verändert."
                else
                    "Vorschau beider Startbildschirm-Größen mit Beispieldaten. Preise, Guthaben und freie Portalhinweise bleiben verborgen. Echte Widgets werden nicht verändert.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (accounts.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Konto für die Vorschau", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        accounts.forEach { entry ->
                            MahlzeitTheme(dark, entry.accent) {
                                val chosen = selected == entry
                                FilterChip(
                                    selected = chosen,
                                    onClick = { selected = entry },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                    border = null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = if (chosen) RoundedCornerShape(14.dp) else androidx.compose.foundation.shape.CircleShape,
                                    label = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (chosen) Text("✓ ", fontWeight = FontWeight.Bold)
                                            Text(entry.label, style = layout.label, modifier = Modifier.padding(vertical = layout.pillVertical))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Initial(selected.label, selected.accent, 30.dp)
                    Text("${selected.label} · aktives Konto", style = MaterialTheme.typography.titleSmall)
                }
            }

            todayDays.entries.firstOrNull()?.let { (_, day) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.widget_today), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    WidgetPreviewBackdrop(dark) {
                        TodayWidgetCard(selected, day, dark)
                    }
                }
            }

            if (twoDays.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.widget_days), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    WidgetPreviewBackdrop(dark) {
                        DaysWidgetCard(selected, twoDays, dark)
                    }
                }
            }

            Text(
                "Hier siehst du Änderungen sofort. Ohne eingerichtetes Konto kannst du auf dem Startbildschirm unter „Widgets → ${stringResource(R.string.app_name)}“ ein Widget mit festen Beispieldaten wählen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(close) { Text("Schließen") }
            }
        }
    }
}

@Composable
private fun WidgetPreviewBackdrop(dark: Boolean, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .background(if (dark) Color(0xFF0E1622) else Color(0xFFDCE7F5), RoundedCornerShape(28.dp))
            .padding(12.dp)
    ) {
        content()
    }
}

@Composable
private fun TodayWidgetCard(account: DemoAccount, day: WidgetDay, dark: Boolean) {
    val scheme = Mahlzeit.scheme(account.accent, dark)
    val statusColor = if (day.uncertain) Mahlzeit.warningText(dark) else if (day.booked) scheme.tertiary else scheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = if (dark) Color(0xFF1B2736) else Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, if (dark) Color(0xFF2B3B52) else Color(0xFFE1EAF5))
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            val stacked = maxWidth < 250.dp || LocalDensity.current.fontScale >= 1.4f
            if (stacked) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Initial(account.label, account.accent, 34.dp)
                        Text(
                            "Heute · ${account.label}",
                            Modifier.weight(1f),
                            color = scheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (day.icon.isNotEmpty()) {
                            WidgetPreviewArtwork(day.icon, bookedToday = day.booked, size = 48.dp, dark = dark)
                        }
                    }
                    Text(
                        day.title,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        day.status,
                        color = statusColor,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Initial(account.label, account.accent, 36.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Heute · ${account.label}",
                            color = scheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            day.title,
                            color = scheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            day.status,
                            color = statusColor,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (day.icon.isNotEmpty()) {
                        WidgetPreviewArtwork(day.icon, bookedToday = day.booked, size = 56.dp, dark = dark)
                    }
                }
            }
        }
    }
}

@Composable
private fun DaysWidgetCard(account: DemoAccount, days: Map<LocalDate, WidgetDay>, dark: Boolean) {
    val scheme = Mahlzeit.scheme(account.accent, dark)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = if (dark) Color(0xFF1B2736) else Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, if (dark) Color(0xFF2B3B52) else Color(0xFFE1EAF5))
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            val stacked = maxWidth < 250.dp || LocalDensity.current.fontScale >= 1.5f
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Initial(account.label, account.accent, 22.dp)
                    Text(
                        account.label,
                        color = scheme.primary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (stacked) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        days.entries.forEachIndexed { index, (date, day) ->
                            if (index > 0) HorizontalDivider(color = Color(0x447D95AC))
                            WidgetDayColumn(index, date, day, scheme, dark, Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.Top) {
                        days.entries.forEachIndexed { index, (date, day) ->
                            if (index > 0) {
                                Box(
                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        .width(1.dp).fillMaxHeight().background(Color(0x447D95AC))
                                )
                            }
                            WidgetDayColumn(index, date, day, scheme, dark, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetDayColumn(
    index: Int, date: LocalDate, day: WidgetDay,
    scheme: ColorScheme, dark: Boolean, modifier: Modifier
) {
    val label = (if (index == 0) "Heute" else "Morgen") + " · " + date.label("dd.MM.")
    val statusColor = if (day.uncertain) Mahlzeit.warningText(dark) else if (day.booked) scheme.tertiary else scheme.primary
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            label,
            color = scheme.primary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
        if (day.icon.isNotEmpty()) {
            WidgetPreviewArtwork(day.icon, bookedToday = index == 0 && day.booked, size = 84.dp, dark = dark)
        }
        Text(
            day.title,
            color = scheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            day.status,
            color = statusColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WidgetPreviewArtwork(icon: String, bookedToday: Boolean, size: Dp, dark: Boolean) {
    val image = illustrations[icon]
    val badge = if (bookedToday) Mahlzeit.rosette(dark) else null
    if (image != null) {
        val context = LocalContext.current
        val pixels = with(LocalDensity.current) { size.roundToPx() }
        val bitmap = remember(context, image.first, pixels, badge) {
            context.dishArtwork(image.first, pixels, badge).asImageBitmap()
        }
        Image(bitmap, image.second, Modifier.size(size))
    } else {
        val symbolSize = with(LocalDensity.current) { (size * .58f).toSp() }
        Box(
            Modifier.size(size).let { if (badge != null) it.background(badge, todayBadge) else it },
            contentAlignment = Alignment.Center
        ) {
            Text(icon, fontSize = symbolSize, lineHeight = symbolSize)
        }
    }
}
