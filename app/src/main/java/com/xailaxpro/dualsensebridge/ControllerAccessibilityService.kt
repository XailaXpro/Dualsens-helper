package com.xailaxpro.dualsensebridge

import android.accessibilityservice.AccessibilityService
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Temporary controller event monitor only.
 *
 * It deliberately does not synthesize repeated taps: touch injection cannot represent a native
 * held gamepad button or analog axes. Native /dev/uhid routing is the next implementation stage.
 */
class ControllerAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        val fromController = device != null && !device.isVirtual && (
            device.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            device.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        )
        if (!fromController) return super.onKeyEvent(event)

        recordControllerKey(this, event)
        val prefs = getSharedPreferences("controller_input", MODE_PRIVATE)
        if (prefs.getBoolean(CAPTURE_JUMP, false) &&
            event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
        ) {
            prefs.edit()
                .putInt(JUMP_KEY, event.keyCode)
                .putBoolean(CAPTURE_JUMP, false)
                .apply()
            return true
        }
        // Do not consume ordinary input or fake taps. The physical controller remains usable.
        return false
    }
}
