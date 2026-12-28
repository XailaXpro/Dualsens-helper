package com.xailaxpro.dualsensebridge

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Repeats short accessibility taps while the selected DualSense jump button is held.
 * This is repeated touch injection, not a native virtual gamepad button hold.
 */
class ControllerAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var jumpHeld = false
    private val repeatJump = object : Runnable {
        override fun run() {
            if (!jumpHeld) return
            tapGameArea()
            handler.postDelayed(this, 110)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = stopJump()

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        val fromController = device != null && !device.isVirtual && (
            device.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            device.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        )
        if (!fromController) return super.onKeyEvent(event)

        recordControllerKey(this, event)
        val prefs = getSharedPreferences("controller_input", MODE_PRIVATE)
        if (prefs.getBoolean(CAPTURE_JUMP, false)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                prefs.edit().putInt(JUMP_KEY, event.keyCode).putBoolean(CAPTURE_JUMP, false).apply()
            }
            return true
        }

        val selectedJumpKey = prefs.getInt(JUMP_KEY, KeyEvent.KEYCODE_BUTTON_A)
        if (event.keyCode != selectedJumpKey) return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!jumpHeld && event.repeatCount == 0) startJump()
            }
            KeyEvent.ACTION_UP -> stopJump()
        }
        return true
    }

    private fun startJump() {
        jumpHeld = true
        tapGameArea()
        handler.removeCallbacks(repeatJump)
        handler.postDelayed(repeatJump, 110)
    }

    private fun stopJump() {
        jumpHeld = false
        handler.removeCallbacks(repeatJump)
    }

    private fun tapGameArea() {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels / 2f
        val y = metrics.heightPixels / 2f
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 55))
            .build()
        dispatchGesture(gesture, null, null)
    }
}
