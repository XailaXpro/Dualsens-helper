package com.xailaxpro.dualsensebridge

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/** First input bridge prototype; validate key delivery on physical DualSense hardware. */
class ControllerAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val fromController = event.device?.let {
            (it.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) ||
                (it.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK)
        } ?: false
        if (!fromController) return super.onKeyEvent(event)
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_A && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val metrics = resources.displayMetrics
            val path = Path().apply { moveTo(metrics.widthPixels / 2f, metrics.heightPixels / 2f) }
            val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 45)).build()
            dispatchGesture(gesture, null, null)
            return true
        }
        return false
    }
}
