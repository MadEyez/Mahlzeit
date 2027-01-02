package org.mensaplan.app

import android.app.UiAutomation
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.view.accessibility.AccessibilityWindowInfo

internal fun UiAutomation.demoNodes(): List<AccessibilityNodeInfo> {
    // Refresh Compose semantics after paging, scrolling or dismissing a dialog.
    if (Build.VERSION.SDK_INT >= 33) clearCache()
    val list = mutableListOf<AccessibilityNodeInfo>()
    val appWindows = windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        .sortedByDescending { (if (it.isActive) 10_000 else 0) + (if (it.isFocused) 5_000 else 0) + it.layer }
    val roots = buildList {
        for (window in appWindows) {
            val root = window.root
            if (root != null && none { it == root }) add(root)
        }
        rootInActiveWindow?.let { active -> if (none { it == active }) add(active) }
    }
    if (roots.isEmpty()) {
        try { waitForIdle(100, 500) } catch (_: Exception) {}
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

internal fun verticalScroll(nodes: List<AccessibilityNodeInfo>, down: Boolean) {
    // The weekly plan is a vertical list inside a horizontal pager.
    val action = if (down) AccessibilityAction.ACTION_SCROLL_DOWN else AccessibilityAction.ACTION_SCROLL_UP
    val target = nodes.firstOrNull { node ->
        node.isVisibleToUser && node.isScrollable && node.actionList.any { it.id == action.id }
    }
    target?.performAction(action.id)
}
