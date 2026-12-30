package com.example.booking_app.feature.search.ui.map

import android.graphics.Rect
import android.os.Bundle
import android.view.View
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import kotlin.math.roundToInt

internal class MapAccessibilityHelper(private val host: View) : ExploreByTouchHelper(host) {
    data class Target(val key: List<String>, val x: Int, val y: Int, val label: String, val click: () -> Unit)

    private var nextId = 1
    private var targets = emptyMap<Int, Target>()
    private val radius = (24 * host.resources.displayMetrics.density).roundToInt()

    fun replace(points: List<Target>) {
        val previous = targets.entries.associate { it.value.key to it.key }
        targets = points.filter { it.x in 0 until host.width && it.y in 0 until host.height }
            .sortedBy { distance(it, host.width / 2f, host.height / 2f) }
            .associateBy { previous[it.key] ?: nextId++ }
        invalidateRoot()
    }

    private fun distance(p: Target, x: Float, y: Float) =
        (p.x - x) * (p.x - x) + (p.y - y) * (p.y - y)

    private fun bounds(p: Target) = Rect(p.x - radius, p.y - radius, p.x + radius, p.y + radius)

    override fun getVirtualViewAt(x: Float, y: Float): Int = targets.entries
        .filter { bounds(it.value).contains(x.toInt(), y.toInt()) }
        .minByOrNull { distance(it.value, x, y) }?.key ?: INVALID_ID

    override fun getVisibleVirtualViews(ids: MutableList<Int>) { ids.addAll(targets.keys) }

    override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
        val target = targets[id]
        node.contentDescription = target?.label.orEmpty()
        node.setBoundsInParent(target?.let(::bounds) ?: Rect())
        node.className = "android.widget.Button"
        node.isClickable = target != null
        if (target != null) node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
    }

    override fun onPerformActionForVirtualView(id: Int, action: Int, args: Bundle?): Boolean {
        val target = targets[id] ?: return false
        if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
        target.click()
        return true
    }
}
