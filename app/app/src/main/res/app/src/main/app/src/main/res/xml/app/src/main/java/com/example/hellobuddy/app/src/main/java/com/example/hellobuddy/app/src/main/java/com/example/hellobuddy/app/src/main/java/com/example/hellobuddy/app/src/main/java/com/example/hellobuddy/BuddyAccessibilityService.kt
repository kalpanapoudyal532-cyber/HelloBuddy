package com.example.hellobuddy

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BuddyAccessibilityService : AccessibilityService() {

    companion object { var instance: BuddyAccessibilityService? = null }

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; super.onDestroy() }

    private val items = mutableListOf<AccessibilityNodeInfo>()

    fun readScreen(): String {
        items.clear()
        val root = rootInActiveWindow ?: return "(screen not readable)"
        val sb = StringBuilder()
        walk(root, sb)
        return sb.toString().take(6000)
    }

    private fun walk(n: AccessibilityNodeInfo?, sb: StringBuilder) {
        if (n == null) return
        val label = (n.text ?: n.contentDescription ?: "").toString().trim()
        val useful = label.isNotEmpty() || n.isClickable || n.isEditable
        if (useful && n.isVisibleToUser) {
            items.add(n)
            val kind = when {
                n.isEditable -> "input"
                n.isClickable -> "button"
                else -> "text"
            }
            sb.append(items.size - 1).append(": [").append(kind).append("] ").append(label).append("\n")
        }
        for (i in 0 until n.childCount) walk(n.getChild(i), sb)
    }

    fun clickItem(index: Int): Boolean {
        val n = items.getOrNull(index) ?: return false
        var node: AccessibilityNodeInfo? = n
        while (node != null) {
            if (node.isClickable) return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            node = node.parent
        }
        val r = Rect(); n.getBoundsInScreen(r)
        tap(r.centerX().toFloat(), r.centerY().toFloat())
        return true
    }

    fun longClickItem(index: Int): Boolean {
        val n = items.getOrNull(index) ?: return false
        return n.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
    }

    fun typeIntoItem(index: Int, text: String): Boolean {
        val n = items.getOrNull(index) ?: rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun tap(x: Float, y: Float) {
        val p = Path(); p.moveTo(x, y)
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, 80)).build()
        dispatchGesture(g, null, null)
    }

    fun swipe(up: Boolean) {
        val m = resources.displayMetrics
        val x = m.widthPixels / 2f
        val top = m.heightPixels * 0.25f
        val bottom = m.heightPixels * 0.75f
        val path = Path()
        if (up) { path.moveTo(x, bottom); path.lineTo(x, top) } else { path.moveTo(x, top); path.lineTo(x, bottom) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 300)).build()
        dispatchGesture(g, null, null)
    }

    fun goBack() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome() = performGlobalAction(GLOBAL_ACTION_HOME)
}
