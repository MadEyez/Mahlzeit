package org.mensaplan.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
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

            // Book Thursday's Kartoffelgratin so Tomorrow in Mia's widget preview turns booked.
            click("Bestellen · 3,90", exact = false, scrollDown = true)
            waitForText { it == "Bestellen?" }
            click("In der Demo bestätigen")
            waitUntilGone("Bestellen?")

            // Scroll back to top and open Widget Preview for both sizes.
            click("Widget-Vorschau öffnen")
            waitForText { it == "Widget-Vorschau (Demo)" }
            waitForText { it == "Mahlzeit · Heute" }
            waitForText { it == "Mahlzeit · Heute und morgen" }
            waitForText { it == "Heute · Mia" }
            waitForText { it.contains("Morgen · 30.04.") }
            val miaWidgetTexts = visibleTexts()
            assertTrue(miaWidgetTexts.any { it.contains("Linsencurry") })
            assertTrue(miaWidgetTexts.any { it.contains("Kartoffelgratin") })
            assertFalse(miaWidgetTexts.any { it.contains("€") })
            assertFalse(miaWidgetTexts.any { it.contains("Nicht gebucht") })

            // Switch preview to Ben and verify separate unbooked/booked state without prices.
            val switchDeadline = SystemClock.elapsedRealtime() + 10_000L
            while (SystemClock.elapsedRealtime() < switchDeadline && visibleTexts().none { it == "Heute · Ben" }) {
                click("Ben")
                SystemClock.sleep(300)
            }
            waitForText { it == "Heute · Ben" }
            waitForText { it.contains("Nicht gebucht +1") }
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
}
