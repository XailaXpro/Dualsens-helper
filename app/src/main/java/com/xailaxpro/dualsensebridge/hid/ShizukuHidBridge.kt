package com.xailaxpro.dualsensebridge.hid

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.xailaxpro.dualsensebridge.BuildConfig
import com.xailaxpro.dualsensebridge.IVirtualPad
import rikka.shizuku.Shizuku

/**
 * Lifecycle for the privileged virtual HID service. Call init() from Application/Activity,
 * then requestAccess() and startVirtualPad() from explicit user actions.
 */
object ShizukuHidBridge {
    private const val REQUEST_CODE = 4701
    private lateinit var app: Context
    @Volatile private var remote: IVirtualPad? = null
    @Volatile private var bound = false
    @Volatile private var startPending = false
    @Volatile var status: String = "Shizuku не запущен"
        private set

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, UhidUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("uhid")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            remote = binder?.let { IVirtualPad.Stub.asInterface(it) }
            status = if (remote != null) "Привилегированная служба подключена" else "Не удалось подключить службу"
            if (remote != null && startPending) createDevice()
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            remote = null
            bound = false
            status = "Связь с Shizuku потеряна"
        }
    }

    fun init(context: Context) {
        app = context.applicationContext
        Shizuku.addBinderReceivedListenerSticky { status = "Shizuku доступен" }
        Shizuku.addBinderDeadListener {
            remote = null
            bound = false
            status = "Shizuku остановлен"
        }
        Shizuku.addRequestPermissionResultListener { _, result ->
            status = if (result == PackageManager.PERMISSION_GRANTED) "Разрешение Shizuku получено" else "Нет разрешения Shizuku"
        }
        refresh()
    }

    fun refresh(): String {
        status = try {
            when {
                !Shizuku.pingBinder() -> "Shizuku не запущен"
                Shizuku.isPreV11() || Shizuku.getVersion() < 11 -> "Обнови Shizuku до версии 11 или новее"
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> "Нужно разрешение Shizuku"
                else -> "Shizuku готов"
            }
        } catch (t: Throwable) { "Ошибка Shizuku: ${t.message}" }
        return status
    }

    fun requestAccess() {
        refresh()
        if (!Shizuku.pingBinder()) return
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }

    fun startVirtualPad(): Boolean {
        refresh()
        if (status != "Shizuku готов" && remote == null) return false
        return try {
            if (remote == null && !bound) {
                status = "Подключение виртуального HID…"
                startPending = true
                Shizuku.bindUserService(args, connection)
                bound = true
                return true
            }
            return createDevice()\n        } catch (t: Throwable) {\n            status = "Не удалось запустить HID: ${t.message}"\n            false\n        }\n    }\n\n    private fun createDevice(): Boolean {\n        val result = remote?.create(
                "DualSense Bridge Virtual Gamepad", 0x1209, 0x5042, 0x0100, HidReport.descriptor()
            ) ?: return false
            status = if (result == 0) "Виртуальный геймпад создан" else "Ошибка /dev/uhid: errno $result"
            result == 0
        } catch (t: Throwable) {
            status = "Не удалось запустить HID: ${t.message}"
            false
        }
    }

    fun sendNeutral() { remote?.send(HidReport.encode()) }

    fun stopVirtualPad() {
        runCatching { remote?.close() }
        if (bound) runCatching { Shizuku.unbindUserService(args, connection, true) }
        remote = null
        bound = false
        status = "Виртуальный геймпад выключен"
    }

    fun diagnostics(): String = runCatching { remote?.diagnostics() ?: status }.getOrElse { it.message ?: "ошибка" }
}