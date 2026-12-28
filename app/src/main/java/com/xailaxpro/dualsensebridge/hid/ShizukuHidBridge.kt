package com.xailaxpro.dualsensebridge.hid

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.xailaxpro.dualsensebridge.BuildConfig
import com.xailaxpro.dualsensebridge.IVirtualPad
import rikka.shizuku.Shizuku

/** Starts the /dev/uhid owner inside Shizuku's shell-UID user-service process. */
object ShizukuHidBridge {
    private const val REQUEST_CODE = 4701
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
            if (remote == null) {
                status = "Не удалось подключить Shizuku-службу"
            } else if (startPending) {
                createDevice()
            } else {
                status = "Привилегированная служба подключена"
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remote = null
            bound = false
            status = "Связь с Shizuku потеряна"
        }
    }

    fun init(context: Context) {
        Shizuku.addBinderReceivedListenerSticky { refresh() }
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
        } catch (t: Throwable) {
            "Ошибка Shizuku: ${t.message}"
        }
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
                true
            } else {
                createDevice()
            }
        } catch (t: Throwable) {
            startPending = false
            status = "Не удалось запустить HID: ${t.message}"
            false
        }
    }

    private fun createDevice(): Boolean {
        val result = try {
            remote?.create(
                "DualSense Bridge Virtual Gamepad",
                0x1209,
                0x5042,
                0x0100,
                HidReport.descriptor()
            ) ?: return false
        } catch (t: Throwable) {
            status = "Ошибка службы HID: ${t.message}"
            startPending = false
            return false
        }
        startPending = false
        if (result == 0) {
            val inputStarted = runCatching { remote?.startInput() == true }.getOrDefault(false)
            status = if (inputStarted) "Виртуальный HID создан; чтение DualSense запущено"
                else "Виртуальный HID создан, но чтение контроллера не запустилось"
        } else {
            status = "Ошибка /dev/uhid: errno $result"
        }
        return result == 0
    }

    fun sendNeutral() {
        remote?.send(HidReport.encode())
    }

    fun stopVirtualPad() {
        runCatching { remote?.close() }
        if (bound) runCatching { Shizuku.unbindUserService(args, connection, true) }
        remote = null
        bound = false
        startPending = false
        status = "Виртуальный геймпад выключен"
    }

    fun diagnostics(): String =
        runCatching { remote?.diagnostics() ?: status }.getOrElse { it.message ?: "ошибка" }

    fun inputStatus(): String =
        runCatching { remote?.inputStatus() ?: "Служба HID не подключена" }
            .getOrElse { it.message ?: "ошибка чтения DualSense" }
}