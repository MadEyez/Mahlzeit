package org.mensaplan.app

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.WorkerThread
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*

internal data class WidgetDay(val title: String, val status: String, val icon: String = "",
                              val booked: Boolean = false, val stale: Boolean = false,
                              val unknownTime: Boolean = false, val lastKnown: Boolean = false,
                              val uncertain: Boolean = false, val example: Boolean = false,
                              val reconfigure: Boolean = false)

internal fun widgetDay(week: Week?, date: LocalDate, now: Long, icon: (String) -> String): WidgetDay {
    if (week == null) return WidgetDay("Kein Plan", "App öffnen")
    val key = date.toString()
    val rows = week.day(key)
    val uncertain = key in week.uncertainDays
    val orders = rows.filter { it.booked || it.delivered }
    val meal = orders.firstOrNull()
    val title = when {
        meal == null && uncertain -> "Buchung prüfen"
        meal == null && rows.none { it.open && !it.placeholder } -> "Kein Angebot"
        meal == null -> "Keine Bestellung"
        meal.placeholder -> "Mittagessen"
        else -> meal.display.replace('\n', ' ')
    }
    val suffix = if (orders.size > 1) " +${orders.size - 1}" else ""
    val status = when {
        uncertain -> "Status unklar"
        meal == null -> "Zum Plan"
        else -> week.orderStatus(meal) + suffix
    }
    val symbol = meal?.resolveIcon { key -> icon(key.removePrefix("icon:")) }.orEmpty()
    return WidgetDay(title, status, symbol, booked = !uncertain && orders.isNotEmpty(),
        stale = week.isStale(now, key), unknownTime = week.dayStamp(key) <= 0,
        lastKnown = uncertain || key in week.savedDays, uncertain = uncertain)
}

private val Context.settings get() = getSharedPreferences("settings", Context.MODE_PRIVATE)
private val Context.widgets get() = getSharedPreferences("widgets", Context.MODE_PRIVATE)

internal fun orderedWidgetAccounts(last: String?, student: Boolean, known: Set<String>): List<String> {
    val allowed = widgetAccounts(last, student, known)
    return buildList {
        if (last != null && last in allowed) add(last)
        addAll(allowed.filter { it != last }.sorted())
    }
}

// The launcher can start before the app has finished a pending sign-out.
private fun Context.accounts(): Set<String> {
    val allowed = widgetAccounts(settings.getString("last", null),
        settings.getBoolean("student", false), widgets.getStringSet("accounts", null).orEmpty())
    return when (val blocked = LoginVault(this).pendingLogout) {
        null -> allowed
        ALL_ACCOUNTS -> emptySet()
        else -> allowed - blocked
    }
}

@WorkerThread
private fun Context.accountLabel(store: PlanStore, count: Int = accounts().size): String {
    val alias = store.preference("alias")
    if (alias.isBlank()) return if (count == 1) getString(R.string.app_name) else "Konto ${store.id.take(6).uppercase()}"
    return if (settings.getBoolean("student", false)) studentAccountLabel(alias, store.id) else alias
}

internal fun Context.registerWidgetAccount(account: String) {
    val known = widgets.getStringSet("accounts", null).orEmpty()
    if (account !in known) widgets.edit { putStringSet("accounts", known + account) }
}

@WorkerThread
internal fun Context.removeWidgetAccount(account: String?, all: Boolean): Boolean {
    val known = widgets.getStringSet("accounts", null).orEmpty()
    val remaining = if (all) emptySet() else known - setOfNotNull(account)
    if (!widgets.commitChecked({ putStringSet("accounts", remaining) },
            { putStringSet("accounts", known) })) return false
    releaseAccent(account, all)
    refreshWidgets()
    return true
}

// Example selections live only on the widget ID. They never enter the real account index.
private const val examplePrefix = "example:"
private fun Context.widgetSelection(id: Int) = widgets.getString("id:$id", null)

internal fun Context.widgetAccount(id: Int) = widgetSelection(id)?.takeIf {
    !it.startsWith(examplePrefix) && it in accounts()
}

internal fun Context.selectedExampleWidget(id: Int): DemoAccount? {
    val selection = widgetSelection(id) ?: return null
    return DemoAccount.entries.firstOrNull { selection == examplePrefix + it.name }
}

