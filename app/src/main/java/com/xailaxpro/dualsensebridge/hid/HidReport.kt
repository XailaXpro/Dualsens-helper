package com.xailaxpro.dualsensebridge.hid

/** Minimal generic gamepad report: four signed axes, two triggers and sixteen buttons. */
object HidReport {
    const val SIZE = 12
    private const val BUTTON_MASK = 0xFFFF

    fun descriptor(): ByteArray = byteArrayOf(
        0x05, 0x01, 0x09, 0x05, 0xA1.toByte(), 0x01,
        0x09, 0x30, 0x09, 0x31, 0x09, 0x33, 0x09, 0x34,
        0x16, 0x01, 0x80.toByte(), 0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10, 0x95.toByte(), 0x04, 0x81.toByte(), 0x02,
        0x05, 0x02, 0x09, 0xC5.toByte(), 0x09, 0xC4.toByte(),
        0x15, 0x00, 0x26, 0xFF.toByte(), 0x00, 0x75, 0x08, 0x95.toByte(), 0x02, 0x81.toByte(), 0x02,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x10, 0x15, 0x00, 0x25, 0x01,
        0x75, 0x01, 0x95.toByte(), 0x10, 0x81.toByte(), 0x02,
        0xC0.toByte()
    )

    fun encode(lx: Float = 0f, ly: Float = 0f, rx: Float = 0f, ry: Float = 0f,
               lt: Float = 0f, rt: Float = 0f, buttons: Int = 0): ByteArray {
        val out = ByteArray(SIZE)
        fun put16(offset: Int, value: Int) {
            out[offset] = (value and 0xFF).toByte()
            out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        }
        fun axis(v: Float) = (v.coerceIn(-1f, 1f) * 32767f).toInt()
        fun trigger(v: Float) = (v.coerceIn(0f, 1f) * 255f).toInt()
        put16(0, axis(lx)); put16(2, axis(ly)); put16(4, axis(rx)); put16(6, axis(ry))
        out[8] = trigger(lt).toByte(); out[9] = trigger(rt).toByte()
        put16(10, buttons and BUTTON_MASK)
        return out
    }
}