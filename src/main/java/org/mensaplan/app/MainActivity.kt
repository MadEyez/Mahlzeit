package org.mensaplan.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.core.content.edit
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val model by viewModels<PlanModel>()
    private var widgetJob: Job? = null
    private fun openWidget(request: Intent) {
        val id = request.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        if (id > 0) {
            widgetJob?.cancel()
            widgetJob = lifecycleScope.launch { model.openWidget(id) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openWidget(intent)
    }

    override fun onPause() {
        model.lockStudentAccess()
        if (!isChangingConfigurations) model.confirm = null
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openWidget(intent)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        enableEdgeToEdge()
        setContent {
            val dark = when (model.appearance) {
                Appearance.SYSTEM -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MahlzeitTheme(dark, if (model.loginScreen) AccountAccent.DENIM else model.accent) {
                val prefs = remember { getSharedPreferences("guide", MODE_PRIVATE) }
                val section = when {
                    model.loginScreen -> "login"
                    model.sample -> "demo"
                    else -> "plan"
                }
                var step by rememberSaveable(section) {
                    mutableIntStateOf(if (prefs.getBoolean(section, false)) -1 else 0)
                }
                val guide = remember(section, step, model.week, model.live, model.revision, model.busy) {
                    Tour(if (model.student) -1 else step, model) { next ->
                        step = next
                        if (next < 0) prefs.edit { putBoolean(section, true) }
                    }
                }
                val confirmations = remember { SnackbarHostState() }
                model.bookingConfirmation?.let { confirmation ->
                    LaunchedEffect(confirmation) {
                        confirmations.showSnackbar(confirmation.message)
                        model.dismissConfirmation(confirmation)
                    }
                }
                Scaffold(snackbarHost = { SnackbarHost(confirmations) }) { padding ->
                    BoxWithConstraints(Modifier.padding(padding).imePadding().fillMaxSize()) {
                        val scale = LocalDensity.current.fontScale
                        val layout = remember(maxWidth, maxHeight, scale) { PlanLayout(maxWidth, maxHeight, scale) }
                        Column(Modifier.fillMaxSize().padding(horizontal = if (model.loginScreen) 14.dp else layout.margin)) {
                            Box(Modifier.fillMaxWidth().height(4.dp)) {
                                if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            if (model.progress.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(model.progress, Modifier.weight(1f))
                                TextButton({ model.stop = true }) { Text("Anhalten") }
                            }
                            if (model.notice.isNotEmpty()) Text(model.notice, Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.primary)
                            if (model.loginScreen) Login(model, guide) else key(model.account, model.demoAccount, model.demoReset) { Plan(model, guide, layout) }
                        }
                    }
                    if (!model.student && !model.busy && !model.setup && model.reconfigureWidget == null) TourOverlay(guide)
                    model.reconfigureWidget?.let { widgetId ->
                        if (!model.student) {
                            val manager = AppWidgetManager.getInstance(this@MainActivity)
                            val configurable = manager.getAppWidgetInfo(widgetId)?.provider in listOf(
                                ComponentName(this@MainActivity, TodayWidget::class.java),
                                ComponentName(this@MainActivity, DaysWidget::class.java)
                            )
                            AlertDialog(
                                onDismissRequest = model::dismissWidgetReconfigure,
                                title = { Text("Beispielwidget neu einrichten") },
                                text = {
                                    Text("Dieses Widget zeigt nur feste Beispieldaten und gehört zu keinem eigenen Konto. " +
                                        if (configurable) "Wähle ein eigenes Konto für das Widget oder entferne es vom Startbildschirm."
                                        else "Bitte richte das Widget auf dem Startbildschirm neu ein oder entferne es.",
                                        Modifier.verticalScroll(rememberScrollState()))
                                },
                                confirmButton = {
                                    if (configurable) {
                                        Button({
                                            model.dismissWidgetReconfigure(clearNotice = true)
                                            startActivity(Intent(this@MainActivity, WidgetSetup::class.java)
                                                .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                                                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                                        }) { Text("Konto wählen") }
                                    } else {
                                        TextButton(model::dismissWidgetReconfigure) { Text("Verstanden") }
                                    }
                                },
                                dismissButton = if (configurable) {
                                    { TextButton(model::dismissWidgetReconfigure) { Text("Schließen") } }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Login(vm: PlanModel, guide: Tour) {
    var user by remember { mutableStateOf("") }
    var keep by remember { mutableStateOf(false) }
    var pass by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    LaunchedEffect(guide.step) { if (guide.step >= 0) scroll.scrollTo(0) }
    Column(Modifier.verticalScroll(scroll).padding(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // The adaptive foreground includes transparent space for launcher masks.
            Box(Modifier.size(76.dp).scale(1.45f)) {
                Image(painterResource(R.drawable.lunch), null, Modifier.fillMaxSize())
            }
            Column {
                Text("Mahlzeit!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("Inoffizielle App für meinIBS", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("Mahlzeit ist ein unabhängiges Open-Source-Projekt. Zur Anmeldung sendet die App Benutzername und Passwort direkt an meinIBS. Pläne mit Bestellungen und Guthaben bleiben auf diesem Gerät gespeichert.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (vm.users.isEmpty()) FilledTonalButton(
            { vm.demoMode() }, Modifier.tip(guide, Tip.Demo).fillMaxWidth().heightIn(min = 48.dp),
            enabled = !vm.busy
        ) { Text("Offline-Demo ansehen", textAlign = TextAlign.Center) }
        val fieldShape = RoundedCornerShape(14.dp)
        OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth().tip(guide, Tip.Login), label = { Text("Benutzername") },
            singleLine = true, shape = fieldShape)
        OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text("Passwort") },
            singleLine = true, shape = fieldShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation())
        Row(Modifier.tip(guide, Tip.Keep), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(keep, { keep = it }, enabled = !vm.busy)
            Text("Angemeldet bleiben")
        }
        if (keep) Text("Mahlzeit speichert deine Zugangsdaten verschlüsselt und sendet sie bei Bedarf erneut an meinIBS, auch beim App-Start. Nur auf deinem eigenen Gerät aktivieren.",
            style = MaterialTheme.typography.bodySmall)
        Button({ vm.login(user, pass, keep); pass = "" }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = user.isNotBlank() && pass.isNotEmpty() && !vm.busy) { Text("Bei meinIBS anmelden") }
        if (vm.active) OutlinedButton({ vm.loginScreen = false; vm.notice = "" }, enabled = !vm.busy) {
            Text("Zurück zum Plan")
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (!vm.student) TextButton({ guide.move(0) }) { Text("Anleitung") }
            PrivacyButton()
            Text(BuildConfig.VERSION_NAME, Modifier.padding(vertical = 16.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PrivacyButton() {
    var open by remember { mutableStateOf(false) }
    TextButton({ open = true }) { Text("Datenschutz") }
    if (open) PrivacyDialog { open = false }
}

@Composable
private fun PrivacyDialog(onClose: () -> Unit) {
    val assets = LocalContext.current.assets
    val lines = remember(assets) {
        assets.open("PRIVACY.md").bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(lines.first().removePrefix("# ")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (line in lines.drop(1)) {
                    when {
                        line.startsWith("## ") -> Text(line.drop(3), style = MaterialTheme.typography.titleMedium)
                        line.startsWith("- ") -> Text("• " + line.drop(2))
                        else -> Text(line)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Schließen") } }
    )
}

internal fun LocalDate.label(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, Locale.GERMANY))
internal fun LocalDate.range() = "KW " + get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + " · " +
    label("dd.MM.") + " – " + plusDays(6).label("dd.MM.yyyy")

@Composable
private fun Plan(vm: PlanModel, guide: Tour, layout: PlanLayout) {
    // A completed PIN check may only open the menu in the same foreground session.
    val access = vm.accessGeneration
    var archive by remember(access) { mutableStateOf(false) }
    var demoImport by remember(access) { mutableStateOf(false) }
    var widgetPreview by remember(access) { mutableStateOf(false) }
    var accounts by remember(vm.student, access) { mutableStateOf(false) }
    var askPin by remember(access) { mutableStateOf(false) }
    fun openAccounts() {
        if (vm.sample && vm.deviceLocked) return
        if (vm.student) askPin = true else accounts = true
    }
    val week = vm.week
    val booked = vm.preference("booked") == "true"
    val weekdays = vm.visibleWeekdays()
    var chooseDays by rememberSaveable { mutableStateOf(false) }
    if (chooseDays) WeekdayDialog(weekdays, { chooseDays = false }) { selected ->
        vm.put("weekdays", encodeWeekdays(selected))
        chooseDays = false
    }
    val dates = vm.dates()
    val free = !vm.busy
    val shortName = vm.headerName
    val showPrices = vm.showPrices
    val showBalance = vm.allows(StudentPermission.BALANCE)
    val accountLabel = vm.accountLabel
    val accountInfo: @Composable (Modifier) -> Unit = { modifier ->
        val balance = if (showBalance) {
            val amount = week?.balance?.replace(" €", "\u00a0€") ?: "unbekannt"
            (if (layout.stackMeal) "\n" else " · ") + "Guthaben $amount"
        } else ""
        Text((if (vm.sample) "Demo · " else "") + shortName + balance, modifier.tip(guide, Tip.Balance).semantics {
            contentDescription = accountLabel + balance
        }, style = layout.label)
    }
    val title: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.tip(guide, Tip.Account).heightIn(min = 48.dp)
            .clickable(enabled = free && !vm.sample, onClickLabel = "Konten öffnen") { openAccounts() },
            verticalArrangement = Arrangement.Center) {
            Text("Mahlzeit!", style = layout.title)
            if (!layout.stackControls) accountInfo(Modifier.padding(top = 3.dp))
        }
    }
    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = layout.headerInset), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            title(Modifier.weight(1f))
            if (vm.allows(StudentPermission.THEME)) AppearanceButton(vm)
            if (vm.sample && layout.compactHeader) {
                IconButton(vm::exitDemo, enabled = free, modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))) {
                    Icon(painterResource(R.drawable.close_demo), "Demo beenden")
                }
            } else if (vm.sample) {
                TextButton(vm::exitDemo, enabled = free, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text("Demo beenden")
                }
            } else {
                val student = vm.student
                Box(Modifier.tip(guide, Tip.Student).semantics {
                    contentDescription = if (student) "Konto öffnen, Schülermodus aktiv" else "Konto öffnen"
                }.clickable(enabled = free, role = Role.Button) { openAccounts() }) {
                    Initial(shortName, vm.accent, layout.avatar)
                    if (vm.student) {
                        Icon(painterResource(R.drawable.student_lock), null, Modifier.align(Alignment.BottomEnd)
                            .background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp).size(16.dp))
                    }
                }
            }
        }
        if (layout.stackControls) accountInfo(Modifier.padding(horizontal = layout.headerInset)
            .fillMaxWidth().minimumInteractiveComponentSize()
            .clickable(enabled = free && !vm.sample, onClickLabel = "Konten öffnen") { openAccounts() })
    }
    if (!layout.scrollHeader) {
        header()
        Spacer(Modifier.height(layout.cardGap))
    }
    val selected = week?.let { LocalDate.parse(it.start) } ?: initialWeek(today())
    val adjacent = weekLinks(selected, vm.online, dates)
    val pages = listOfNotNull(adjacent.previous, selected, adjacent.next)
    val center = pages.indexOf(selected)
    key(selected, adjacent) {
        val pager = rememberPagerState(initialPage = center) { pages.size }
        val scope = rememberCoroutineScope()
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.collect { index ->
                if (index != center) {
                    vm.load(pages[index])
                    snapshotFlow { vm.busy }.first { !it }
                    if (vm.week?.start != pages[index].toString()) pager.animateScrollToPage(center)
                }
            }
        }
        HorizontalPager(pager, Modifier.fillMaxSize(), pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top, userScrollEnabled = free) { index ->
            val start = pages[index]
            val active = index == center
            val source = if (active) week else key(start) {
                produceState<Week?>(null, dates) { value = vm.cached(start) }.value
            }
            val page = remember(source, vm.student, vm.permissions) {
                if (vm.student) source?.studentView(vm.permissions) else source
            }
            val enabled = active && free && !pager.isScrollInProgress
            val list = rememberLazyListState()
            val tour = guide.takeIf { active && !vm.student }
            val currentDay = today().toString()
            val highlight = source?.day(currentDay).orEmpty().any {
                !it.placeholder && source != null && source.showMeal(it, booked, vm.sample)
            }
            val days = page?.meals.orEmpty().groupBy { it.date }.filterKeys {
                LocalDate.parse(it).dayOfWeek in weekdays
            }.toSortedMap(compareBy<String> { !highlight || it != currentDay }.thenBy { it })
            val hidden = remember(page, weekdays) { page?.hiddenOrderDates(weekdays).orEmpty() }
            LaunchedEffect(tour) {
                val tip = tour?.current ?: return@LaunchedEffect
                if (layout.scrollHeader && tip in listOf(Tip.Account, Tip.Balance, Tip.Student, Tip.DemoAccounts, Tip.DemoStudent, Tip.DemoArchive, Tip.DemoWidgets)) {
                    list.scrollToItem(0)
                    return@LaunchedEffect
                }
                val date = when (tip) {
                    Tip.Icon, Tip.Heart -> tour.dish?.date
                    Tip.Order -> tour.order?.date
                    else -> null
                }
                val item = days.keys.indexOf(date) + 1
                if (list.layoutInfo.visibleItemsInfo.none { it.index == item }) list.scrollToItem(item)
            }
            val links = weekLinks(start, vm.online, dates)
            LazyColumn(state = list, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(layout.cardGap),
                contentPadding = PaddingValues(
                    top = if (layout.scrollHeader) layout.cardGap else 0.dp,
                    bottom = layout.cardGap
                )) {
                item {
                    if (layout.scrollHeader) {
                        header()
                        Spacer(Modifier.height(layout.cardGap))
                    }
                    if (vm.sample) {
                        val student = vm.student
                        val deviceLocked = vm.deviceLocked
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!student) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.tip(tour, Tip.DemoAccounts)) {
                                    DemoAccount.entries.forEach { account ->
                                        PlanFilter(account.label, vm.demoAccount == account, layout) {
                                            if (enabled) vm.switchDemoAccount(account)
                                        }
                                    }
                                }
                                PlanFilter("Preise", showPrices, layout) {
                                    if (enabled) vm.put("prices", (!showPrices).toString())
                                }
                            }
                            DemoStudentButton(
                                active = student,
                                lockedByDevice = deviceLocked,
                                enabled = enabled && !deviceLocked,
                                layout = layout,
                                modifier = Modifier.tip(tour, Tip.DemoStudent)
                            ) { openAccounts() }
                            if (!student) {
                                DemoActionChip("Archiv", "Demo-Archiv öffnen", enabled, layout,
                                    Modifier.tip(tour, Tip.DemoArchive)) { archive = true }
                            }
                            DemoActionChip("Widgets", "Widget-Vorschau öffnen", enabled, layout,
                                Modifier.tip(tour, Tip.DemoWidgets)) { widgetPreview = true }
                        }
                    }
                    val weekTip = if (!vm.sample && tour?.current == Tip.Widget) Tip.Widget else Tip.Week
                    val homeWeek = if (vm.sample) DemoPlan.currentStart else monday(today())
                    WeekBar(start, links, enabled, Modifier.tip(tour, weekTip), layout, { vm.load(homeWeek) }) { target ->
                        scope.launch { pager.animateScrollToPage(pages.indexOf(target)) }
                    }
                    if (vm.sample && DemoPlan.isArchive(start)) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                "Demo-Archiv · Vergangene Woche (nur zum Ansehen)",
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        FlowRow(Modifier.tip(tour, Tip.Filter), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PlanFilter("Nur gebucht", booked, layout) { vm.put("booked", (!booked).toString()) }
                            val filtered = weekdays.size < DayOfWeek.entries.size
                            PlanFilter(if (filtered) "Wochentage (${weekdays.size}/7)" else "Wochentage", filtered, layout) {
                                chooseDays = true
                            }
                        }
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End) {
                            page?.let {
                                Text(planTime(it.stamp, vm.compactWeekTime(start, active)), Modifier.weight(1f, fill = false),
                                    textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = planFont, style = MaterialTheme.typography.bodySmall)
                            }
                            if (vm.online || vm.sample) {
                                IconButton({ vm.load(start) }, enabled = enabled,
                                    modifier = Modifier.tip(tour, Tip.Refresh),
                                    colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary)) {
                                    Icon(painterResource(R.drawable.refresh), contentDescription = "Aktualisieren")
                                }
                            } else {
                                TextButton({ vm.loginScreen = true }, enabled = enabled) {
                                    Text("Anmelden", style = layout.label)
                                }
                            }
                        }
                    }
                    if (!vm.sample && page != null) PlanAgeWarning(page, vm.online)
                    if (page != null && page.uncertainDays.isNotEmpty()) {
                        val datesText = page.uncertainDays.sorted().joinToString { LocalDate.parse(it).label("dd.MM.") }
                        Text("Bestellstatus am $datesText unklar. Bitte vor weiteren Änderungen im Portal prüfen.",
                            color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                    if (hidden.isNotEmpty()) {
                        val datesText = hidden.joinToString { it.label("EE dd.MM.") }
                        TextButton({ chooseDays = true }, enabled = enabled) {
                            Text("Bestellungen an ausgeblendeten Tagen: $datesText · Filter ändern")
                        }
                    }
                }
                if (!active && page == null) item { Text("Woche wird beim Wechsel geladen …") }
                if (days.isEmpty() && page != null && free) item { Text("Keine Menüs sichtbar. Filter oder Woche prüfen.") }
                itemsIndexed(days.keys.toList(), key = { _, date -> date }) { position, date ->
                    val day = LocalDate.parse(date)
                    val plan = requireNotNull(page)
                    val uncertain = date in plan.uncertainDays
                    val rows = days.getValue(date)
                    // Student mode clears ordering flags, so check availability on the original rows.
                    val lines = source?.day(date).orEmpty().filter {
                        source != null && source.showMeal(it, booked, vm.sample)
                    }.map { it.line }
                    val visible = rows.filter { it.line in lines }
                    val closed = visible.isEmpty() && rows.any {
                        it.reason.contains("geschlossen", true) || it.message.contains("geschlossen", true)
                    }
                    val todayMeals = visible.filter { date == currentDay && !it.placeholder }
                        .sortedByDescending { it.booked || it.delivered }
                    val rest = visible - todayMeals.toSet()
                    val messages = rows.map { it.message }.filter { it.isNotBlank() }.distinct()
                    val style = MaterialTheme.colorScheme
                    val dark = LocalDark.current
                    val offset = if (highlight && days.firstKey() == currentDay) 1 else 0
                    Column(Modifier.fillMaxWidth().animateItem(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (uncertain && visible.isNotEmpty() && visible.none { it.booked || it.delivered }) {
                            Text(day.label("EE dd.MM.") + " · Bestellstatus unklar",
                                color = style.error, fontWeight = FontWeight.Bold)
                        } else if (date in plan.savedDays) {
                            Text(day.label("EE dd.MM.") + " · " + planTime(plan.dayStamp(date), false),
                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        if (todayMeals.isNotEmpty()) {
                            val choosingMeal = todayMeals.none { it.booked || it.delivered }
                            Surface(color = vm.accent.colors(dark).today, contentColor = Color.White,
                                shape = RoundedCornerShape(layout.largeCorner, layout.largeCorner, layout.largeCorner, layout.smallCorner)) {
                                Column(Modifier.fillMaxWidth().padding(layout.inset), verticalArrangement = Arrangement.spacedBy(layout.cardGap)) {
                                    if (choosingMeal) Text("Heute gibt’s · " + day.label("dd.MM."), style = layout.weekday)
                                    todayMeals.forEachIndexed { index, meal ->
                                        if (index > 0) HorizontalDivider(color = Color.White.copy(alpha = .3f))
                                        Dish(vm, plan, meal, source,
                                            active, tour, showPrices, index, layout, todayCard = true)
                                    }
                                    messages.forEach { Text(it) }
                                }
                            }
                        }
                        if (closed) {
                            val note = messages.ifEmpty { listOf(if (vm.sample && date == "2026-05-01")
                                "Tag der Arbeit · Mensa geschlossen" else "Mensa geschlossen") }
                            Text(day.label("EE, dd.MM.") + " · " + note.joinToString(" · "),
                                Modifier.fillMaxWidth().background(Mahlzeit.accentOrange(dark), RoundedCornerShape(40.dp))
                                    .padding(horizontal = 24.dp, vertical = 18.dp),
                                color = Mahlzeit.onOrange, fontWeight = FontWeight.ExtraBold)
                        } else if (rest.isNotEmpty() || visible.isEmpty()) {
                            val shape = if ((position - offset) % 2 == 0) RoundedCornerShape(layout.smallCorner, layout.largeCorner, layout.smallCorner, layout.smallCorner)
                                else RoundedCornerShape(layout.largeCorner, layout.smallCorner, layout.smallCorner, layout.smallCorner)
                            Surface(color = style.surface, shape = shape) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = layout.inset, vertical = layout.actionGap),
                                    verticalArrangement = Arrangement.spacedBy(layout.rowGap)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(day.label("dd"), Modifier.alignByBaseline(), color = style.primary,
                                            style = layout.date)
                                        Text(day.label("EEEE"), Modifier.alignByBaseline(), style = layout.weekday)
                                    }
                                    if (todayMeals.isEmpty()) messages.forEach { Text(it) }
                                    if (visible.isEmpty()) Text(when {
                                        uncertain -> "Bestellstatus unklar"
                                        booked -> "Keine Bestellung"
                                        else -> "Kein Essen buchbar"
                                    })
                                    rest.forEachIndexed { index, meal ->
                                        if (index > 0) HorizontalDivider(color = style.background, thickness = 2.dp)
                                        if (meal.placeholder) Text(when {
                                            uncertain -> "Status unklar"
                                            meal.delivered -> "Essen geliefert"
                                            else -> "Essen gebucht"
                                        })
                                        else Dish(vm, plan, meal, source,
                                            active, tour, showPrices, position - offset + index, layout)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (vm.sample && !vm.student) TextButton({ guide.move(0) }) { Text("Anleitung") }
                        PrivacyButton()
                    }
                }
                item { Text(stringResource(R.string.app_name) + " " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ") · Inoffiziell",
                    style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
    if (archive) AlertDialog(onDismissRequest = { archive = false },
        title = { Text(if (vm.sample) "Demo-Archiv" else "Gespeicherte Wochen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.sample) {
                    Text(
                        "Synthetische Beispielwochen für ${vm.headerName}. Vergangene Wochen sind schreibgeschützt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LazyColumn(Modifier.heightIn(max = 350.dp)) {
                    if (dates.isEmpty()) item { Text("Noch keine Wochen gespeichert.") }
                    items(dates.asReversed()) { date ->
                        val label = if (vm.sample && DemoPlan.isArchive(date)) "Archiv · ${date.range()}" else date.range()
                        TextButton({ vm.openArchive(date); archive = false }) { Text(label) }
                    }
                }
            }
        }, confirmButton = {
            if (!vm.student && vm.sample && DemoPlan.importStart !in dates) {
                TextButton({ archive = false; demoImport = true }) { Text("Import testen") }
            } else if (!vm.student && !vm.sample) {
                TextButton({ archive = false; vm.setup = true }, enabled = vm.online) { Text("Archiv importieren") }
            }
        }, dismissButton = { TextButton({ archive = false }) { Text("Schließen") } })
    if (demoImport && vm.sample && !vm.student && free) {
        DemoImport(vm, dates, close = { demoImport = false; archive = true }) { first ->
            demoImport = false
            vm.importDemoWeeks(first)
        }
    }
    if (!vm.student && vm.setup && free && vm.online) Import(vm)
    if (askPin) StudentPinDialog(vm, accountAccess = true, dismiss = { askPin = false }) {
        askPin = false
        accounts = true
    }
    if (accounts) {
        if (vm.sample) DemoStudentSheet(vm, openArchive = { archive = true }, openWidgets = { widgetPreview = true }) { accounts = false }
        else Accounts(vm, openArchive = { archive = true }, startGuide = { guide.move(0) }) { accounts = false }
    }
    if (widgetPreview && vm.sample) DemoWidgetPreviewSheet(vm, layout) { widgetPreview = false }
    vm.confirm?.let { meal ->
        val action = vm.allowedAction(meal) ?: return@let
        val old = week?.day(meal.date)?.firstOrNull { it.booked && it != meal }
        AlertDialog(onDismissRequest = { vm.confirm = null }, containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(action.label + "?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Initial(shortName, vm.accent)
                    Text("Konto: $accountLabel", style = MaterialTheme.typography.titleMedium)
                }
                Text(LocalDate.parse(meal.date).label("EEEE, dd.MM.yyyy"))
                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                old?.let {
                    Text("Bisher", style = MaterialTheme.typography.labelLarge)
                    Text(it.display)
                    if (showPrices) MealPrice(it)
                    Spacer(Modifier.height(12.dp))
                    Text("Neu", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text(meal.display, style = MaterialTheme.typography.titleMedium)
                if (showPrices) MealPrice(meal)
                MealBadges(meal)
                Spacer(Modifier.height(14.dp))
                Text(if (vm.sample) "Nur zum Ausprobieren. Es wird nichts an meinIBS gesendet und es entstehen keine Kosten."
                    else "Die Änderung wird verbindlich an meinIBS gesendet.")
            } },
            confirmButton = {
                Button(vm::submit, enabled = free) {
                    Text(if (vm.sample) "In der Demo bestätigen" else "Verbindlich bestätigen")
                }
            },
            dismissButton = { TextButton({ vm.confirm = null }) { Text("Abbrechen") } })
    }
    vm.icons?.let { meal ->
        IconPickerDialog(vm, meal) { vm.icons = null }
    }
}

@Composable
private fun IconPickerDialog(vm: PlanModel, meal: Meal, dismiss: () -> Unit) {
    var query by remember(meal.key) { mutableStateOf("") }
    val match = remember(meal.title, meal.placeholder) { meal.dishMatch }
    val base = remember(meal.title, meal.placeholder) { meal.baseKey.takeIf { it.isNotEmpty() && it != meal.key }.orEmpty() }
    val exactSaved = vm.preference("icon:" + meal.key)
    val baseSaved = if (base.isNotEmpty()) vm.preference("icon:base:$base") else ""
    val activeIcon = meal.resolveIcon(vm::preference)
    var applyToBase by remember(meal.key) { mutableStateOf(exactSaved.isEmpty() && baseSaved.isNotEmpty()) }
    val suggested = remember(match, activeIcon) {
        buildList {
            if (activeIcon != match.icon && activeIcon != "plate") add(activeIcon)
            addAll(match.candidates.map { it.icon }.filter { it != "plate" })
        }.distinct().take(3)
    }
    val filtered = remember(query) { if (query.isBlank()) emptyList() else searchIcons(query) }
    val mealTitle = remember(meal.title) { meal.display.substringBefore('\n').removeSuffix(",") }
    val baseLabel = remember(base) { base.replaceFirstChar { it.uppercase() } }

    fun choose(icon: String) {
        if (applyToBase && base.isNotEmpty()) {
            vm.put("icon:base:$base", icon)
            if (exactSaved.isNotEmpty()) vm.put("icon:" + meal.key, "")
        } else {
            vm.put("icon:" + meal.key, icon)
        }
        dismiss()
    }

    fun resetAutomatic() {
        if (exactSaved.isNotEmpty()) vm.put("icon:" + meal.key, "")
        if (base.isNotEmpty() && baseSaved.isNotEmpty()) vm.put("icon:base:$base", "")
        dismiss()
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Symbol wählen")
                if (mealTitle.isNotBlank()) {
                    Text(mealTitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(40) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Suchen, z. B. Nudeln, Fisch …") },
                    trailingIcon = if (query.isNotEmpty()) {
                        { TextButton({ query = "" }) { Text("×", fontSize = 18.sp) } }
                    } else null,
                    shape = RoundedCornerShape(12.dp)
                )
                if (base.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(applyToBase, role = Role.Checkbox) { applyToBase = it }
                            .heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(applyToBase, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Auch für ähnliche „$baseLabel“-Gerichte merken",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (query.isNotBlank()) {
                        if (filtered.isEmpty()) {
                            item {
                                Text("Kein passendes Symbol gefunden.",
                                    Modifier.padding(vertical = 12.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(filtered.chunked(3)) { row ->
                                IconPickerRow(row, activeIcon, match.icon, ::choose)
                            }
                        }
                    } else {
                        if (suggested.isNotEmpty()) {
                            item {
                                Text("Vorschläge", style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            item { IconPickerRow(suggested, activeIcon, match.icon, ::choose) }
                            item { HorizontalDivider(Modifier.padding(vertical = 4.dp)) }
                        }
                        for ((category, symbols) in categories) {
                            item {
                                Text(category, style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                            }
                            items(symbols.chunked(3)) { row ->
                                IconPickerRow(row, activeIcon, match.icon, ::choose)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(::resetAutomatic) { Text("Automatisch") } },
        dismissButton = { TextButton(dismiss) { Text("Abbrechen") } }
    )
}

@Composable
private fun IconPickerRow(icons: List<String>, activeIcon: String, automaticIcon: String, onChoose: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        icons.forEach { icon ->
            val selected = icon == activeIcon
            val isAuto = icon == automaticIcon
            val label = iconLabel(icon)
            Surface(
                onClick = { onChoose(icon) },
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = if (selected) "$label, ausgewählt" else label
                },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    else if (isAuto) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    else null
            ) {
                Column(
                    Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        DishIcon(icon, if (icon in illustrations) 44.dp else 36.dp)
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        repeat(3 - icons.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun DemoImport(vm: PlanModel, dates: List<LocalDate>, close: () -> Unit, start: (LocalDate) -> Unit) {
    val choices = DemoPlan.importDates.filterNot { it in dates }
    var first by rememberSaveable { mutableStateOf(DemoPlan.importStart) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Archivimport testen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ergänze das Archiv von ${vm.headerName} ab der gewählten Woche. Die Beispiele bleiben bis zum Ende der Demo im Speicher. Es gibt keine Verbindung zu meinIBS.")
                for (date in choices.asReversed()) {
                    Row(Modifier.fillMaxWidth().selectable(first == date, role = Role.RadioButton) { first = date }
                        .minimumInteractiveComponentSize(), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = first == date, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text("Ab ${date.range()}")
                    }
                }
                Text(if (choices.count { it >= first } == 1) "1 neue Woche" else "2 neue Wochen")
            }
        },
        confirmButton = { Button({ start(first) }, enabled = first in choices) { Text("Offline importieren") } },
        dismissButton = { TextButton(close) { Text("Abbrechen") } }
    )
}

@Composable
private fun Import(vm: PlanModel) {
    var first by remember { mutableStateOf(vm.first) }
    val date = runCatching { LocalDate.parse(first) }.getOrNull()
    val valid = date != null && date.year in 1900..9999 && date < monday(today())
    AlertDialog(onDismissRequest = vm::skip, title = { Text("Archiv einrichten") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Vergangene Wochen direkt von meinIBS laden und lokal speichern. Du kannst den Import anhalten und im Archiv fortsetzen.")
            OutlinedTextField(first, { first = it }, label = { Text("Ab Datum (JJJJ-MM-TT)") }, singleLine = true, isError = !valid)
            if (valid) Text(archiveWeeks(date!!, monday(today())).size.toString() + " Wochen bis letzte Woche")
        } }, confirmButton = { Button({ vm.importFrom(date!!) }, enabled = valid) { Text("Importieren") } },
        dismissButton = { TextButton(vm::skip) { Text("Später") } })
}

private fun planTime(stamp: Long, compact: Boolean): String {
    if (stamp <= 0) return "Stand unbekannt"
    val time = Instant.ofEpochMilli(stamp).atZone(berlin)
    return if (compact) time.format(DateTimeFormatter.ofPattern("dd.MM.\nHH:mm"))
    else "Gespeichert " + time.format(DateTimeFormatter.ofPattern("dd.MM. · HH:mm"))
}

@Composable
private fun PlanAgeWarning(page: Week, online: Boolean) {
    val oldest = page.oldestStamp
    if (oldest <= 0) return
    var stale by remember(oldest) { mutableStateOf(page.isStale(System.currentTimeMillis())) }
    LaunchedEffect(oldest) {
        while (!stale) {
            val remaining = oldest + planMaxAge - System.currentTimeMillis()
            kotlinx.coroutines.delay(remaining.coerceIn(1L, 60_000L))
            stale = page.isStale(System.currentTimeMillis())
        }
    }
    if (stale) Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
        val action = if (online) "Bitte aktualisieren." else "Zum Aktualisieren anmelden."
        val warning = if (page.savedDays.isEmpty()) "Dieser Plan ist mindestens 48 Stunden alt."
            else "Teile dieses Plans sind mindestens 48 Stunden alt."
        Text("$warning $action", Modifier.padding(10.dp),
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun Dish(vm: PlanModel, plan: Week, meal: Meal, source: Week?, active: Boolean, tour: Tour?, showPrices: Boolean,
    index: Int, layout: PlanLayout, todayCard: Boolean = false) {
    val ordered = meal.booked || meal.delivered
    val featured = todayCard && ordered
    val rating = vm.preference("rating:" + meal.key)
    val original = source?.day(meal.date)?.singleOrNull { it.line == meal.line }
    val action = if (active && original != null) vm.allowedAction(original) else null
    val slot = action ?: original?.let { vm.actionPlaceholder(source, it, active) }
    val dark = LocalDark.current
    val stacked = featured && layout.stackMeal
    val picture: @Composable () -> Unit = {
        val size = when {
            stacked -> 88.dp
            featured -> layout.todayImage
            else -> layout.image
        }
        val shape = if (featured) todayBadge else CircleShape
        Box(Modifier.size(size)
                .background(if (featured) Mahlzeit.rosette(dark) else Mahlzeit.dishColor(index, dark), shape)
                .tip(tour?.takeIf { it.dish === meal }, Tip.Icon)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = size / 2),
                    enabled = vm.allows(StudentPermission.ICON),
                    onClickLabel = "Symbol ändern"
                ) { vm.icons = meal },
                contentAlignment = Alignment.Center) {
            val icon = meal.resolveIcon(vm::preference)
            val scale = if (icon in illustrations) .94f else .72f
            DishIcon(icon, size * scale)
        }
    }
    val heartButton: @Composable () -> Unit = {
        Box(Modifier.size(48.dp)
            .tip(tour?.takeIf { it.dish === meal }, Tip.Heart)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 22.dp),
                enabled = !meal.placeholder && vm.allows(StudentPermission.RATE),
                role = androidx.compose.ui.semantics.Role.Button
            ) {
                vm.put("rating:" + meal.key, when (rating) { "+" -> "-"; "-" -> ""; else -> "+" })
            }.semantics {
                contentDescription = when (rating) { "+" -> "Lieblingsgericht"; "-" -> "Mag ich nicht"; else -> "Neutral" }
            }, contentAlignment = Alignment.Center) {
            AnimatedContent(rating, transitionSpec = {
                (scaleIn(tween(170), initialScale = 0.62f) + fadeIn(tween(140))) togetherWith
                    (scaleOut(tween(100), targetScale = 0.8f) + fadeOut(tween(90)))
            }, label = "Bewertung") { state ->
                val drawable = when (state) {
                    "+" -> R.drawable.heart_favorite
                    "-" -> R.drawable.thumb_down
                    else -> R.drawable.heart_neutral
                }
                val iconSize = if (featured) layout.todayHeart else layout.heart
                Box(Modifier.padding(2.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(drawable), null, Modifier.offset(y = 1.5.dp).size(iconSize),
                        tint = Color(if (dark || todayCard) 0x55132034 else 0x40132034))
                    Icon(painterResource(drawable), null, Modifier.size(iconSize),
                        tint = Mahlzeit.ratingTint(state, dark, todayCard))
                }
            }
        }
    }
    val display = meal.display
    val description: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(display.substringBefore('\n').removeSuffix(","),
                style = if (featured) layout.todayMeal else layout.meal)
            if ('\n' in display) Text(display.substringAfter('\n'), style = layout.side)
        }
    }
    val price = meal.price?.takeIf { showPrices && it.isNotBlank() }?.replace(" €", "\u00a0€")
    val dishPicture: @Composable () -> Unit = {
        Box(Modifier.padding(end = if (featured) 0.dp else layout.rowGap)) {
            picture()
            MenuSymbols(meal, Modifier.align(Alignment.BottomStart).offset(
                x = if (featured) (-16).dp else (-19).dp, y = if (featured) 12.dp else 15.dp))
            Box(Modifier.align(Alignment.TopEnd).offset(x = if (featured) 16.dp else 21.dp,
                y = if (stacked) (-18).dp else (-15).dp)) {
                heartButton()
            }
        }
    }
    val actionButton: @Composable () -> Unit = {
        if (slot != null) {
            // Measure the exact label, including price, font scaling and line breaks in the FlowRow.
            val label: @Composable () -> Unit = {
                Box(Modifier.padding(horizontal = if (todayCard) layout.pillPadding else layout.inset,
                    vertical = layout.pillVertical), contentAlignment = Alignment.Center) {
                    Text(slot.buttonLabel(price), style = layout.label, textAlign = TextAlign.Center)
                }
            }
            if (action == null) {
                Box(Modifier.clearAndSetSemantics {}.minimumInteractiveComponentSize()
                    .background(LocalContentColor.current.copy(alpha = .12f), CircleShape)) {
                    CompositionLocalProvider(LocalContentColor provides Color.Transparent) { label() }
                }
            } else {
                Surface(onClick = {
                    if (original != null) vm.requestBooking(original, action)
                }, modifier = Modifier.tip(tour?.takeIf { it.order === meal }, Tip.Order).minimumInteractiveComponentSize(),
                    enabled = !vm.busy, shape = CircleShape,
                    color = if (todayCard) Color.White else MaterialTheme.colorScheme.primary,
                    contentColor = if (todayCard) vm.accent.colors(dark).today else MaterialTheme.colorScheme.onPrimary,
                    content = label)
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (featured) 8.dp else layout.rowGap)) {
            if (!featured) dishPicture()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(layout.labelGap)) {
                if (featured) Text("Heute gibt’s · " + LocalDate.parse(meal.date).label("dd.MM."),
                    style = layout.label)
                if (!stacked) description()
            }
            if (featured) dishPicture()
        }
        if (stacked) {
            Spacer(Modifier.height(layout.labelGap))
            description()
        }
        if (ordered || slot != null || price != null) {
            Spacer(Modifier.height(if (slot != null) layout.cardGap else layout.actionGap))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (ordered) {
                    val status = plan.orderStatus(meal)
                    val uncertain = meal.date in plan.uncertainDays
                    val count = meal.quantity?.takeIf { it > 1 }?.let { " × $it" }.orEmpty()
                    val cost = if (price != null) " · $price" else ""
                    Text(status + count + cost, Modifier.align(Alignment.CenterVertically)
                        .background(if (uncertain) Mahlzeit.accentOrange(dark) else Mahlzeit.bookedBg(dark), CircleShape)
                        .padding(horizontal = layout.pillPadding, vertical = layout.pillVertical),
                        style = layout.label,
                        color = if (uncertain) Mahlzeit.onOrange else Mahlzeit.onBooked)
                } else if (price != null && slot == null) {
                    Text(price, Modifier.align(Alignment.CenterVertically), style = layout.label)
                }
                Spacer(Modifier.weight(1f))
                actionButton()
            }
        }
    }
    if (meal.reason.isNotEmpty() && meal.reason != "Bestellung geliefert")
        Text(meal.reason, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun DishIcon(icon: String, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val image = illustrations[icon]
    if (image == null) {
        val symbolSize = with(LocalDensity.current) { (size * .72f).toSp() }
        Text(icon, fontSize = symbolSize, lineHeight = symbolSize, style = shadowedEmoji(size * .045f))
    } else {
        Artwork(image.first, image.second, size)
    }
}

@Composable
private fun Artwork(drawable: Int, description: String?, size: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { (size / .85f).roundToPx() }
    val bitmap = remember(context, drawable, pixels) { context.dishArtwork(drawable, pixels).asImageBitmap() }
    Image(bitmap, description, Modifier.requiredSize(size / .85f))
}

@Composable
private fun MenuLabelRow(label: MenuLabel) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Artwork(label.drawable, null, 20.dp)
        Text(label.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun shadowedEmoji(radius: androidx.compose.ui.unit.Dp): androidx.compose.ui.text.TextStyle {
    val px = with(LocalDensity.current) { radius.toPx() }
    return LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(
        Color(0xB8132034), androidx.compose.ui.geometry.Offset(0f, px * .6f), px * 1.35f))
}

@Composable
private fun MealPrice(meal: Meal) {
    meal.price?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MealBadges(meal: Meal) {
    val labels = meal.menuLabels
    if (labels.isEmpty()) return
    Surface(
        modifier = Modifier.padding(top = 4.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
        contentColor = MaterialTheme.colorScheme.tertiary
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEach { MenuLabelRow(it) }
        }
    }
}

@Composable
private fun MenuSymbols(meal: Meal, modifier: Modifier) {
    val badges = meal.menuLabels
    if (badges.isEmpty()) return
    val badgeSize = if (badges.size > 2) 20.dp else 26.dp
    var expanded by remember(meal.title) { mutableStateOf(false) }
    Box(modifier) {
        Column(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = false, radius = 18.dp),
            onClickLabel = "Menükennzeichen anzeigen",
            role = androidx.compose.ui.semantics.Role.Button
        ) { expanded = true }
            .semantics { contentDescription = badges.joinToString { it.title } },
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (badges.size > 2) Box(Modifier.size(badgeSize)
                .shadow(2.dp, CircleShape, ambientColor = Color(0xFF132034), spotColor = Color(0xFF132034))
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center) {
                Text("+${badges.size - 2}", color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            badges.take(2).asReversed().forEach { label ->
                Box(Modifier.size(badgeSize), contentAlignment = Alignment.Center) {
                    Artwork(label.drawable, null, badgeSize * .874f)
                }
            }
        }
        if (expanded) Popup(
            alignment = Alignment.TopStart,
            offset = IntOffset(with(LocalDensity.current) { 30.dp.roundToPx() },
                with(LocalDensity.current) { (-4).dp.roundToPx() }),
            onDismissRequest = { expanded = false },
            properties = PopupProperties(focusable = true)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shadowElevation = 4.dp
            ) {
                Column(Modifier.widthIn(max = 260.dp).verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    badges.forEach { MenuLabelRow(it) }
                    Text("Zutaten und Allergene im Original bei meinIBS prüfen.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
