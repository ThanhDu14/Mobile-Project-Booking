package com.example.booking_app.core.assistant

import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout

/** Tracks a tap independently of the slop that starts moving the launcher. */
class AssistantDockPosition(
    private val area: FrameLayout,
    private val dock: View,
    button: View,
    saved: Bundle?,
) {
    private var x: Float? = saved?.getFloat(X)?.takeIf { saved.containsKey(X) }
    private var y: Float? = saved?.getFloat(Y)?.takeIf { saved.containsKey(Y) }
    private val slop = ViewConfiguration.get(button.context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var startX = 0f
    private var startY = 0f
    private var dragging = false
    private var pointer = MotionEvent.INVALID_POINTER_ID
    private var bottomOverlay = 0

    init {
        val place = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> place() }
        area.addOnLayoutChangeListener(place)
        dock.addOnLayoutChangeListener(place)
        button.setOnTouchListener(::touch)
    }

    private fun maxX() = (area.width - dock.width - dock.left * 2).coerceAtLeast(0).toFloat()
    private fun maxY() = (area.height - dock.height - dock.top * 2 - bottomOverlay).coerceAtLeast(0).toFloat()

    fun avoidBottomOverlay(height: Int) {
        bottomOverlay = height
        place()
    }

    private fun place() {
        val maxX = maxX()
        val maxY = maxY()
        dock.translationX = (x ?: if (area.layoutDirection == View.LAYOUT_DIRECTION_RTL) 0f else maxX).coerceIn(0f, maxX)
        dock.translationY = (y ?: maxY).coerceIn(0f, maxY)
    }

    private fun touch(button: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointer = event.getPointerId(0)
                downX = event.rawX
                downY = event.rawY
                startX = dock.translationX
                startY = dock.translationY
                dragging = false
                button.isPressed = true
                area.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                val index = event.findPointerIndex(pointer)
                if (index < 0) {
                    finish(button)
                    return true
                }
                val dx = event.getRawX(index) - downX
                val dy = event.getRawY(index) - downY
                if (dx * dx + dy * dy > slop * slop) dragging = true
                if (dragging) {
                    button.isPressed = false
                    x = (startX + dx).coerceIn(0f, maxX())
                    y = (startY + dy).coerceIn(0f, maxY())
                    place()
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    val tapped = !dragging
                    finish(button)
                    if (tapped) button.performClick()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == pointer) finish(button)
            }
            MotionEvent.ACTION_CANCEL -> finish(button)
        }
        return true
    }

    private fun finish(button: View) {
        pointer = MotionEvent.INVALID_POINTER_ID
        button.isPressed = false
        area.requestDisallowInterceptTouchEvent(false)
    }

    fun save(bundle: Bundle) {
        x?.let { bundle.putFloat(X, it) }
        y?.let { bundle.putFloat(Y, it) }
    }

    private companion object {
        const val X = "assistantDockX"
        const val Y = "assistantDockY"
    }
}
