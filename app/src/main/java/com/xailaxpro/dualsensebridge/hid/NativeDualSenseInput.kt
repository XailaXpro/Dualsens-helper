package com.xailaxpro.dualsensebridge.hid

/** Reads the Bluetooth DualSense Linux evdev node inside the Shizuku shell process. */
internal class NativeDualSenseInput {
    external fun nativeStart(): Boolean
    external fun nativeStop()
    external fun nativeReport(): ByteArray
    external fun nativeStatus(): String
}