internal fun Context.exampleWidget(id: Int): DemoAccount? {
    if (settings.getBoolean("student", false) || accounts().isNotEmpty()) return null
    return selectedExampleWidget(id)
}

internal fun Context.reconfigurableExampleWidget(id: Int): Boolean =
    !settings.getBoolean("student", false) && accounts().isNotEmpty() && selectedExampleWidget(id) != null

private fun Context.canUseExample(id: Int) = !settings.getBoolean("student", false) &&
    accounts().isEmpty() && (widgetSelection(id) == null || selectedExampleWidget(id) != null)

private fun Context.darkWidget() = when (settings.getString("appearance", null)) {
    Appearance.DARK.name -> true
    Appearance.LIGHT.name -> false
    else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}

class TodayWidget : PlanWidget()
class DaysWidget : PlanWidget()

// Serialize renders so an earlier refresh cannot overwrite a later account lock.
@OptIn(ExperimentalCoroutinesApi::class)
private val widgetIO = Dispatchers.IO.limitedParallelism(1)
private val widgetScope = CoroutineScope(SupervisorJob() + widgetIO)

internal fun Context.refreshWidgets() {
    val app = applicationContext
    widgetScope.launch {
        val manager = AppWidgetManager.getInstance(app) ?: return@launch
        for (provider in listOf(TodayWidget::class.java, DaysWidget::class.java)) {
            manager.getAppWidgetIds(ComponentName(app, provider)).forEach { app.renderWidget(manager, it) }
        }
    }
}

open class PlanWidget : AppWidgetProvider() {
    private val newDayAction = "${BuildConfig.APPLICATION_ID}.NEW_DAY"

    private fun rollover(context: Context) = PendingIntent.getBroadcast(context, 0,
        Intent(context, javaClass).setAction(newDayAction),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(rollover(context))
    }

    private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        widgetScope.launch {
            try {
                ids.forEach { context.renderWidget(manager, it) }
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isNotEmpty()) {
            render(context, manager, ids)
            val midnight = today().plusDays(1).atStartOfDay(berlin).toInstant().toEpochMilli()
            context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, midnight, rollover(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED, newDayAction -> {
                val manager = AppWidgetManager.getInstance(context)
                onUpdate(context, manager, manager.getAppWidgetIds(ComponentName(context, javaClass)))
            }
            else -> super.onReceive(context, intent)
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        render(context, manager, intArrayOf(id))
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        context.widgets.edit { ids.forEach { remove("id:$it") } }
    }
}

@WorkerThread
internal fun PlanStore.widgetDays(today: LocalDate, wide: Boolean, now: Long): Map<LocalDate, WidgetDay> {
    val dates = if (wide) listOf(today, today.plusDays(1)) else listOf(today)
    val weeks = dates.map(::monday).distinct().associateWith(::week)
    return dates.associateWith { date ->
        widgetDay(weeks[monday(date)], date, now) { preference("icon:$it") }
    }
}

internal class WidgetBitmaps {
    private data class ArtKey(val drawable: Int, val pixels: Int, val badge: Color?)
    private data class InitialKey(val name: String, val accent: AccountAccent, val dark: Boolean, val pixels: Int)
    private val artworks = mutableMapOf<ArtKey, Bitmap>()
    private val initials = mutableMapOf<InitialKey, Bitmap>()

    fun artwork(context: Context, drawable: Int, pixels: Int, badge: Color?): Bitmap =
        artworks.getOrPut(ArtKey(drawable, pixels.coerceIn(32, 320), badge)) {
            context.dishArtwork(drawable, pixels, badge)
        }

    fun initial(name: String, accent: AccountAccent, dark: Boolean, pixels: Int): Bitmap =
        initials.getOrPut(InitialKey(name, accent, dark, pixels)) {
            widgetInitial(name, accent, dark, pixels)
        }

    val count get() = artworks.size + initials.size
    val byteCount get() = artworks.values.sumOf { it.allocationByteCount } +
        initials.values.sumOf { it.allocationByteCount }
}

@WorkerThread
private fun Context.renderWidget(manager: AppWidgetManager, id: Int) {
    val provider = manager.getAppWidgetInfo(id)?.provider ?: return
    val wide = provider == ComponentName(this, DaysWidget::class.java)
    exampleWidget(id)?.let { sample ->
        val days = DemoPlan(sample).widgetDays(wide).mapValues { it.value.copy(example = true) }
        val views = buildWidgetViews(id, sample.label, days, sample.accent, wide, manager.getAppWidgetOptions(id))
        if (sample == exampleWidget(id)) manager.updateAppWidget(id, views)
        return
    }
    val account = widgetAccount(id)
    val reconfigure = account == null && reconfigurableExampleWidget(id)
    val accent = account?.let { accountAccent(it) }
    val today = today()
    val store = account?.let { PlanStore(this, it) }
    val days = when {
        store != null -> store.widgetDays(today, wide, System.currentTimeMillis())
        reconfigure -> mapOf(today to WidgetDay("Beispielwidget", "Konto wählen", reconfigure = true))
        else -> mapOf(today to WidgetDay("Konto nicht aktiv", "App öffnen"))
    }
    val name = store?.let { accountLabel(it) } ?: getString(R.string.app_name)
    val views = buildWidgetViews(id, name, days, accent, wide, manager.getAppWidgetOptions(id), reconfigure = reconfigure)
    val unchanged = if (reconfigure) widgetAccount(id) == null && reconfigurableExampleWidget(id)
        else account == widgetAccount(id)
    if (unchanged) manager.updateAppWidget(id, views)
}

internal fun Context.buildWidgetViews(id: Int, name: String, days: Map<LocalDate, WidgetDay>,
                                      accent: AccountAccent?, wide: Boolean, options: Bundle = Bundle(),
                                      bitmaps: WidgetBitmaps = WidgetBitmaps(),
                                      reconfigure: Boolean = false): RemoteViews {
    fun layout(height: Int, width: Int) = widgetLayout(id, name, days, height, accent, width, bitmaps, reconfigure)
    return if (Build.VERSION.SDK_INT >= 31) {
        // Android chooses the nearest fitting size in both dimensions. Offer
        // all three main heights at each width so wide widgets keep their tall layout.
        val rowWidth = if (wide) 480 else 240
        val widths = if (wide) listOf(220, 288, rowWidth) else listOf(100, 144, rowWidth)
        RemoteViews(buildMap {
            put(SizeF(rowWidth.toFloat(), 82f), layout(82, rowWidth))
            for (width in widths) for (height in listOf(58, 136, 194)) {
                put(SizeF(width.toFloat(), height.toFloat()), layout(height, width))
            }
        })
    } else {
        RemoteViews(
            layout(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)),
            layout(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 140),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0))
        )
    }
}

