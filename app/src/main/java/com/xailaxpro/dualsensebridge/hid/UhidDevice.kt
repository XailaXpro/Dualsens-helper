package com.xailaxpro.dualsensebridge.hid

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.FileDescriptor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Linux UHID transport. This class must run in a Shizuku user-service process
 * (shell UID) or root; a normal application UID cannot usually open /dev/uhid.
 */
internal class UhidDevice {
    companion object {
        private const val UHID_DESTROY = 1
        private const val UHID_START = 2
        private const val UHID_STOP = 3
        private const val UHID_OPEN = 4
        private const val UHID_CLOSE = 5
        private const val UHID_GET_REPORT = 9
        private const val UHID_GET_REPORT_REPLY = 10
        private const val UHID_CREATE2 = 11
        private const val UHID_INPUT2 = 12
        private const val UHID_SET_REPORT = 13
        private const val UHID_SET_REPORT_REPLY = 14
        private const val EVENT_SIZE = 4380
    }

    private val lock = Any()
    private var fd: FileDescriptor? = null
    @Volatile private var running = false
    @Volatile var started = false
        private set
    @Volatile var opened = false
        private set
    @Volatile var error = "not created"
        private set

    fun create(name: String, vendor: Int, product: Int, version: Int, descriptor: ByteArray): Int = synchronized(lock) {
        destroyLocked()
        if (descriptor.isEmpty() || descriptor.size > 4096) return -22
        val file = try {
            Os.open("/dev/uhid", OsConstants.O_RDWR or OsConstants.O_CLOEXEC, 0)
        } catch (e: ErrnoException) {
            error = "open /dev/uhid: ${e.message}"
            return e.errno
        }
        val event = ByteBuffer.allocate(EVENT_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        event.putInt(0, UHID_CREATE2)
        putCString(event, 4, name, 128)
        putCString(event, 132, "DualSenseBridge/virtual0", 64)
        putCString(event, 196, "DSB-0001", 64)
        event.putShort(260, descriptor.size.toShort())
        event.putShort(262, 0x03.toShort()) // BUS_USB
        event.putInt(264, vendor)
        event.putInt(268, product)
        event.putInt(272, version)
        event.putInt(276, 0)
        System.arraycopy(descriptor, 0, event.array(), 280, descriptor.size)
        try {
            Os.write(file, event.array(), 0, EVENT_SIZE)
        } catch (e: ErrnoException) {
            error = "UHID_CREATE2: ${e.message}"
            runCatching { Os.close(file) }
            return e.errno
        }
        fd = file
        running = true
        started = false
        opened = false
        error = ""
        Thread({ readEvents(file) }, "dual-sense-uhid-reader").apply { isDaemon = true; start() }
        0
    }

    fun send(report: ByteArray) {
        synchronized(lock) {
        val file = fd ?: return@ synchronized
        val count = report.size.coerceAtMost(64)
        val event = ByteArray(6 + count)
        putInt(event, 0, UHID_INPUT2)
        event[4] = (count and 0xFF).toByte()
        event[5] = ((count ushr 8) and 0xFF).toByte()
        System.arraycopy(report, 0, event, 6, count)
        try { Os.write(file, event, 0, event.size) }
        catch (e: ErrnoException) { error = "UHID_INPUT2: ${e.message}" }
        }
    }

    fun close() = synchronized(lock) { destroyLocked() }

    fun diagnostics(): String =
        "uid=${android.os.Process.myUid()} created=${fd != null} started=$started opened=$opened error=$error"

    private fun destroyLocked() {
        val file = fd ?: return
        running = false
        try {
            val event = ByteArray(4)
            putInt(event, 0, UHID_DESTROY)
            Os.write(file, event, 0, event.size)
        } catch (_: Throwable) { }
        runCatching { Os.close(file) }
        fd = null
        started = false
        opened = false
    }

    private fun readEvents(file: FileDescriptor) {
        val data = ByteArray(EVENT_SIZE)
        val poll = StructPollfd().apply { fd = file; events = OsConstants.POLLIN.toShort() }
        while (running && fd === file) {
            try {
                poll.revents = 0
                if (Os.poll(arrayOf(poll), 500) <= 0) continue
                val n = Os.read(file, data, 0, data.size)
                if (n < 4) continue
                when (ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt(0)) {
                    UHID_START -> started = true
                    UHID_STOP -> started = false
                    UHID_OPEN -> opened = true
                    UHID_CLOSE -> opened = false
                    UHID_GET_REPORT -> reply(file, UHID_GET_REPORT_REPLY, data, 4)
                    UHID_SET_REPORT -> reply(file, UHID_SET_REPORT_REPLY, data, 4)
                }
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.EINTR || e.errno == OsConstants.EAGAIN) continue
                error = "UHID read: ${e.message}"
                break
            } catch (t: Throwable) {
                error = "UHID read: ${t.message}"
                break
            }
        }
    }

    private fun reply(file: FileDescriptor, type: Int, source: ByteArray, idOffset: Int) {
        val event = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        event.putInt(0, type)
        event.putInt(4, ByteBuffer.wrap(source).order(ByteOrder.LITTLE_ENDIAN).getInt(idOffset))
        event.putShort(8, 0)
        synchronized(lock) { if (fd === file) runCatching { Os.write(file, event.array(), 0, 12) } }
    }

    private fun putCString(buffer: ByteBuffer, offset: Int, value: String, max: Int) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        System.arraycopy(bytes, 0, buffer.array(), offset, bytes.size.coerceAtMost(max - 1))
    }

    private fun putInt(target: ByteArray, offset: Int, value: Int) {
        target[offset] = value.toByte()
        target[offset + 1] = (value ushr 8).toByte()
        target[offset + 2] = (value ushr 16).toByte()
        target[offset + 3] = (value ushr 24).toByte()
    }
}