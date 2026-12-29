package com.xailaxpro.dualsensebridge.hid

import android.os.Process
import com.xailaxpro.dualsensebridge.IVirtualPad
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/** Runs under Shizuku's shell UID and owns both the physical evdev reader and virtual UHID device. */
class UhidUserService : IVirtualPad.Stub() {
    private val device = UhidDevice()
    private val input = NativeDualSenseInput()
    private var sender: ScheduledExecutorService? = null
    private var nativeLoaded = false

    init {
        runCatching { System.loadLibrary("dualsense_input"); nativeLoaded = true }
    }

    override fun create(name: String?, vendor: Int, product: Int, version: Int, descriptor: ByteArray?): Int {
        if (descriptor == null) return 22
        return device.create(name ?: "DualSense Bridge Virtual Pad", vendor, product, version, descriptor)
    }

    override fun send(report: ByteArray?) {
        if (report != null) device.send(report)
    }

    override fun startInput(): Boolean {
        if (!nativeLoaded || device.diagnostics().contains("created=false")) return false
        if (!input.nativeStart()) return false
        if (sender == null) {
            sender = Executors.newSingleThreadScheduledExecutor { r ->
                Thread(r, "dualsense-report-forwarder").apply { isDaemon = true }
            }.also { executor ->
                executor.scheduleAtFixedRate({
                    runCatching { device.send(input.nativeReport()) }
                }, 0, 8, TimeUnit.MILLISECONDS)
            }
        }
        return true
    }

    override fun stopInput() {
        sender?.shutdownNow()
        sender = null
        if (nativeLoaded) runCatching { input.nativeStop() }
        device.send(HidReport.encode())
    }

    override fun inputStatus(): String =
        if (!nativeLoaded) "Native input library failed to load" else runCatching { input.nativeStatus() }.getOrDefault("Input status unavailable")

    override fun close() {
        stopInput()
        device.close()
    }

    override fun diagnostics(): String = "shell uid=${Process.myUid()}; ${device.diagnostics()}; ${inputStatus()}"

    override fun destroy() {
        close()
        exitProcess(0)
    }
}