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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*

internal data class WidgetDay(val title: String, val status: String, val icon: String = "",
                              val booked: Boolean = false, val stale: Boolean = false,
                              val unknownTime: Boolean = false, val lastKnown: Boolean = false,
                              val uncertain: Boolean = false)

internal fun widgetDay(week: Week?, date: LocalDate, now: Long, icon: (String) -> String): WidgetDay {
    if (week == null) return WidgetDay("Kein Plan", "App öffnen")
    val key = date.toString()
    val rows = week.day(key)
    val uncertain = key in week.uncertainDays
    val orders = rows.filter { it.booked || it.delivered }
    val choices = orders.ifEmpty { rows.filter { it.open && !it.placeholder } }
    val meal = choices.firstOrNull()
    val title = when {
        meal == null -> "Kein Angebot"
        meal.placeholder -> "Mittagessen"
        else -> meal.display.replace('\n', ' ')
    }
    val suffix = if (choices.size > 1) " +${choices.size - 1}" else ""
    val status = if (uncertain) "Status unklar" else when {
        meal == null -> "Zum Plan"
        meal.delivered || meal.booked -> week.orderStatus(meal)
        else -> "Nicht gebucht"
    } + suffix
    val symbol = meal?.resolveIcon { key -> icon(key.removePrefix("icon:")) }.orEmpty()
    return WidgetDay(title, status, symbol, booked = !uncertain && orders.isNotEmpty(),
        stale = week.isStale(now, key), unknownTime = week.dayStamp(key) <= 0,
        lastKnown = uncertain || key in week.savedDays, uncertain = uncertain)
}

private val Context.settings get() = getSharedPreferences("settings", Context.MODE_PRIVATE)
private val Context.widgets get() = getSharedPreferences("widgets", Context.MODE_PRIVATE)

private fun Context.accounts() = widgetAccounts(settings.getString("last", null),
    settings.getBoolean("student", false), widgets.getStringSet("accounts", null).orEmpty())

@WorkerThread
private fun Context.accountLabel(store: PlanStore) = store.preference("alias").takeIf { it.isNotBlank() }
    ?: if (accounts().size == 1) "Mahlzeit" else "Konto ${store.id.take(6).uppercase()}"

internal fun Context.registerWidgetAccount(account: String) {
    val known = widgets.getStringSet("accounts", null).orEmpty()
    if (account !in known) widgets.edit { putStringSet("accounts", known + account) }
}

internal fun Context.removeWidgetAccount(account: String?, all: Boolean) {
    val known = widgets.getStringSet("accounts", null).orEmpty()
    val remaining = if (all) emptySet() else known - setOfNotNull(account)
    widgets.edit { putStringSet("accounts", remaining) }
    releaseAccent(account, all)
    refreshWidgets()
}

internal fun Context.widgetAccount(id: Int) = widgets.getString("id:$id", null)?.takeIf { it in accounts() }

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
    private fun rollover(context: Context) = PendingIntent.getBroadcast(context, 0,
        Intent(context, javaClass).setAction("org.mensaplan.app.NEW_DAY"),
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
            Intent.ACTION_MY_PACKAGE_REPLACED, "org.mensaplan.app.NEW_DAY" -> {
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
    val account = widgetAccount(id)
    val accent = account?.let { accountAccent(it) }
    val today = today()
    val store = account?.let { PlanStore(this, it) }
    val days = store?.widgetDays(today, wide, System.currentTimeMillis())
        ?: mapOf(today to WidgetDay("Konto nicht aktiv", "App öffnen"))
    val name = store?.let { accountLabel(it) } ?: "Mahlzeit"
    val views = buildWidgetViews(id, name, days, accent, wide, manager.getAppWidgetOptions(id))
    if (account == widgetAccount(id)) manager.updateAppWidget(id, views)
}

internal fun Context.buildWidgetViews(id: Int, name: String, days: Map<LocalDate, WidgetDay>,
                                      accent: AccountAccent?, wide: Boolean, options: Bundle = Bundle(),
                                      bitmaps: WidgetBitmaps = WidgetBitmaps()): RemoteViews {
    fun layout(height: Int, width: Int) = widgetLayout(id, name, days, height, accent, width, bitmaps)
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
                                  bitmaps: WidgetBitmaps = WidgetBitmaps()): RemoteViews {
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
    val click = Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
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

class WidgetSetup : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, result)
        val manager = AppWidgetManager.getInstance(this)
        val provider = manager.getAppWidgetInfo(id)?.provider
        if (provider !in listOf(ComponentName(this, TodayWidget::class.java), ComponentName(this, DaysWidget::class.java))) {
            finish()
            return
        }
        setContent {
            MahlzeitTheme(darkWidget(), AccountAccent.DENIM) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Konto für das Widget", style = MaterialTheme.typography.headlineSmall)
                        Text("Gerichte und Bestellstatus sind auf dem Startbildschirm sichtbar. Preise und Guthaben bleiben verborgen.")
                        val ids = accounts()
                        if (ids.isEmpty()) Text("Melde dich zuerst in Mahlzeit an und füge das Widget danach erneut hinzu.")
                        if (ids.size > 1) Text("Unter Konto → Einstellungen kannst du eigene Anzeigenamen vergeben.")
                        ids.forEach { key ->
                            val current = key == settings.getString("last", null)
                            val badge by produceState<AccountBadge?>(null, key) {
                                value = withContext(PlanStore.io) {
                                    AccountBadge(accountLabel(PlanStore(applicationContext, key)), accountAccent(key))
                                }
                            }
                            val item = badge ?: return@forEach
                            val colors = item.accent.colors(LocalDark.current)
                            Button({
                                if (key in accounts()) {
                                    lifecycleScope.launch {
                                        val saved = withContext(widgetIO) {
                                            if (key !in accounts()) return@withContext false
                                            if (!widgets.commitResult { putString("id:$id", key) }) return@withContext false
                                            renderWidget(manager, id)
                                            true
                                        }
                                        if (saved) setResult(Activity.RESULT_OK, result)
                                        finish()
                                    }
                                } else finish()
                            }, Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary,
                                    contentColor = colors.onPrimary)) {
                                Initial(item.label, item.accent, 30.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(item.label + if (current) " · aktiv" else "")
                            }
                        }
                        TextButton({ finish() }) { Text("Abbrechen") }
                    }
                }
            }
        }
    }
}
