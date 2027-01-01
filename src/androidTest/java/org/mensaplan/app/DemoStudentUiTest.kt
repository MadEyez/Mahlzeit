package org.mensaplan.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class DemoStudentUiTest {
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

    private fun dismissTour(nodes: List<AccessibilityNodeInfo>): Boolean {
        val close = nodes.firstOrNull {
            it.isVisibleToUser && "Schließen" in labelsOf(it) &&
                nodes.any { other -> other.isVisibleToUser && labelsOf(other).any { text -> text.contains(" / ") } }
        } ?: return false
        val target = generateSequence(close) { it.parent }.firstOrNull { it.isClickable && it.isEnabled } ?: return false
        return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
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

    private fun click(label: String, exact: Boolean = true) {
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
                    if (label == "Demo beenden" || label == "Demo-Schülermodus aktiv, mit Demo-PIN öffnen") {
                        // A fixed number of scrolls can be consumed by the outgoing dialog.
                        verticalScroll(nodes, down = false)
                        lastScroll = now
                    } else if (label.startsWith("Umbuchen") || label in listOf(
                        "Offline-Demo ansehen", "Rechte im Schülermodus", "PIN festlegen und Schülermodus aktivieren",
                        "PIN ändern", "Favoriten ändern", "Symbole ändern", "Erscheinungsbild ändern",
                        "Essenspreise anzeigen", "Guthaben anzeigen", "Demo zurücksetzen"
                    )) {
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

    private fun visibleTexts() = allNodes().filter { it.isVisibleToUser }.flatMap(::labelsOf)

    private fun dismissSheet() {
        val deadline = SystemClock.elapsedRealtime() + 10_000L
        var lastAction = 0L
        val planMarkers = setOf(
            "Demo-Schülermodus aktiv, mit Demo-PIN öffnen",
            "Demo-Schülermodus öffnen",
            "Widget-Vorschau öffnen",
            "Demo beenden"
        )
        while (SystemClock.elapsedRealtime() < deadline) {
            val nodes = allNodes()
            val texts = nodes.filter { it.isVisibleToUser }.flatMap(::labelsOf)
            val sheetOpen = "Schülermodus (Demo)" in texts
            if (!sheetOpen && texts.any { it in planMarkers }) return
            val now = SystemClock.elapsedRealtime()
            if (sheetOpen && now - lastAction >= 1_200L) {
                val scrim = nodes.firstOrNull {
                    it.isVisibleToUser && it.isClickable && it.isEnabled && "Close sheet" in labelsOf(it)
                }
                if (scrim == null || !scrim.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                }
                lastAction = now
            }
            SystemClock.sleep(150)
        }
        error("Sheet did not close. Visible: " + visibleTexts().distinct())
    }

    private fun waitUntilGone(label: String, timeoutMs: Long = 5_000L) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (visibleTexts().none { it == label || it.contains(label) }) return
            SystemClock.sleep(100)
        }
        error("Still visible: $label")
    }

    @Test fun demoStudentModeEnforcesPinBackgroundLockChangeOnlyAndReset() {
        val settings = app.getSharedPreferences("settings", 0)
        val pinVault = LoginVault(app, "student-pin-v1")
        check(!settings.contains("student") && !settings.contains("studentPermissions") && !pinVault.contains("student"))

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("Offline-Demo ansehen")
            waitForText { it.contains("Guthaben 24,50") }
            waitForText { it == "Ben" }

            click("Demo-Schülermodus öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("PIN festlegen und Schülermodus aktivieren")
            fillPins("12345", "12345")
            click("PIN speichern und aktivieren")

            waitForText { it == "Demo-Schülermodus aktiv, mit Demo-PIN öffnen" }
            waitUntilGone("Guthaben 24,50")
            assertFalse(visibleTexts().any { it == "Ben" })

            // Unlock with Demo PIN, then simulate leaving the app (onPause -> lockStudentAccess).
            click("Demo-Schülermodus aktiv, mit Demo-PIN öffnen")
            fillPins("12345")
            click("Öffnen")
            waitForText { it == "Schülermodus (Demo)" }

            scenario.moveToState(Lifecycle.State.STARTED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            waitUntilGone("Schülermodus (Demo)")
            waitForText { it == "Demo-Schülermodus aktiv, mit Demo-PIN öffnen" }

            // Unlock again and configure "Nur Umbuchen" without THEME/PRICES/BALANCE.
            click("Demo-Schülermodus aktiv, mit Demo-PIN öffnen")
            fillPins("12345")
            click("Öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("Rechte im Schülermodus")
            click("Umbuchen")
            click("Favoriten ändern")
            click("Symbole ändern")
            click("Erscheinungsbild ändern")
            click("Speichern")
            waitUntilGone("Speichern")

            // Dismiss bottom sheet by pressing back, then scroll to Tuesday's "Umbuchen" button.
            dismissSheet()
            assertFalse(visibleTexts().any { it == "Erscheinungsbild ändern" })
            assertFalse(visibleTexts().any { it.contains("Guthaben") || it.contains("€") })

            fun headerBounds() = android.graphics.Rect().also { bounds ->
                waitForText { it == "Mahlzeit!" }.getBoundsInScreen(bounds)
            }
            val beforeBooking = headerBounds()
            click("Umbuchen")
            waitForText { it == "Umbuchen?" }
            val confirmHiddenPrices = visibleTexts()
            assertTrue(confirmHiddenPrices.any { it == "Bisher" })
            assertTrue(confirmHiddenPrices.any { it == "Neu" })
            assertFalse(confirmHiddenPrices.any { it.contains("€") })
            click("In der Demo bestätigen")
            waitUntilGone("Umbuchen?")
            val confirmation = "Demo · Buchung aktualisiert"
            waitForText { it.contains(confirmation) }
            assertEquals(beforeBooking, headerBounds())
            waitUntilGone(confirmation, timeoutMs = 8_000L)
            assertEquals(beforeBooking, headerBounds())

            // Verify no "Bestellen" button on unbooked Thursday and no "Stornieren" on booked Tuesday.
            verticalScroll(allNodes(), down = true)
            SystemClock.sleep(300)
            val afterChangeTexts = visibleTexts()
            assertFalse(afterChangeTexts.any { it.startsWith("Bestellen") })
            assertFalse(afterChangeTexts.any { it.startsWith("Stornieren") })
            assertFalse(afterChangeTexts.any { it.contains("€") })

            // Scroll back up, enable PRICES (without BALANCE) and check both prices in confirm dialog.
            click("Demo-Schülermodus aktiv, mit Demo-PIN öffnen")
            fillPins("12345")
            click("Öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("Rechte im Schülermodus")
            click("Essenspreise anzeigen")
            click("Speichern")
            waitUntilGone("Speichern")
            dismissSheet()
            assertFalse(visibleTexts().any { it.contains("Guthaben") })
            click("Umbuchen · ", exact = false)
            waitForText { it == "Umbuchen?" }
            val confirmWithPrices = visibleTexts()
            assertTrue(confirmWithPrices.any { it == "Bisher" })
            assertTrue(confirmWithPrices.any { it == "Neu" })
            assertTrue("Expected both meal prices in confirm dialog: $confirmWithPrices",
                confirmWithPrices.count { it.contains("€") } >= 2)
            click("Abbrechen")
            waitUntilGone("Umbuchen?")

            // Enable BALANCE (without PRICES) and change Demo PIN, then verify header balance without meal prices.
            click("Demo-Schülermodus aktiv, mit Demo-PIN öffnen")
            fillPins("12345")
            click("Öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("Rechte im Schülermodus")
            click("Essenspreise anzeigen")
            click("Guthaben anzeigen")
            click("Speichern")
            waitUntilGone("Speichern")
            click("PIN ändern")
            fillPins("12345", "54321", "54321")
            click("PIN speichern")
            waitUntilGone("PIN speichern")
            dismissSheet()
            val balanceLine = waitForText { it.contains("Guthaben ") && !it.contains("24,50") }
            assertTrue(labelsOf(balanceLine).any { it.contains("Guthaben") })
            assertFalse(visibleTexts().any { it.contains("3,50") || it.contains("3,60") || it.contains("3,80") || it.contains("4,10") })

            // Verify new Demo PIN unlocks after changing it, then reset from inside DemoStudentSheet.
            click("Demo-Schülermodus aktiv, mit Demo-PIN öffnen")
            fillPins("54321")
            click("Öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("Demo zurücksetzen")
            waitUntilGone("Schülermodus (Demo)")
            waitForText { it == "Demo-Schülermodus öffnen" }
            waitForText { it.contains("Guthaben 24,50") }
            waitForText { it == "Ben" }
            waitForText { it == "Erscheinungsbild ändern" }

            // Re-enable Demo Student Mode and verify "Demo beenden" also resets cleanly.
            click("Demo-Schülermodus öffnen")
            waitForText { it == "Schülermodus (Demo)" }
            click("PIN festlegen und Schülermodus aktivieren")
            fillPins("22334", "22334")
            click("PIN speichern und aktivieren")
            waitForText { it == "Demo-Schülermodus aktiv, mit Demo-PIN öffnen" }

            click("Demo beenden")
            click("Offline-Demo ansehen")
            waitForText { it == "Demo-Schülermodus öffnen" }
            waitForText { it.contains("Guthaben 24,50") }
            waitForText { it == "Ben" }
            waitForText { it == "Erscheinungsbild ändern" }

            assertFalse(settings.contains("student"))
            assertFalse(settings.contains("studentPermissions"))
            assertFalse(settings.contains("pinFailures"))
            assertFalse(pinVault.contains("student"))
        }
    }
}
