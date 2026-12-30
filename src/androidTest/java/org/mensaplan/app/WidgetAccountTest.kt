package org.mensaplan.app

import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class WidgetAccountTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as Application
    private val settings = app.getSharedPreferences("settings", 0)
    private val widgets = app.getSharedPreferences("widgets", 0)
    private val ids = listOf("widget-test-a", "widget-test-b")

    private fun load(): PlanModel {
        lateinit var model: PlanModel
        instrumentation.runOnMainSync { model = PlanModel(app) }
        val timeout = SystemClock.elapsedRealtime() + 5000
        while (model.busy && SystemClock.elapsedRealtime() < timeout) SystemClock.sleep(20)
        check(!model.busy)
        return model
    }

    @Test fun launcherPreviewsShowTitleAndDayLabels() {
        instrumentation.runOnMainSync {
            for (layout in listOf(R.layout.preview_today, R.layout.preview_days)) {
                val preview = RemoteViews(app.packageName, layout).apply(app, FrameLayout(app))
                assertEquals(app.getString(R.string.app_name), preview.findViewById<TextView>(R.id.widget_name).text)
                val days = preview.findViewById<ViewGroup>(R.id.widget_days)
                fun hasLabel(text: String): Boolean {
                    val matches = arrayListOf<View>()
                    days.findViewsWithText(matches, text, View.FIND_VIEWS_WITH_TEXT)
                    return matches.isNotEmpty()
                }
                assertTrue(hasLabel(app.getString(R.string.preview_meal)))
                assertEquals(layout == R.layout.preview_days, hasLabel(app.getString(R.string.preview_tomorrow)))
            }
        }
    }

    @Test fun bothWidgetSizesRenderUnknownAndRetainedOrdersAcrossThemes() {
        val date = monday(today())
        val next = date.plusDays(1)
        val meal = Meal(date.toString(), "1", "Sächsische Quarkkeulchen mit Apfelmus", true, price = "5 €")
        val plan = Week(monday(date).toString(), listOf(meal, meal.copy(date = next.toString())),
            savedDays = mapOf(next.toString() to 100L), uncertainDays = setOf(date.toString()))
        val previous = settings.getString("appearance", null)
        try {
            for (appearance in listOf(Appearance.DARK, Appearance.LIGHT)) {
                settings.edit().putString("appearance", appearance.name).commit()
                runBlocking(Dispatchers.Main) {
                    fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec(
                        (dp * app.resources.displayMetrics.density).toInt(), View.MeasureSpec.EXACTLY)
                    for (count in 1..2) for (width in listOf(110, 140, 240, 324)) for (height in listOf(58, 85, 136, 150, 194, 220)) {
                        val days = listOf(date, next).take(count).associateWith {
                            widgetDay(plan, it, 100 + planMaxAge) { "" }
                        }
                        val view = app.widgetLayout(201, "Test", days, height, AccountAccent.PETROL, width * count)
                            .apply(app, FrameLayout(app))
                        view.measure(exact(width * count), exact(height))
                        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                        val cells = view.findViewById<ViewGroup>(R.id.widget_days)
                        fun verify(index: Int, time: String, status: String) {
                            val day = cells.getChildAt(index * 2)
                            val picture = day.findViewById<ImageView>(R.id.widget_picture)
                            assertEquals(if (height < 136) View.GONE else View.VISIBLE, picture.visibility)
                            if (picture.visibility == View.VISIBLE) assertNotNull(picture.drawable)
                            val label = day.findViewById<TextView>(R.id.widget_date)
                            val order = day.findViewById<TextView>(R.id.widget_status)
                            assertTrue(label.text.endsWith(time))
                            assertEquals("$count × $height · $time", 0,
                                label.layout.getEllipsisCount(label.lineCount - 1))
                            assertEquals(label.text.length, label.layout.getLineEnd(label.lineCount - 1))
                            assertEquals(status, order.text.toString())
                            val dark = appearance == Appearance.DARK
                            assertEquals(if (index == 0) Mahlzeit.warningText(dark).toArgb()
                                else Mahlzeit.scheme(AccountAccent.PETROL, dark).tertiary.toArgb(), order.currentTextColor)
                            assertEquals("$count × $height · $status", 0, order.layout.getEllipsisCount(0))
                            assertTrue(order.height > 0)
                        }
                        verify(0, "Stand unbekannt", "Status unklar")
                        if (count == 2) verify(1, "Veraltet", "Zuletzt gebucht")
                    }
                }
            }
        } finally {
            settings.edit().putString("appearance", previous).commit()
        }
    }

    @Test fun widgetsKeepTheAssignedAccentAndShowArtWhenItFits() {
        val date = today()
        val days = mapOf(date to WidgetDay("Lasagne", "✓ Gebucht", "lasagna", booked = true))
        val previous = settings.getString("appearance", null)
        try {
            for (dark in listOf(false, true)) {
                settings.edit().putString("appearance", if (dark) "DARK" else "LIGHT").commit()
                runBlocking(Dispatchers.Main) {
                    for (accent in AccountAccent.entries) for (height in listOf(58, 82, 136, 194)) {
                        for (width in listOf(110, 150, 240, 324)) {
                            val view = app.widgetLayout(201, "Mia", days, height, accent, width)
                                .apply(app, FrameLayout(app))
                            val avatar = if (height < 136) R.id.widget_initial else R.id.widget_logo
                            assertNotNull(view.findViewById<ImageView>(avatar).drawable)
                            val dateLabel = view.findViewById<TextView>(R.id.widget_date)
                            assertEquals(accent.colors(dark).primary.toArgb(), dateLabel.currentTextColor)
                            val picture = view.findViewById<ImageView>(R.id.widget_picture)
                            val textOnly = height < 136 && width < 144
                            assertEquals(if (textOnly) View.GONE else View.VISIBLE, picture.visibility)
                            if (height == 82 && width >= 240) {
                                fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec(
                                    (dp * app.resources.displayMetrics.density).toInt(), View.MeasureSpec.EXACTLY)
                                view.measure(exact(width), exact(height))
                                view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                                val initial = view.findViewById<ImageView>(avatar)
                                assertTrue(initial.right <= dateLabel.left + (dateLabel.parent as View).left)
                                assertTrue((dateLabel.parent as View).right <= picture.left)
                                assertEquals("Heute · Mia", dateLabel.text.toString())
                                for (id in listOf(R.id.widget_date, R.id.widget_meal, R.id.widget_status)) {
                                    val label = view.findViewById<TextView>(id)
                                    assertTrue(label.height > 0)
                                    assertEquals(0, label.layout.getEllipsisCount(0))
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            settings.edit().putString("appearance", previous).commit()
        }
    }

    @Test fun widgetSwitchesOfflinePlansButCannotBypassStudentLock() {
        val plans = ids.map { app.getSharedPreferences("plan-$it", 0) }
        check(!settings.contains("student") && !settings.contains("last"))
        check(plans.all { it.all.isEmpty() } && widgets.all.keys.all { it == "accounts" })
        val original = widgets.getStringSet("accounts", null)
        try {
            val start = monday(today()).toString()
            for ((i, store) in plans.withIndex()) {
                val meal = Meal(today().toString(), "1", "Gericht $i", true)
                store.edit().putString("week:$start", Json.encodeToString(Week(start, listOf(meal))))
                    .putString("alias", "Name $i").putString("icon:reis", "Bild $i").commit()
            }
            settings.edit().putString("last", ids[0]).commit()
            widgets.edit().putStringSet("accounts", ids.toSet())
                .putString("id:101", ids[0]).putString("id:102", ids[1]).commit()
            assertEquals(AccountAccent.PETROL, app.accountAccent(ids[1]))
            val parent = load()
            assertEquals(AccountAccent.DENIM, parent.accent)
            assertEquals("Name 0", parent.headerName)
            runBlocking(Dispatchers.Main) { parent.openWidget(102) }
            assertEquals(AccountAccent.PETROL, parent.accent)
            assertEquals("Name 1", parent.headerName)
            assertEquals("Bild 1", parent.preference("icon:reis"))
            assertEquals("Gericht 1", parent.week!!.meals.single().title)
            runBlocking(Dispatchers.Main) { parent.chooseAccent(AccountAccent.PLUM) }
            assertEquals(AccountAccent.PLUM, parent.accent)
            assertEquals(AccountAccent.PLUM, app.accountAccent(ids[1]))
            assertEquals(AccountAccent.DENIM, app.accountAccent(ids[0]))
            runBlocking(Dispatchers.Main) { parent.openWidget(101) }
            assertEquals(AccountAccent.DENIM, parent.accent)
            runBlocking(Dispatchers.Main) { parent.openWidget(102) }
            assertEquals(AccountAccent.PLUM, parent.accent)
            settings.edit().putBoolean("student", true).commit()
            val student = load()
            assertEquals(AccountAccent.PLUM, student.accent)
            assertNull(app.widgetAccount(101))
            assertEquals(ids[1], app.widgetAccount(102))
            runBlocking(Dispatchers.Main) { student.openWidget(101) }
            assertEquals("Name 1", student.headerName)
            assertEquals("Bild 1", student.preference("icon:reis"))
            settings.edit().remove("last").commit()
            app.removeWidgetAccount(ids[1], all = true)
            assertNull(app.widgetAccount(102))
        } finally {
            settings.edit().remove("last").remove("student").commit()
            widgets.edit().remove("id:101").remove("id:102").putStringSet("accounts", original).commit()
            ids.forEach { app.releaseAccent(it, false) }
            plans.forEach { it.edit().clear().commit() }
        }
    }

    @Test fun multiSizeWidgetsDeduplicateBitmapsAndSurviveParceling() {
        val date = today()
        val next = date.plusDays(1)
        val todayOnly = mapOf(date to WidgetDay("Lasagne", "✓ Gebucht", "lasagna", booked = true))
        val twoDistinct = mapOf(
            date to WidgetDay("Lasagne", "✓ Gebucht", "lasagna", booked = true),
            next to WidgetDay("Schnitzel", "Nicht gebucht", "cutlet", booked = false)
        )
        val twoSameUnbooked = mapOf(
            date to WidgetDay("Lasagne", "Nicht gebucht", "lasagna", booked = false),
            next to WidgetDay("Lasagne", "Nicht gebucht", "lasagna", booked = false)
        )
        fun parcelRoundTrip(views: RemoteViews): Pair<RemoteViews, Int> {
            val parcel = Parcel.obtain()
            try {
                views.writeToParcel(parcel, 0)
                val size = parcel.dataSize()
                parcel.setDataPosition(0)
                return RemoteViews.CREATOR.createFromParcel(parcel) to size
            } finally {
                parcel.recycle()
            }
        }
        val previous = settings.getString("appearance", null)
        try {
            for (dark in listOf(false, true)) {
                settings.edit().putString("appearance", if (dark) "DARK" else "LIGHT").commit()
                val singleCache = WidgetBitmaps()
                val singleViews = app.buildWidgetViews(201, "Mia", todayOnly, AccountAccent.PETROL, wide = false, bitmaps = singleCache)
                val wideCache = WidgetBitmaps()
                val wideViews = app.buildWidgetViews(202, "Mia", twoDistinct, AccountAccent.PETROL, wide = true, bitmaps = wideCache)
                val sameCache = WidgetBitmaps()
                app.buildWidgetViews(203, "Mia", twoSameUnbooked, AccountAccent.PETROL, wide = true, bitmaps = sameCache)

                val display = app.resources.displayMetrics
                val maxWidgetMemory = 6L * display.widthPixels * display.heightPixels
                assertTrue(singleCache.byteCount in 1 until maxWidgetMemory)
                assertTrue(wideCache.byteCount in 1 until maxWidgetMemory)

                if (Build.VERSION.SDK_INT >= 31) {
                    assertEquals(7, singleCache.count)
                    assertEquals(11, wideCache.count)
                    assertEquals(7, sameCache.count)

                    // Compare combined RemoteViews bitmap budget against uncached per-layout generation.
                    var uncachedBytes = 0L
                    val uncachedMap = buildMap {
                        fun uncached(height: Int, width: Int): RemoteViews {
                            val fresh = WidgetBitmaps()
                            return app.widgetLayout(202, "Mia", twoDistinct, height, AccountAccent.PETROL, width, fresh)
                                .also { uncachedBytes += fresh.byteCount }
                        }
                        put(SizeF(480f, 82f), uncached(82, 480))
                        for (width in listOf(220, 288, 480)) for (height in listOf(58, 136, 194)) {
                            put(SizeF(width.toFloat(), height.toFloat()), uncached(height, width))
                        }
                    }
                    assertTrue("Expected >50% bitmap memory savings: cached=${wideCache.byteCount}, uncached=$uncachedBytes",
                        wideCache.byteCount * 2 < uncachedBytes)

                    val (restoredSingle, _) = parcelRoundTrip(singleViews)
                    val (restoredWide, cachedParcelSize) = parcelRoundTrip(wideViews)
                    val (_, uncachedParcelSize) = parcelRoundTrip(RemoteViews(uncachedMap))
                    // Bitmaps serialize out-of-band (Ashmem/Blob), so deduplication trims BitmapCache headers in the Parcel.
                    assertTrue("Expected smaller RemoteViews parcel: cached=$cachedParcelSize, uncached=$uncachedParcelSize",
                        cachedParcelSize < uncachedParcelSize)

                    // Shared tall bitmaps also survive parceling and render cleanly.
                    val tallCache = WidgetBitmaps()
                    val tallViews = RemoteViews(mapOf(
                        SizeF(220f, 194f) to app.widgetLayout(204, "Mia", twoDistinct, 194, AccountAccent.PETROL, 220, tallCache),
                        SizeF(480f, 194f) to app.widgetLayout(204, "Mia", twoDistinct, 194, AccountAccent.PETROL, 480, tallCache)
                    ))
                    assertEquals(3, tallCache.count)
                    val (restoredTall, _) = parcelRoundTrip(tallViews)
                    runBlocking(Dispatchers.Main) {
                        assertNotNull(restoredSingle.apply(app, FrameLayout(app)).findViewById<View>(R.id.widget_days))
                        assertNotNull(restoredWide.apply(app, FrameLayout(app)).findViewById<View>(R.id.widget_days))
                        val renderedTall = restoredTall.apply(app, FrameLayout(app))
                        assertNotNull(renderedTall.findViewById<ImageView>(R.id.widget_logo).drawable)
                        val cells = renderedTall.findViewById<ViewGroup>(R.id.widget_days)
                        assertNotNull(cells.getChildAt(0).findViewById<ImageView>(R.id.widget_picture).drawable)
                        assertNotNull(cells.getChildAt(2).findViewById<ImageView>(R.id.widget_picture).drawable)
                    }
                } else {
                    assertTrue(singleCache.count in 1..4)
                    assertTrue(wideCache.count in 1..6)
                    val (restoredSingle, _) = parcelRoundTrip(singleViews)
                    val (restoredWide, _) = parcelRoundTrip(wideViews)
                    runBlocking(Dispatchers.Main) {
                        assertNotNull(restoredSingle.apply(app, FrameLayout(app)).findViewById<View>(R.id.widget_days))
                        assertNotNull(restoredWide.apply(app, FrameLayout(app)).findViewById<View>(R.id.widget_days))
                    }
                }
            }
        } finally {
            settings.edit().putString("appearance", previous).commit()
        }
    }

    @Test fun realAppWidgetManagerAcceptsMultiSizeUpdatesAcrossThemes() {
        val manager = AppWidgetManager.getInstance(app)
        val grant = instrumentation.uiAutomation.executeShellCommand(
            "appwidget grantbind --package ${app.packageName} --user 0"
        )
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val date = today()
        val next = date.plusDays(1)
        val todayOnly = mapOf(date to WidgetDay("Lasagne", "✓ Gebucht", "lasagna", booked = true))
        val twoDistinct = mapOf(
            date to WidgetDay("Lasagne", "✓ Gebucht", "lasagna", booked = true),
            next to WidgetDay("Schnitzel", "Nicht gebucht", "cutlet", booked = false)
        )
        val host = AppWidgetHost(app, 0x4d38)
        val allocated = mutableListOf<Int>()
        val previous = settings.getString("appearance", null)
        try {
            val providers = listOf(
                ComponentName(app, TodayWidget::class.java) to (false to todayOnly),
                ComponentName(app, DaysWidget::class.java) to (true to twoDistinct)
            )
            for ((provider, spec) in providers) {
                val (wide, days) = spec
                val widgetId = host.allocateAppWidgetId()
                allocated += widgetId
                assertTrue("Failed to bind $provider", manager.bindAppWidgetIdIfAllowed(widgetId, provider))
                for (dark in listOf(false, true)) {
                    settings.edit().putString("appearance", if (dark) "DARK" else "LIGHT").commit()
                    val bitmaps = WidgetBitmaps()
                    val views = app.buildWidgetViews(widgetId, "Mia", days, AccountAccent.PETROL, wide, bitmaps = bitmaps)
                    // Exercises system_server AppWidgetManagerServiceImpl bitmap memory enforcement on targetSdk 37.
                    manager.updateAppWidget(widgetId, views)
                    val display = app.resources.displayMetrics
                    val maxWidgetMemory = 6L * display.widthPixels * display.heightPixels
                    assertTrue("Widget bitmap memory ${bitmaps.byteCount} >= limit $maxWidgetMemory",
                        bitmaps.byteCount in 1 until maxWidgetMemory)
                }
            }
        } finally {
            settings.edit().putString("appearance", previous).commit()
            allocated.forEach { host.deleteAppWidgetId(it) }
            host.deleteHost()
        }
    }

    @Test fun reconfigureExampleWidgetRendersCleanlyAndFollowsAccountAndStudentState() {
        val date = today()
        val days = mapOf(date to WidgetDay("Beispielwidget", "Konto wählen", reconfigure = true))
        val previousAppearance = settings.getString("appearance", null)
        val originalAccounts = widgets.getStringSet("accounts", null)
        check(!settings.contains("last") && !settings.contains("student"))
        val manager = AppWidgetManager.getInstance(app)
        val grant = instrumentation.uiAutomation.executeShellCommand(
            "appwidget grantbind --package ${app.packageName} --user 0"
        )
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val host = AppWidgetHost(app, 0x4d3a)
        val allocated = mutableListOf<Int>()
        val account = accountId("widget-reconfigure-test")
        try {
            for (appearance in listOf(Appearance.DARK, Appearance.LIGHT)) {
                settings.edit().putString("appearance", appearance.name).commit()
                runBlocking(Dispatchers.Main) {
                    fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec(
                        (dp * app.resources.displayMetrics.density).toInt(), View.MeasureSpec.EXACTLY)
                    for (width in listOf(110, 140, 240, 324)) for (height in listOf(58, 85, 136, 194, 220)) {
                        val view = app.widgetLayout(205, "Mahlzeit", days, height, null, width, reconfigure = true)
                            .apply(app, FrameLayout(app))
                        view.measure(exact(width), exact(height))
                        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                        val cell = view.findViewById<ViewGroup>(R.id.widget_days).getChildAt(0)
                        for ((viewId, expected) in listOf(
                            R.id.widget_date to "Demo beendet",
                            R.id.widget_meal to "Beispielwidget",
                            R.id.widget_status to "Konto wählen"
                        )) {
                            val label = cell.findViewById<TextView>(viewId)
                            assertEquals(expected, label.text.toString())
                            assertTrue("$width × $height · $expected", label.height > 0)
                            assertEquals("$width × $height · $expected", 0,
                                label.layout.getEllipsisCount(label.lineCount - 1))
                        }
                    }
                }
            }

            widgets.edit().remove("accounts").commit()
            for (provider in listOf(TodayWidget::class.java, DaysWidget::class.java)) {
                val id = host.allocateAppWidgetId()
                allocated += id
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, provider)))
                widgets.edit().putString("id:$id", "example:MIA").commit()
                assertEquals(DemoAccount.MIA, app.exampleWidget(id))
                assertFalse(app.reconfigurableExampleWidget(id))
            }

            settings.edit().putString("last", account).commit()
            widgets.edit().putStringSet("accounts", setOf(account)).commit()
            for (id in allocated) {
                assertNull(app.exampleWidget(id))
                assertTrue(app.reconfigurableExampleWidget(id))
            }
            app.refreshWidgets()
            val waitReconfigure = SystemClock.elapsedRealtime() + 5_000L
            while (SystemClock.elapsedRealtime() < waitReconfigure) {
                var ready = true
                runBlocking(Dispatchers.Main) {
                    for (id in allocated) {
                        val view = host.createView(app, id, manager.getAppWidgetInfo(id))
                        val dateText = view.findViewById<TextView>(R.id.widget_date)?.text?.toString().orEmpty()
                        val mealText = view.findViewById<TextView>(R.id.widget_meal)?.text?.toString().orEmpty()
                        val statusText = view.findViewById<TextView>(R.id.widget_status)?.text?.toString().orEmpty()
                        if (dateText != "Demo beendet" || mealText != "Beispielwidget" || statusText != "Konto wählen") {
                            ready = false
                        }
                    }
                }
                if (ready) break
                SystemClock.sleep(100)
            }
            runBlocking(Dispatchers.Main) {
                for (id in allocated) {
                    val view = host.createView(app, id, manager.getAppWidgetInfo(id))
                    assertEquals("Demo beendet", view.findViewById<TextView>(R.id.widget_date).text.toString())
                    assertEquals("Beispielwidget", view.findViewById<TextView>(R.id.widget_meal).text.toString())
                    assertEquals("Konto wählen", view.findViewById<TextView>(R.id.widget_status).text.toString())
                }
            }

            settings.edit().putBoolean("student", true).commit()
            for (id in allocated) {
                assertNull(app.exampleWidget(id))
                assertFalse(app.reconfigurableExampleWidget(id))
            }
            app.refreshWidgets()
            val waitStudent = SystemClock.elapsedRealtime() + 5_000L
            while (SystemClock.elapsedRealtime() < waitStudent) {
                var ready = true
                runBlocking(Dispatchers.Main) {
                    for (id in allocated) {
                        val view = host.createView(app, id, manager.getAppWidgetInfo(id))
                        val mealText = view.findViewById<TextView>(R.id.widget_meal)?.text?.toString().orEmpty()
                        if (mealText != "Konto nicht aktiv") ready = false
                    }
                }
                if (ready) break
                SystemClock.sleep(100)
            }
            runBlocking(Dispatchers.Main) {
                for (id in allocated) {
                    val view = host.createView(app, id, manager.getAppWidgetInfo(id))
                    assertEquals("Konto nicht aktiv", view.findViewById<TextView>(R.id.widget_meal).text.toString())
                    assertEquals("App öffnen", view.findViewById<TextView>(R.id.widget_status).text.toString())
                }
            }
        } finally {
            allocated.forEach { id ->
                host.deleteAppWidgetId(id)
                widgets.edit().remove("id:$id").commit()
            }
            host.deleteHost()
            settings.edit().putString("appearance", previousAppearance).remove("last").remove("student").commit()
            widgets.edit().putStringSet("accounts", originalAccounts).commit()
            PlanStore(app, account).clear()
            app.releaseAccent(account, false)
        }
    }

    @Test fun bothWidgetSizesReflectLoginAccountSwitchAndStudentLockTransitions() {
        val originalAccounts = widgets.getStringSet("accounts", null)
        check(!settings.contains("last") && !settings.contains("student"))
        val manager = AppWidgetManager.getInstance(app)
        val grant = instrumentation.uiAutomation.executeShellCommand(
            "appwidget grantbind --package ${app.packageName} --user 0"
        )
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val host = AppWidgetHost(app, 0x4d3b)
        val allocated = mutableListOf<Int>()
        val accountA = accountId("widget-transition-a")
        val accountB = accountId("widget-transition-b")
        val todayDate = today()
        val tomorrowDate = todayDate.plusDays(1)
        val now = System.currentTimeMillis()
        fun saveAccountPlan(id: String, alias: String, todayMeal: String, tomorrowMeal: String) {
            val store = PlanStore(app, id)
            store.put("alias", alias)
            val m1 = Meal(todayDate.toString(), "1", todayMeal, true, price = "4,90 €")
            val m2 = Meal(tomorrowDate.toString(), "1", tomorrowMeal, true, price = "5,10 €")
            val monToday = monday(todayDate)
            val monTomorrow = monday(tomorrowDate)
            if (monToday == monTomorrow) {
                store.save(Week(monToday.toString(), listOf(m1, m2), "22,00 €", now))
            } else {
                store.save(Week(monToday.toString(), listOf(m1), "22,00 €", now))
                store.save(Week(monTomorrow.toString(), listOf(m2), "22,00 €", now))
            }
        }
        fun allText(view: View): List<String> = buildList {
            if (view is TextView) add(view.text.toString())
            if (view is ViewGroup) for (i in 0 until view.childCount) addAll(allText(view.getChildAt(i)))
        }
        fun awaitWidgetTexts(checks: Map<Int, (List<String>) -> Boolean>) {
            val deadline = SystemClock.elapsedRealtime() + 6_000L
            var lastSnapshot: Map<Int, List<String>> = emptyMap()
            while (SystemClock.elapsedRealtime() < deadline) {
                val snapshot = mutableMapOf<Int, List<String>>()
                runBlocking(Dispatchers.Main) {
                    for (id in checks.keys) {
                        val view = host.createView(app, id, manager.getAppWidgetInfo(id))
                        snapshot[id] = allText(view)
                    }
                }
                lastSnapshot = snapshot
                if (checks.all { (id, predicate) -> predicate(snapshot.getValue(id)) }) return
                SystemClock.sleep(100)
            }
            fail("Widget transition mismatch: $lastSnapshot")
        }
        fun bind(provider: Class<out PlanWidget>, selection: String): Int {
            val id = host.allocateAppWidgetId()
            allocated += id
            assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, provider)))
            widgets.edit().putString("id:$id", selection).commit()
            return id
        }
        try {
            saveAccountPlan(accountA, "Konto Eins", "Tomatensuppe", "Käsespätzle")
            saveAccountPlan(accountB, "Konto Zwei", "Gulasch", "Pfannkuchen")

            // 1. Before login: example widgets in both sizes render demo data.
            widgets.edit().remove("accounts").commit()
            val exToday = bind(TodayWidget::class.java, "example:MIA")
            val exDays = bind(DaysWidget::class.java, "example:BEN")
            app.refreshWidgets()
            awaitWidgetTexts(mapOf(
                exToday to { texts -> "Mia" in texts && texts.any { it.startsWith("Demo") } && texts.none { "€" in it } },
                exDays to { texts -> "Ben" in texts && texts.any { it.startsWith("Demo") } && texts.none { "€" in it } }
            ))

            // 2. After login with Account A: examples turn into reconfigure prompts; Account A renders in both sizes.
            val aToday = bind(TodayWidget::class.java, accountA)
            val aDays = bind(DaysWidget::class.java, accountA)
            settings.edit().putString("last", accountA).commit()
            widgets.edit().putStringSet("accounts", setOf(accountA)).commit()
            app.refreshWidgets()
            awaitWidgetTexts(mapOf(
                exToday to { texts -> "Demo beendet" in texts && "Beispielwidget" in texts && "Konto wählen" in texts },
                exDays to { texts -> "Demo beendet" in texts && "Beispielwidget" in texts && "Konto wählen" in texts },
                aToday to { texts -> "Konto Eins" in texts && "Tomatensuppe" in texts && texts.none { "€" in it } },
                aDays to { texts -> "Konto Eins" in texts && "Tomatensuppe" in texts && "Käsespätzle" in texts && texts.none { "€" in it } }
            ))

            // 3. Account switch to Account B (both accounts present in parent mode): all 4 account widgets show their own plan.
            val bToday = bind(TodayWidget::class.java, accountB)
            val bDays = bind(DaysWidget::class.java, accountB)
            settings.edit().putString("last", accountB).commit()
            widgets.edit().putStringSet("accounts", setOf(accountA, accountB)).commit()
            app.refreshWidgets()
            awaitWidgetTexts(mapOf(
                aToday to { texts -> "Konto Eins" in texts && "Tomatensuppe" in texts && texts.none { "€" in it } },
                aDays to { texts -> "Konto Eins" in texts && "Tomatensuppe" in texts && "Käsespätzle" in texts && texts.none { "€" in it } },
                bToday to { texts -> "Konto Zwei" in texts && "Gulasch" in texts && texts.none { "€" in it } },
                bDays to { texts -> "Konto Zwei" in texts && "Gulasch" in texts && "Pfannkuchen" in texts && texts.none { "€" in it } }
            ))

            // 4. Student lock enabled on active Account B: Account B stays visible in both sizes; Account A & examples lock.
            settings.edit().putBoolean("student", true).commit()
            app.refreshWidgets()
            awaitWidgetTexts(mapOf(
                bToday to { texts -> "Konto Zwei" in texts && "Gulasch" in texts && texts.none { "€" in it } },
                bDays to { texts -> "Konto Zwei" in texts && "Gulasch" in texts && "Pfannkuchen" in texts && texts.none { "€" in it } },
                aToday to { texts -> "Konto nicht aktiv" in texts && "App öffnen" in texts && "Tomatensuppe" !in texts },
                aDays to { texts -> "Konto nicht aktiv" in texts && "App öffnen" in texts && "Tomatensuppe" !in texts && "Käsespätzle" !in texts },
                exToday to { texts -> "Konto nicht aktiv" in texts && "App öffnen" in texts },
                exDays to { texts -> "Konto nicht aktiv" in texts && "App öffnen" in texts }
            ))

            // 5. Student lock lifted: Account A widgets and example reconfigure prompts recover in both sizes.
            settings.edit().putBoolean("student", false).commit()
            app.refreshWidgets()
            awaitWidgetTexts(mapOf(
                aToday to { texts -> "Konto Eins" in texts && "Tomatensuppe" in texts },
                aDays to { texts -> "Konto Eins" in texts && "Tomatensuppe" in texts && "Käsespätzle" in texts },
                exToday to { texts -> "Demo beendet" in texts && "Beispielwidget" in texts && "Konto wählen" in texts },
                exDays to { texts -> "Demo beendet" in texts && "Beispielwidget" in texts && "Konto wählen" in texts }
            ))
        } finally {
            allocated.forEach { id ->
                host.deleteAppWidgetId(id)
                widgets.edit().remove("id:$id").commit()
            }
            host.deleteHost()
            settings.edit().remove("last").remove("student").commit()
            widgets.edit().putStringSet("accounts", originalAccounts).commit()
            PlanStore(app, accountA).clear()
            PlanStore(app, accountB).clear()
            app.releaseAccent(accountA, false)
            app.releaseAccent(accountB, false)
        }
    }
}
