package org.mensaplan.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.os.ParcelFileDescriptor
import android.widget.TextView
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import java.util.concurrent.ConcurrentHashMap
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class DemoArchiveWidgetUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as Application
    private val ui = instrumentation.uiAutomation.apply {
        serviceInfo = serviceInfo?.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    }

    private fun allNodes(): List<AccessibilityNodeInfo> {
        val list = mutableListOf<AccessibilityNodeInfo>()
        val appWindows = ui.windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .sortedByDescending { (if (it.isActive) 10_000 else 0) + (if (it.isFocused) 5_000 else 0) + it.layer }
        val roots = buildList {
            for (window in appWindows) {
                val root = window.root
                if (root != null && none { it == root }) add(root)
            }
            ui.rootInActiveWindow?.let { active -> if (none { it == active }) add(active) }
        }
        if (roots.isEmpty()) {
            try { ui.waitForIdle(100, 500) } catch (_: Exception) {}
        }
        for (root in roots) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                list.add(node)
                for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
            }
        }
        return list
    }

    private fun labelsOf(node: AccessibilityNodeInfo) =
        listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).filter { it.isNotBlank() }

    private fun visibleTexts() = allNodes().filter { it.isVisibleToUser }.flatMap(::labelsOf)

    private fun dismissTour(nodes: List<AccessibilityNodeInfo>): Boolean {
        val close = nodes.firstOrNull {
            it.isVisibleToUser && "Schließen" in labelsOf(it) &&
                nodes.any { other -> other.isVisibleToUser && labelsOf(other).any { text -> text.contains(" / ") } }
        } ?: return false
        val target = generateSequence(close) { it.parent }.firstOrNull { it.isClickable && it.isEnabled } ?: return false
        return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun verticalScroll(nodes: List<AccessibilityNodeInfo>, down: Boolean) {
        val action = if (down) AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN
            else AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP
        val target = nodes.lastOrNull { node ->
            node.isScrollable && node.actionList.any { it.id == action.id }
        }
        if (target != null) {
            target.performAction(action.id)
        } else {
            nodes.lastOrNull { it.isScrollable }?.performAction(
                if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            )
        }
    }

    private fun waitForText(timeoutMs: Long = 10_000L, predicate: (String) -> Boolean): AccessibilityNodeInfo {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            val nodes = allNodes()
            if (dismissTour(nodes)) {
                SystemClock.sleep(150)
                continue
            }
            val found = nodes.firstOrNull { it.isVisibleToUser && labelsOf(it).any(predicate) }
            if (found != null) return found
            SystemClock.sleep(100)
        }
        error("Node not found. Visible texts: " + visibleTexts().distinct())
    }

    private fun waitUntilGone(label: String, timeoutMs: Long = 5_000L) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (visibleTexts().none { it == label || it.contains(label) }) return
            SystemClock.sleep(100)
        }
        error("Still visible: $label")
    }

    private fun click(label: String, exact: Boolean = true, scrollDown: Boolean = false) {
        val deadline = SystemClock.elapsedRealtime() + 15_000L
        var lastScroll = 0L
        while (SystemClock.elapsedRealtime() < deadline) {
            val nodes = allNodes()
            if (dismissTour(nodes)) {
                SystemClock.sleep(150)
                continue
            }
            val node = nodes.firstOrNull {
                it.isVisibleToUser && labelsOf(it).any { text -> if (exact) text == label else text.contains(label) }
            }
            if (node != null) {
                val target = generateSequence(node) { it.parent }.firstOrNull { it.isClickable && it.isEnabled }
                if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
            } else {
                val now = SystemClock.elapsedRealtime()
                if (now - lastScroll >= 650L) {
                    if (label == "Widget-Vorschau öffnen") {
                        verticalScroll(nodes, down = false)
                        lastScroll = now
                    } else if (scrollDown) {
                        verticalScroll(nodes, down = true)
                        lastScroll = now
                    }
                }
            }
            SystemClock.sleep(100)
        }
        error("Clickable missing: $label. Visible: " + visibleTexts().distinct())
    }

    private fun fillPins(vararg values: String) {
        val deadline = SystemClock.elapsedRealtime() + 10_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            val fields = allNodes().filter { it.isVisibleToUser && it.isEditable }
            if (fields.size >= values.size) {
                values.forEachIndexed { index, pin ->
                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, pin)
                    }
                    assertTrue(fields[index].performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
                }
                return
            }
            SystemClock.sleep(100)
        }
        error("Expected ${values.size} editable PIN fields")
    }

    @Test fun privacyPolicyIsAccessibleBeforeLogin() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Datenschutz", scrollDown = true)
            waitForText { it == "Datenschutzerklärung für Mahlzeit" }
            waitForText { it.contains("unabhängige, inoffizielle App für meinIBS") }
            // Large fonts require more pages. Read the dialog's current accessibility
            // tree after scrolling, even if Android cached the preceding page.
            val deadline = SystemClock.elapsedRealtime() + 30_000L
            while (true) {
                if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                val window = ui.rootInActiveWindow?.windowId
                val dialog = allNodes().filter { it.windowId == window }
                if (dialog.any { it.isVisibleToUser && labelsOf(it).any { text -> text.contains("Keine dieser Aktionen") } }) break
                check(SystemClock.elapsedRealtime() < deadline) { "End of privacy policy not reachable" }
                verticalScroll(dialog, down = true)
                SystemClock.sleep(350)
            }
            click("Schließen")
            waitUntilGone("Datenschutzerklärung für Mahlzeit")
        }
    }

    @Test fun privacyPolicyIsAccessibleFromTheWeeklyMenu() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Offline-Demo ansehen", scrollDown = true)
            waitForText { it.contains("Guthaben 24,50") }
            click("Datenschutz", scrollDown = true)
            waitForText { it == "Datenschutzerklärung für Mahlzeit" }
            click("Schließen")
            waitUntilGone("Datenschutzerklärung für Mahlzeit")
        }
    }

    @Test fun swipePreviewAndActiveDishHaveIdenticalHeights() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("Offline-Demo ansehen", scrollDown = true)
            waitForText { it.contains("Guthaben 24,50") }
            val widths = listOf(320, 360)
            val scales = listOf(1f, 1.6f)
            val flags = listOf(false, true)
            val expected = widths.size * scales.size * BookingAction.entries.size * flags.size * flags.size * flags.size
            val heights = ConcurrentHashMap<String, Int>()
            scenario.onActivity { activity ->
                val model = ViewModelProvider(activity)[PlanModel::class.java]
                val plan = requireNotNull(model.week)
                val meals = BookingAction.entries.map { action ->
                    plan.meals.first { model.allowedAction(it) == action }
                }
                activity.setContent {
                    MahlzeitTheme(false, model.accent) {
                        Box {
                            for (width in widths) for (scale in scales) {
                                val layout = PlanLayout(width.dp, 720.dp, scale)
                                val density = Density(LocalDensity.current.density, scale)
                                CompositionLocalProvider(LocalDensity provides density) {
                                    for (meal in meals) for (prices in flags) for (today in flags) for (active in flags) {
                                        val key = "$width/$scale/${meal.date}/${meal.line}/$prices/$today/$active"
                                        Column(Modifier.requiredWidth(width.dp - layout.margin * 2 - layout.inset * 2)
                                            .onSizeChanged { heights[key] = it.height }) {
                                            Dish(model, plan, meal, plan, active, null, prices, 0, layout, todayCard = today)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val deadline = SystemClock.elapsedRealtime() + 5000
            while (heights.size < expected && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(20)
            assertEquals(expected, heights.size)
            for ((key, height) in heights) if (key.endsWith("/true")) {
                assertTrue(height > 0)
                assertEquals(key, height, heights[key.removeSuffix("true") + "false"])
            }
        }
    }

    @Test fun demoImportAddsReadOnlyWeeksToOneAccount() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Offline-Demo ansehen", scrollDown = true)
            click("Demo-Archiv öffnen")
            click("Import testen")
            click("Abbrechen")
            waitForText { it == "Demo-Archiv" }
            click("Import testen")
            click("Offline importieren")
            waitForText { it.contains("2 Beispielwochen hinzugefügt") }
            if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
            click("Demo-Archiv öffnen")
            click("Archiv · KW 14", exact = false, scrollDown = true)
            waitForText { it.contains("Demo-Archiv · Vergangene Woche") }
            // A narrow display may only fit the controls above the first meal.
            val scroll = visibleTexts().none { it.contains("Gemüselasagne") }
            if (scroll) verticalScroll(allNodes(), down = true)
            waitForText { it.contains("Gemüselasagne") }
            assertFalse(visibleTexts().any { it.startsWith("Bestellen") || it.startsWith("Stornieren") })
            if (scroll) {
                ui.waitForIdle(150, 1000)
                verticalScroll(allNodes(), down = false)
            }
            click("Ben")
            waitForText { it.contains("Guthaben 18,30") }
            click("Demo-Archiv öffnen")
            waitForText { it == "Import testen" }
            click("Schließen")
            click("Demo beenden")
        }
    }

    @Test fun launcherCanConfigureBothExamplesWithoutAnAccount() {
        val manager = AppWidgetManager.getInstance(app)
        val widgets = app.getSharedPreferences("widgets", 0)
        val before = widgets.all.toMap()
        check(widgets.getStringSet("accounts", null).isNullOrEmpty())
        val grant = ui.executeShellCommand("appwidget grantbind --package ${app.packageName} --user 0")
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val host = AppWidgetHost(app, 0x4d39)
        val ids = mutableListOf<Int>()
        try {
            for ((provider, sample) in listOf(TodayWidget::class.java to DemoAccount.MIA,
                DaysWidget::class.java to DemoAccount.BEN)) {
                val id = host.allocateAppWidgetId()
                ids.add(id)
                val component = ComponentName(app, provider)
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, component))
                val info = manager.getAppWidgetInfo(id)
                assertEquals(component, info.provider)
                assertEquals(ComponentName(app, WidgetSetup::class.java), info.configure)
                val title = if (provider == TodayWidget::class.java) R.string.widget_today else R.string.widget_days
                assertEquals(app.getString(title), info.loadLabel(app.packageManager))
                val intent = Intent(app, WidgetSetup::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                ActivityScenario.launch<WidgetSetup>(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
                    click("Demo · ${sample.label}", scrollDown = true)
                    val deadline = SystemClock.elapsedRealtime() + 5000
                    while (scenario.state != Lifecycle.State.DESTROYED && SystemClock.elapsedRealtime() < deadline) {
                        SystemClock.sleep(50)
                    }
                    assertEquals(Lifecycle.State.DESTROYED, scenario.state)
                }
                assertEquals(sample, app.exampleWidget(id))
                assertNull(app.widgetAccount(id))
                runBlocking(Dispatchers.Main) {
                    val view = host.createView(app, id, manager.getAppWidgetInfo(id))
                    assertEquals(sample.label, view.findViewById<TextView>(R.id.widget_name).text.toString())
                    assertTrue(view.findViewById<TextView>(R.id.widget_date).text.startsWith("Demo"))
                }
            }
            assertEquals(DemoAccount.MIA, app.exampleWidget(ids.first()))
            assertTrue(widgets.getStringSet("accounts", null).isNullOrEmpty())
        } finally {
            ids.forEach { host.deleteAppWidgetId(it) }
            host.deleteHost()
            val until = SystemClock.elapsedRealtime() + 3000
            while (widgets.all != before && SystemClock.elapsedRealtime() < until) SystemClock.sleep(50)
            assertEquals(before, widgets.all)
        }
    }

    @Test fun demoArchiveAndWidgetPreviewWorkAcrossAccountsAndStudentMode() {
        val widgets = app.getSharedPreferences("widgets", 0)
        val settings = app.getSharedPreferences("settings", 0)
        val originalWidgets = widgets.all.toMap()
        check(!settings.contains("student"))

        ActivityScenario.launch(MainActivity::class.java).use {
            click("Offline-Demo ansehen", scrollDown = true)
            waitForText { it.contains("Guthaben 24,50") }

            // Open Demo Archive and verify no online import is offered.
            click("Demo-Archiv öffnen")
            waitForText { it == "Demo-Archiv" }
            val archiveDialogTexts = visibleTexts()
            assertFalse(archiveDialogTexts.any { it == "Archiv importieren" })
            assertTrue(archiveDialogTexts.any { it.contains("Archiv · KW 17") })
            assertTrue(archiveDialogTexts.any { it.contains("Archiv · KW 16") })

            click("Archiv · KW 17", exact = false)
            waitForText { it.contains("Demo-Archiv · Vergangene Woche") }
            waitForText { it.contains("Guthaben unbekannt") }
            waitForText { it.contains("Nudelauflauf") }
            val miaArchiveTexts = visibleTexts()
            assertFalse(miaArchiveTexts.any { it.startsWith("Bestellen") || it.startsWith("Umbuchen") || it.startsWith("Stornieren") })

            // Switch to Ben while staying on archive week KW 17.
            click("Ben")
            waitForText { it.contains("Rinderhacksteak") }

            // Return to current demo week (KW 18) via WeekBar "Heute" and switch back to Mia.
            click("Heute")
            waitUntilGone("Demo-Archiv · Vergangene Woche")
            click("Mia")
            waitForText { it.contains("Guthaben 24,50") }

            click("Widget-Vorschau öffnen")
            waitForText { it == "Keine Bestellung" }
            assertFalse(visibleTexts().any { it.contains("Kartoffelgratin") || it.contains("Salatteller") })
            click("Schließen", scrollDown = true)
            waitUntilGone("Widget-Vorschau (Demo)")

            // Book Thursday's Kartoffelgratin so Tomorrow in Mia's widget preview turns booked.
            click("Bestellen · 3,90", exact = false, scrollDown = true)
            waitForText { it == "Bestellen?" }
            click("In der Demo bestätigen")
            waitUntilGone("Bestellen?")

            // Scroll back to top and open Widget Preview for both sizes.
            click("Widget-Vorschau öffnen")
            waitForText { it == "Widget-Vorschau (Demo)" }
            waitForText { it == app.getString(R.string.widget_today) }
            waitForText { it == app.getString(R.string.widget_days) }
            waitForText { it == "Heute · Mia" }
            waitForText { it.contains("Morgen · 30.04.") }
            val miaWidgetTexts = visibleTexts()
            assertTrue(miaWidgetTexts.any { it.contains("Linsencurry") })
            assertTrue(miaWidgetTexts.any { it.contains("Kartoffelgratin") })
            assertFalse(miaWidgetTexts.any { it.contains("€") })
            assertFalse(miaWidgetTexts.any { it.contains("Keine Bestellung") })

            // Switch preview to Ben and verify his own bookings without prices.
            val switchDeadline = SystemClock.elapsedRealtime() + 10_000L
            while (SystemClock.elapsedRealtime() < switchDeadline && visibleTexts().none { it == "Heute · Ben" }) {
                click("Ben")
                SystemClock.sleep(300)
            }
            waitForText { it == "Heute · Ben" }
            waitForText { it.contains("Gemüserisotto") }
            waitForText { it.contains("Salatteller") }
            assertFalse(visibleTexts().any { it.contains("€") })

            click("Schließen", scrollDown = true)
            waitUntilGone("Widget-Vorschau (Demo)")

            // Activate Demo Student Mode and verify widget preview only shows active account (Mia).
            click("Demo-Schülermodus öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("PIN festlegen und Schülermodus aktivieren", scrollDown = true)
            fillPins("12345", "12345")
            click("PIN speichern und aktivieren")
            waitForText { it == "Demo-Schülermodus aktiv, mit Demo-PIN öffnen" }
            assertFalse(visibleTexts().any { it == "Demo-Archiv öffnen" })

            click("Widget-Vorschau öffnen")
            waitForText { it == "Widget-Vorschau (Demo)" }
            waitForText { it == "Mia · aktives Konto" }
            val studentWidgetTexts = visibleTexts()
            assertTrue(studentWidgetTexts.any { it.contains("Im Schülermodus ist nur das aktive Konto sichtbar.") })
            assertFalse(studentWidgetTexts.any { it == "Ben" || it == "Heute · Ben" })
            assertFalse(studentWidgetTexts.any { it.contains("€") })
            click("Schließen", scrollDown = true)
            waitUntilGone("Widget-Vorschau (Demo)")

            // Unlock DemoStudentSheet with PIN and confirm Archive is reachable there.
            click("Demo-Schülermodus aktiv, mit Demo-PIN öffnen")
            fillPins("12345")
            click("Öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("Archiv")
            waitForText { it == "Demo-Archiv" }
            click("Schließen")
            waitUntilGone("Demo-Archiv")

            // Exit Demo and confirm real widget storage stayed untouched.
            click("Demo beenden")
            waitForText { it == "Offline-Demo ansehen" }
            assertEquals(originalWidgets, widgets.all)
            assertFalse(settings.contains("student"))
        }
    }

    private fun waitForWidgetAccount(id: Int, expected: String?, timeoutMs: Long = 5_000L) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (app.widgetAccount(id) == expected) return
            SystemClock.sleep(50)
        }
        assertEquals(expected, app.widgetAccount(id))
    }

    private fun waitForScenarioDestroyed(scenario: ActivityScenario<WidgetSetup>, timeoutMs: Long = 5_000L) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (scenario.state != Lifecycle.State.DESTROYED && SystemClock.elapsedRealtime() < deadline) {
            SystemClock.sleep(50)
        }
        assertEquals(Lifecycle.State.DESTROYED, scenario.state)
    }

    @Test fun widgetSetupHandlesOneTwoAndThreeAccountsAcrossBothSizesAndReconfigure() {
        val manager = AppWidgetManager.getInstance(app)
        val widgets = app.getSharedPreferences("widgets", 0)
        val settings = app.getSharedPreferences("settings", 0)
        val originalWidgets = widgets.all.toMap()
        check(!settings.contains("last") && !settings.contains("student"))
        val grant = ui.executeShellCommand("appwidget grantbind --package ${app.packageName} --user 0")
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val host = AppWidgetHost(app, 0x4d41)
        val allocated = mutableListOf<Int>()
        val a = accountId("setup-alpha")
        val b = accountId("setup-beta")
        val c = accountId("setup-gamma")
        val allIds = listOf(a, b, c)
        val originalAppearance = settings.getString("appearance", null)
        try {
            settings.edit().putString("appearance", Appearance.SYSTEM.name).commit()
            PlanStore(app, a).put("alias", "Konto Alpha")
            PlanStore(app, b).put("alias", "Konto Beta")
            PlanStore(app, c).put("alias", "Konto Gamma")
            app.saveAccent(a, AccountAccent.DENIM)
            app.saveAccent(b, AccountAccent.PETROL)
            app.saveAccent(c, AccountAccent.PLUM)

            val specs = listOf(
                Triple(TodayWidget::class.java, listOf(a), Triple(a, "Konto Alpha", AccountAccent.DENIM)),
                Triple(TodayWidget::class.java, listOf(a, b), Triple(b, "Konto Beta", AccountAccent.PETROL)),
                Triple(TodayWidget::class.java, listOf(a, b, c), Triple(c, "Konto Gamma", AccountAccent.PLUM)),
                Triple(DaysWidget::class.java, listOf(a), Triple(a, "Konto Alpha", AccountAccent.DENIM)),
                Triple(DaysWidget::class.java, listOf(a, b), Triple(b, "Konto Beta", AccountAccent.PETROL)),
                Triple(DaysWidget::class.java, listOf(a, b, c), Triple(c, "Konto Gamma", AccountAccent.PLUM))
            )
            for ((provider, available, choice) in specs) {
                val (targetId, targetAlias, targetAccent) = choice
                settings.edit().putString("last", a).commit()
                widgets.edit().putStringSet("accounts", available.toSet()).commit()
                val id = host.allocateAppWidgetId()
                allocated += id
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, provider)))
                val intent = Intent(app, WidgetSetup::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ActivityScenario.launch<WidgetSetup>(intent).use { scenario ->
                    waitForText { it.contains("Startbildschirm-App") && it.contains("Anzeigenamen") && it.contains("Bestellstatus") }
                    waitForText { it == "Konto Alpha · aktiv" }
                    if (b in available) waitForText { it == "Konto Beta" }
                    if (c in available) waitForText { it == "Konto Gamma" }
                    click(targetAlias, exact = false, scrollDown = true)
                    waitForScenarioDestroyed(scenario)
                }
                waitForWidgetAccount(id, targetId)
                assertEquals(targetAccent, app.accountAccent(targetId))
                runBlocking(Dispatchers.Main) {
                    val dark = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                    val view = host.createView(app, id, manager.getAppWidgetInfo(id))
                    val nameView = view.findViewById<TextView>(R.id.widget_name)
                    assertEquals(targetAlias, nameView.text.toString())
                    assertEquals(targetAccent.colors(dark).primary.toArgb(), nameView.currentTextColor)
                }
            }

            // Reconfigure an existing widget: cancel keeps mapping, selecting another updates it.
            val existing = allocated.last()
            val reconfigureIntent = Intent(app, WidgetSetup::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, existing)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ActivityScenario.launch<WidgetSetup>(reconfigureIntent).use { scenario ->
                waitForText { it == "Konto Alpha · aktiv" }
                waitForText { it == "Konto Gamma" }
                click("Abbrechen", scrollDown = true)
                waitForScenarioDestroyed(scenario)
            }
            assertEquals(c, app.widgetAccount(existing))

            ActivityScenario.launch<WidgetSetup>(reconfigureIntent).use { scenario ->
                waitForText { it == "Konto Alpha · aktiv" }
                click("Konto Alpha · aktiv")
                waitForScenarioDestroyed(scenario)
            }
            waitForWidgetAccount(existing, a)
            runBlocking(Dispatchers.Main) {
                val view = host.createView(app, existing, manager.getAppWidgetInfo(existing))
                assertEquals("Konto Alpha", view.findViewById<TextView>(R.id.widget_name).text.toString())
            }
        } finally {
            allocated.forEach { id ->
                host.deleteAppWidgetId(id)
                widgets.edit().remove("id:$id").commit()
            }
            host.deleteHost()
            settings.edit().remove("last").remove("student").putString("appearance", originalAppearance).commit()
            widgets.edit().clear().commit()
            originalWidgets.forEach { (k, v) ->
                @Suppress("UNCHECKED_CAST")
                when (v) {
                    is String -> widgets.edit().putString(k, v).commit()
                    is Set<*> -> widgets.edit().putStringSet(k, v as Set<String>).commit()
                }
            }
            allIds.forEach {
                PlanStore(app, it).clear()
                app.releaseAccent(it, false)
            }
        }
    }

    @Test fun widgetSetupRefreshesAliasActiveAccountStudentModeAndLogoutAfterBackground() {
        val manager = AppWidgetManager.getInstance(app)
        val widgets = app.getSharedPreferences("widgets", 0)
        val settings = app.getSharedPreferences("settings", 0)
        val originalWidgets = widgets.all.toMap()
        check(!settings.contains("last") && !settings.contains("student"))
        val grant = ui.executeShellCommand("appwidget grantbind --package ${app.packageName} --user 0")
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val host = AppWidgetHost(app, 0x4d42)
        val allocated = mutableListOf<Int>()
        val a = accountId("refresh-alpha")
        val b = accountId("refresh-beta")
        try {
            for (provider in listOf(TodayWidget::class.java, DaysWidget::class.java)) {
                val id = host.allocateAppWidgetId()
                allocated += id
                settings.edit().putString("last", a).remove("student").commit()
                widgets.edit().putStringSet("accounts", setOf(a, b)).commit()
                PlanStore(app, a).put("alias", "Review Alpha")
                PlanStore(app, b).put("alias", "Review Beta")
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, provider)))
                val intent = Intent(app, WidgetSetup::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                ActivityScenario.launch<WidgetSetup>(intent).use { scenario ->
                    waitForText { it == "Review Alpha · aktiv" }
                    waitForText { it == "Review Beta" }

                    // Background: rename Beta and switch active account to Beta.
                    scenario.moveToState(Lifecycle.State.CREATED)
                    PlanStore(app, b).put("alias", "Beta Neu")
                    settings.edit().putString("last", b).commit()
                    scenario.moveToState(Lifecycle.State.RESUMED)
                    if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                    waitForText { it == "Beta Neu · aktiv" }
                    waitForText { it == "Review Alpha" }
                    assertFalse(visibleTexts().any { it == "Review Beta" || it == "Review Alpha · aktiv" })

                    // Background: enable student mode -> non-active account must vanish.
                    scenario.moveToState(Lifecycle.State.CREATED)
                    assertTrue(settings.saveStudentMode(true))
                    scenario.moveToState(Lifecycle.State.RESUMED)
                    if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                    waitForText { it == "Beta Neu · aktiv" }
                    waitUntilGone("Review Alpha")

                    // Background: disable student mode -> second account returns.
                    scenario.moveToState(Lifecycle.State.CREATED)
                    assertTrue(settings.saveStudentMode(false))
                    scenario.moveToState(Lifecycle.State.RESUMED)
                    if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                    waitForText { it == "Beta Neu · aktiv" }
                    waitForText { it == "Review Alpha" }

                    // Background: log out all accounts -> old aliases must vanish, example picker appears.
                    scenario.moveToState(Lifecycle.State.CREATED)
                    settings.edit().remove("last").commit()
                    app.removeWidgetAccount(null, all = true)
                    scenario.moveToState(Lifecycle.State.RESUMED)
                    if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                    waitForText { it == "Demo · Mia" }
                    assertFalse(visibleTexts().any { it.contains("Review Alpha") || it.contains("Beta Neu") })

                    // Background: sign back into Beta only and verify final selection stores Beta.
                    scenario.moveToState(Lifecycle.State.CREATED)
                    settings.edit().putString("last", b).commit()
                    widgets.edit().putStringSet("accounts", setOf(b)).commit()
                    scenario.moveToState(Lifecycle.State.RESUMED)
                    if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                    waitForText { it == "Beta Neu · aktiv" }
                    click("Beta Neu · aktiv")
                    waitForScenarioDestroyed(scenario)
                }
                waitForWidgetAccount(id, b)
            }
        } finally {
            allocated.forEach { id ->
                host.deleteAppWidgetId(id)
                widgets.edit().remove("id:$id").commit()
            }
            host.deleteHost()
            settings.edit().remove("last").remove("student").commit()
            widgets.edit().clear().commit()
            originalWidgets.forEach { (k, v) ->
                @Suppress("UNCHECKED_CAST")
                when (v) {
                    is String -> widgets.edit().putString(k, v).commit()
                    is Set<*> -> widgets.edit().putStringSet(k, v as Set<String>).commit()
                }
            }
            PlanStore(app, a).clear()
            PlanStore(app, b).clear()
            app.releaseAccent(a, false)
            app.releaseAccent(b, false)
        }
    }

    @Test fun staleExampleWidgetIntentShowsReconfigureDialogAndOpensWidgetSetup() {
        val manager = AppWidgetManager.getInstance(app)
        val widgets = app.getSharedPreferences("widgets", 0)
        val settings = app.getSharedPreferences("settings", 0)
        val originalWidgets = widgets.all.toMap()
        check(!settings.contains("last") && !settings.contains("student"))
        val grant = ui.executeShellCommand("appwidget grantbind --package ${app.packageName} --user 0")
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val host = AppWidgetHost(app, 0x4d43)
        val allocated = mutableListOf<Int>()
        val account = accountId("stale-example-ui")
        try {
            val start = initialWeek(today())
            PlanStore(app, account).put("alias", "Eigenes Konto")
            PlanStore(app, account).save(Week(start.toString(), listOf(Meal(maxOf(start, today()).toString(), "1", "Echtes Gericht", true))))
            settings.edit().putString("last", account).commit()
            widgets.edit().putStringSet("accounts", setOf(account)).commit()

            for ((provider, example) in listOf(TodayWidget::class.java to "example:BEN", DaysWidget::class.java to "example:MIA")) {
                val id = host.allocateAppWidgetId()
                allocated += id
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, provider)))
                widgets.edit().putString("id:$id", example).commit()

                val intent = Intent(app, MainActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ActivityScenario.launch<MainActivity>(intent).use {
                    waitForText { it == "Beispielwidget neu einrichten" }
                    waitForText { it == "Konto wählen" }
                    click("Konto wählen")
                    waitForText { it == "Eigenes Konto · aktiv" }
                    click("Eigenes Konto · aktiv")
                    waitForWidgetAccount(id, account)
                    assertFalse(app.reconfigurableExampleWidget(id))
                }
            }
        } finally {
            allocated.forEach { id ->
                host.deleteAppWidgetId(id)
                widgets.edit().remove("id:$id").commit()
            }
            host.deleteHost()
            settings.edit().remove("last").remove("student").commit()
            widgets.edit().clear().commit()
            originalWidgets.forEach { (k, v) ->
                @Suppress("UNCHECKED_CAST")
                when (v) {
                    is String -> widgets.edit().putString(k, v).commit()
                    is Set<*> -> widgets.edit().putStringSet(k, v as Set<String>).commit()
                }
            }
            PlanStore(app, account).clear()
            app.releaseAccent(account, false)
        }
    }

    @Test fun backgroundReturnAndWidgetIntentClearPendingConfirmation() {
        val manager = AppWidgetManager.getInstance(app)
        val widgets = app.getSharedPreferences("widgets", 0)
        val settings = app.getSharedPreferences("settings", 0)
        val originalWidgets = widgets.all.toMap()
        check(!settings.contains("last") && !settings.contains("student"))
        val grant = ui.executeShellCommand("appwidget grantbind --package ${app.packageName} --user 0")
        ParcelFileDescriptor.AutoCloseInputStream(grant).use { it.readBytes() }
        val host = AppWidgetHost(app, 0x4d44)
        val widgetId = host.allocateAppWidgetId()
        try {
            assertTrue(manager.bindAppWidgetIdIfAllowed(widgetId, ComponentName(app, DaysWidget::class.java)))
            widgets.edit().putString("id:$widgetId", "example:BEN").commit()

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                click("Offline-Demo ansehen", scrollDown = true)
                waitForText { it.contains("Guthaben 24,50") }

                // Open confirmation dialog, move app to background (CREATED), return -> old confirmation must be gone.
                click("Bestellen · 3,90", exact = false, scrollDown = true)
                waitForText { it == "Bestellen?" }
                scenario.moveToState(Lifecycle.State.CREATED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                waitUntilGone("Bestellen?")
                waitForText { it.startsWith("Bestellen · 3,90") }

                // Repeat with STARTED (e.g. leaving foreground for WidgetSetup/overlay) -> old confirmation must be gone.
                click("Bestellen · 3,90", exact = false, scrollDown = true)
                waitForText { it == "Bestellen?" }
                scenario.moveToState(Lifecycle.State.STARTED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                waitUntilGone("Bestellen?")
                waitForText { it.startsWith("Bestellen · 3,90") }

                // Open confirmation again and launch DaysWidget example intent -> clears dialog and switches to Ben.
                click("Bestellen · 3,90", exact = false, scrollDown = true)
                waitForText { it == "Bestellen?" }
                app.startActivity(Intent(app, MainActivity::class.java)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                if (android.os.Build.VERSION.SDK_INT >= 33) ui.clearCache()
                waitUntilGone("Bestellen?")
                waitForText { it.contains("Guthaben 18,30") }

                click("Demo beenden")
                waitForText { it == "Offline-Demo ansehen" }
            }
        } finally {
            host.deleteAppWidgetId(widgetId)
            host.deleteHost()
            widgets.edit().clear().commit()
            originalWidgets.forEach { (k, v) ->
                @Suppress("UNCHECKED_CAST")
                when (v) {
                    is String -> widgets.edit().putString(k, v).commit()
                    is Set<*> -> widgets.edit().putStringSet(k, v as Set<String>).commit()
                }
            }
        }
    }
}
