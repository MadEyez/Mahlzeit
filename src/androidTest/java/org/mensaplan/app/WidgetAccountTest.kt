package org.mensaplan.app

import android.app.Application
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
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
}