internal fun Context.widgetLayout(id: Int, name: String, days: Map<LocalDate, WidgetDay>, height: Int,
                                  account: AccountAccent?, width: Int,
                                  bitmaps: WidgetBitmaps = WidgetBitmaps(),
                                  reconfigure: Boolean = false): RemoteViews {
    val short = height < 136
    val row = short && height >= 82 && width >= days.size * 240
    val dayLayout = when {
        row -> R.layout.widget_day_row
        short -> R.layout.widget_day_short
        height >= 194 -> R.layout.widget_day_tall
        else -> R.layout.widget_day
    }
    val dark = darkWidget()
    val scheme = Mahlzeit.scheme(account ?: AccountAccent.DENIM, dark)
    val ink = scheme.onSurface.toArgb()
    val accent = scheme.primary.toArgb()
    val green = scheme.tertiary.toArgb()
    val warning = Mahlzeit.warningText(dark).toArgb()
    val panel = RemoteViews(packageName, R.layout.widget_plan)
    if (account != null && !short) {
        panel.setImageViewBitmap(R.id.widget_logo, bitmaps.initial(name, account, dark, dp(22)))
    } else panel.setImageViewResource(R.id.widget_logo, R.drawable.lunch)
    panel.setInt(R.id.widget_root, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
    panel.setTextColor(R.id.widget_name, accent)
    panel.setTextViewText(R.id.widget_name, name)
    val click = if (reconfigure) {
        Intent(this, WidgetSetup::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        }
    } else {
        Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        }
    }
    panel.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(this, id, click,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    panel.removeAllViews(R.id.widget_days)
    if (short) {
        val inset = dp(if (row) 16 else 9)
        panel.setViewPadding(R.id.widget_root, inset, dp(3), inset, dp(3))
        panel.setViewVisibility(R.id.widget_header, View.GONE)
    }
    days.entries.forEachIndexed { index, (date, day) ->
        if (index > 0) panel.addView(R.id.widget_days, RemoteViews(packageName, R.layout.widget_separator))
        val cell = RemoteViews(packageName, dayLayout)
        if (short && account != null && index == 0) {
            cell.setViewVisibility(R.id.widget_initial, View.VISIBLE)
            cell.setImageViewBitmap(R.id.widget_initial, bitmaps.initial(name, account, dark, dp(if (row) 36 else 16)))
            cell.setContentDescription(R.id.widget_initial, name)
        }
        val label = if (index == 0) "Heute" else "Morgen"
        val stamp = date.format(DateTimeFormatter.ofPattern("dd.MM.", Locale.GERMANY))
        cell.setTextViewText(R.id.widget_date, when {
            day.example -> "Demo · " + if (short) date.label("EE") else stamp
            day.reconfigure -> "Demo beendet"
            day.unknownTime -> "$label · Stand unbekannt"
            day.stale -> "$label · Veraltet"
            short -> "$label · $name"
            else -> "$label · $stamp"
        })
        cell.setTextColor(R.id.widget_date, if (day.stale || day.unknownTime) warning else accent)
        cell.setTextViewText(R.id.widget_meal, day.title)
        cell.setTextColor(R.id.widget_meal, ink)
        cell.setTextViewText(R.id.widget_status, day.status)
        cell.setTextColor(R.id.widget_status, if (day.uncertain) warning else if (day.booked) green else accent)
        // In the smallest cells the name, status and warning need the full width.
        val textOnly = short && (width < 144 * days.size || day.lastKnown || day.unknownTime || day.stale)
        val icon = if (textOnly) "" else day.icon
        val image = illustrations[icon]
        cell.setViewVisibility(R.id.widget_picture, if (image == null) View.GONE else View.VISIBLE)
        cell.setViewVisibility(R.id.widget_symbol, if (image == null && icon.isNotEmpty()) View.VISIBLE else View.GONE)
        if (image != null) {
            val size = when (dayLayout) {
                R.layout.widget_day_tall -> 108
                R.layout.widget_day_row -> 56
                R.layout.widget_day_short -> 38
                else -> 40
            }
            val badge = if (index == 0 && day.booked) Mahlzeit.rosette(dark) else null
            cell.setImageViewBitmap(R.id.widget_picture, bitmaps.artwork(this, image.first, dp(size), badge))
        } else cell.setTextViewText(R.id.widget_symbol, icon)
        panel.addView(R.id.widget_days, cell)
    }
    return panel
}

private fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()

private data class WidgetAccountChoice(
    val id: String,
    val label: String,
    val accent: AccountAccent,
    val active: Boolean
)

private data class WidgetSetupState(
    val dark: Boolean,
    val student: Boolean,
    val allowExample: Boolean,
    val accounts: List<WidgetAccountChoice>
)

@WorkerThread
private fun Context.loadWidgetSetupState(id: Int): WidgetSetupState {
    val dark = darkWidget()
    val student = settings.getBoolean("student", false)
    val allowed = accounts()
    val last = settings.getString("last", null)?.takeIf { it in allowed }
    val ordered = orderedWidgetAccounts(last, student, allowed)
    val allowExample = !student && ordered.isEmpty() &&
        (widgetSelection(id) == null || selectedExampleWidget(id) != null)
    val choices = ordered.map { key ->
        WidgetAccountChoice(key, accountLabel(PlanStore(applicationContext, key), ordered.size),
            accountAccent(key), key == last)
    }
    return WidgetSetupState(dark, student, allowExample, choices)
}

class WidgetSetup : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var provider: ComponentName? = null
    private var setupState by mutableStateOf<WidgetSetupState?>(null)
    private var saving by mutableStateOf(false)
    private var loadJob: Job? = null
    private var loadGeneration = 0
    private val accessListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) reloadState(clearBeforeLoad = true)
    }
    private val accentListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) reloadState(clearBeforeLoad = false)
    }

    private fun reloadState(clearBeforeLoad: Boolean) {
        if (provider == null || saving) return
        loadJob?.cancel()
        if (clearBeforeLoad) setupState = null
        val generation = ++loadGeneration
        val id = widgetId
        loadJob = lifecycleScope.launch {
            val loaded = withContext(PlanStore.io) { applicationContext.loadWidgetSetupState(id) }
            if (generation == loadGeneration && !saving && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                if (setupState != loaded) setupState = loaded
            }
        }
    }

    private fun select(key: String) {
        val expectedProvider = provider ?: return
        if (saving) return
        saving = true
        loadJob?.cancel()
        loadJob = null
        val id = widgetId
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        val manager = AppWidgetManager.getInstance(this)
        lifecycleScope.launch {
            val saved = withContext(widgetIO) {
                if (manager.getAppWidgetInfo(id)?.provider != expectedProvider) return@withContext false
                if (key.startsWith(examplePrefix)) {
                    if (!canUseExample(id)) return@withContext false
                } else if (key !in accounts()) return@withContext false
                val previous = widgetSelection(id)
                if (!widgets.commitChecked({ putString("id:$id", key) }, { putString("id:$id", previous) })) {
                    return@withContext false
                }
                renderWidget(manager, id)
                true
            }
            if (saved) setResult(Activity.RESULT_OK, result)
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        if (provider == null) return
        settings.registerOnSharedPreferenceChangeListener(accessListener)
        widgets.registerOnSharedPreferenceChangeListener(accessListener)
        getSharedPreferences("account-accents", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(accentListener)
        reloadState(clearBeforeLoad = true)
    }

    override fun onResume() {
        super.onResume()
        reloadState(clearBeforeLoad = true)
    }

    override fun onPause() {
        if (!saving) {
            loadJob?.cancel()
            loadJob = null
            setupState = null
        }
        super.onPause()
    }

    override fun onStop() {
        if (provider != null) {
            settings.unregisterOnSharedPreferenceChangeListener(accessListener)
            widgets.unregisterOnSharedPreferenceChangeListener(accessListener)
            getSharedPreferences("account-accents", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(accentListener)
        }
        loadJob?.cancel()
        loadJob = null
        if (!saving) setupState = null
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, result)
        val manager = AppWidgetManager.getInstance(this)
        val boundProvider = manager.getAppWidgetInfo(id)?.provider
        if (boundProvider !in listOf(ComponentName(this, TodayWidget::class.java), ComponentName(this, DaysWidget::class.java))) {
            finish()
            return
        }
        widgetId = id
        provider = boundProvider
        setContent {
            val state = setupState
            MahlzeitTheme(state?.dark ?: darkWidget(), AccountAccent.DENIM) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Konto für das Widget", style = MaterialTheme.typography.headlineSmall)
                        Text("Deine Startbildschirm-App erhält für das Widget den Anzeigenamen oder das Kontokürzel, Gerichte, Symbole und den Bestellstatus. Wer den Startbildschirm sieht, kann sie lesen. Preise und Guthaben bleiben verborgen.")
                        if (state != null) {
                            if (state.allowExample) {
                                Text("Ohne Anmeldung ausprobieren")
                                Text("Das Widget zeigt feste Beispieldaten, auch nach dem Ende der Demo. Änderungen im Demoplan siehst du nur in der Vorschau in ${getString(R.string.app_name)}.")
                                for (sample in DemoAccount.entries) {
                                    key(sample.name) {
                                        OutlinedButton({ select(examplePrefix + sample.name) }, Modifier.fillMaxWidth(),
                                            enabled = !saving) {
                                            Initial(sample.label, sample.accent, 30.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Text("Demo · ${sample.label}")
                                        }
                                    }
                                }
                                Text("Für eigene Bestellungen melde dich zuerst in ${getString(R.string.app_name)} an.")
                            } else if (state.accounts.isEmpty()) {
                                Text("Melde dich zuerst in ${getString(R.string.app_name)} an und füge das Widget danach erneut hinzu.")
                            }
                            if (state.accounts.size > 1) {
                                Text("Unter Konto → Einstellungen kannst du eigene Anzeigenamen vergeben.")
                            }
                            for (item in state.accounts) {
                                key(item.id) {
                                    val colors = item.accent.colors(LocalDark.current)
                                    Button({ select(item.id) }, Modifier.fillMaxWidth(),
                                        enabled = !saving,
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary,
                                            contentColor = colors.onPrimary)) {
                                        Initial(item.label, item.accent, 30.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(item.label + if (item.active) " · aktiv" else "")
                                    }
                                }
                            }
                        }
                        TextButton({ finish() }, enabled = !saving) { Text("Abbrechen") }
                    }
                }
            }
        }
    }
}
