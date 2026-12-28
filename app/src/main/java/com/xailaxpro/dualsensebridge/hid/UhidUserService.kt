package com.xailaxpro.dualsensebridge.hid

import android.os.Process
import com.xailaxpro.dualsensebridge.IVirtualPad
import kotlin.system.exitProcess

/** Runs under Shizuku's shell UID and owns /dev/uhid. */
class UhidUserService : IVirtualPad.Stub() {
    private val device = UhidDevice()

    override fun create(name: String?, vendor: Int, product: Int, version: Int, descriptor: ByteArray?): Int {
        if (descriptor == null) return 22
        return device.create(name ?: "DualSense Bridge Virtual Pad", vendor, product, version, descriptor)
    }

    override fun send(report: ByteArray?) {
        if (report != null) device.send(report)
    }

    override fun close() = device.close()

    override fun diagnostics(): String = "shell uid=${Process.myUid()}; ${device.diagnostics()}"

    override fun destroy() {
        device.close()
        exitProcess(0)
    }
}