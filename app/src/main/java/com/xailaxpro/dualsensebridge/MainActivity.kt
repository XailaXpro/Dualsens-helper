package com.xailaxpro.dualsensebridge

import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.os.Bundle
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.xailaxpro.dualsensebridge.hid.ShizukuHidBridge

private val Ink = Color(0xFF101322)
private val Panel = Color(0xFF1C2238)
private val Violet = Color(0xFF8B5CF6)
private val Cyan = Color(0xFF38BDF8)
private const val INPUT_PREFS = "controller_input"
private const val LAST_KEY = "last_key"
private const val LAST_ACTION = "last_action"
private const val LAST_TIME = "last_time"
internal const val JUMP_KEY = "jump_key_code"
internal const val CAPTURE_JUMP = "capture_jump_button"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShizukuHidBridge.init(this)
        setContent { BridgeScreen(this) }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isControllerEvent(event)) recordControllerKey(this, event)
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun BridgeScreen(activity: MainActivity) {
    var controllerName by remember { mutableStateOf(findController(activity)) }
    var serviceEnabled by remember { mutableStateOf(isServiceEnabled(activity)) }
    var lastKey by remember { mutableStateOf("Пока нет нажатий") }
    var lastAction by remember { mutableStateOf("") }
    var lastTime by remember { mutableLongStateOf(0L) }
    var jumpKey by remember { mutableIntStateOf(KeyEvent.KEYCODE_BUTTON_A) }
    var capturePending by remember { mutableStateOf(false) }
    var hidStatus by remember { mutableStateOf(ShizukuHidBridge.status) }
    val connected = controllerName != null

    LaunchedEffect(Unit) {
        while (true) {
            hidStatus = ShizukuHidBridge.status
            controllerName = findController(activity)
            serviceEnabled = isServiceEnabled(activity)
            val prefs = activity.getSharedPreferences(INPUT_PREFS, Context.MODE_PRIVATE)
            jumpKey = prefs.getInt(JUMP_KEY, KeyEvent.KEYCODE_BUTTON_A)
            capturePending = prefs.getBoolean(CAPTURE_JUMP, false)
            val time = prefs.getLong(LAST_TIME, 0L)
            if (time != lastTime) {
                lastTime = time
                lastKey = keyName(prefs.getInt(LAST_KEY, KeyEvent.KEYCODE_UNKNOWN))
                lastAction = prefs.getString(LAST_ACTION, "") ?: ""
            }
            delay(250)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Violet,
        secondary = Cyan, onBackground = Color.White, onSurface = Color.White
    )) {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF171A32), Ink, Color(0xFF111827))))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("DUALSENSE", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("BRIDGE  •  ANDROID", color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp)
                }
                Icon(Icons.Default.Gamepad, null, tint = Violet, modifier = Modifier.size(38.dp))
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BluetoothConnected, null, tint = Cyan)
                        Spacer(Modifier.width(9.dp))
                        Text("КОНТРОЛЛЕР", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(Modifier.weight(1f))
                        Surface(color = if (connected) Color(0xFF164E3B) else Color(0xFF55312D), shape = RoundedCornerShape(50)) {
                            Text(if (connected) "ПОДКЛЮЧЁН" else "НЕ НАЙДЕН", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 10.sp)
                        }
                    }
                    Text(controllerName ?: "Подключи DualSense по Bluetooth или USB", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Поиск устройств выполняется автоматически", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ПРОВЕРКА КНОПОК", color = Cyan, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Text(lastKey, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(if (lastAction == "DOWN") "НАЖАТИЕ ЗАРЕГИСТРИРОВАНО" else if (lastAction == "UP") "КНОПКА ОТПУЩЕНА" else "Нажимай кнопки на DualSense", color = if (lastAction.isNotEmpty()) Cyan else Color(0xFF9CA3AF), fontSize = 11.sp)
                    Text("Проверь по очереди крестовину, ✕ ○ □ △, L1/R1, Options и Create. Последнее событие появится здесь.", color = Color(0xFFB7BED1), fontSize = 12.sp)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("НАСТРОЙКА УПРАВЛЕНИЯ", color = Cyan, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Text("Прыжок в Geometry Dash", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Сейчас назначено: \${keyName(jumpKey)}", color = Violet, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Button(
                        onClick = {
                            activity.getSharedPreferences(INPUT_PREFS, Context.MODE_PRIVATE)
                                .edit().putBoolean(CAPTURE_JUMP, true).apply()
                            capturePending = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = if (capturePending) Cyan else Color(0xFF343B59))
                    ) {
                        Text(if (capturePending) "НАЖМИ КНОПКУ НА DUALSENSE..." else "НАЗНАЧИТЬ КНОПКУ ПРЫЖКА")
                    }
                    Text("По умолчанию — ✕ Cross. Можно назначить □ Square, ○ Circle, △ Triangle или другую кнопку. Назначение сохранится для будущего нативного управления. Повторные касания отключены: они не заменяют удержание кнопки.", color = Color(0xFFB7BED1), fontSize = 12.sp)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("ВИРТУАЛЬНЫЙ HID • SHIZUKU", color = Cyan, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Text(hidStatus, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Shizuku нужен для создания отдельного виртуального геймпада через /dev/uhid. После создания HID служба пытается перехватить Bluetooth-события DualSense и передавать их виртуальному геймпаду.", color = Color(0xFFB7BED1), fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            ShizukuHidBridge.requestAccess()
                            hidStatus = ShizukuHidBridge.status
                        }, modifier = Modifier.weight(1f)) { Text("ДОСТУП") }
                        Button(onClick = {
                            ShizukuHidBridge.startVirtualPad()
                            hidStatus = ShizukuHidBridge.status
                        }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                            Text("СОЗДАТЬ HID")
                        }
                    }
                    OutlinedButton(onClick = {
                        ShizukuHidBridge.stopVirtualPad()
                        hidStatus = ShizukuHidBridge.status
                    }, modifier = Modifier.fillMaxWidth()) { Text("ОСТАНОВИТЬ ВИРТУАЛЬНЫЙ ГЕЙМПАД") }
                    Text("Ввод: ${ShizukuHidBridge.inputStatus()}", color = Color(0xFF9CA3AF), fontSize = 10.sp)\n                    Text("Диагностика: ${ShizukuHidBridge.diagnostics()}", color = Color(0xFF9CA3AF), fontSize = 10.sp)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ИГРОВОЙ ПРОФИЛЬ", color = Cyan, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Geometry Dash", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("ПРОФИЛЬ 01", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("В текущей сборке добавлен экспериментальный перехват Bluetooth evdev и пересылка состояний в виртуальный HID. Переназначение кнопок и проверка всех режимов Geometry Dash ещё впереди.", color = Color(0xFFB7BED1), fontSize = 12.sp)
                }
            }

            Button(
                onClick = {
                    if (!serviceEnabled) activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    else {
                        val launch = activity.packageManager.getLaunchIntentForPackage("com.robtopx.geometryjump")
                        if (launch != null) {
                            try {
                                activity.startActivity(launch)
                            } catch (error: Exception) {
                                Toast.makeText(activity, "Не удалось открыть Geometry Dash: " + (error.localizedMessage ?: "ошибка Android"), Toast.LENGTH_LONG).show()
                            }
                        } else {
                            Toast.makeText(activity, "Geometry Dash не найдена. Проверь, установлена ли игра.", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Violet)
            ) {
                Icon(Icons.Default.PowerSettingsNew, null)
                Spacer(Modifier.width(10.dp))
                Text(if (!serviceEnabled) "ВКЛЮЧИТЬ СЛУЖБУ" else "ЗАПУСТИТЬ GEOMETRY DASH", fontWeight = FontWeight.ExtraBold)
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF182B3A)), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, null, tint = Cyan)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(if (serviceEnabled) "Служба управления включена" else "Нужна настройка Android", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(if (serviceEnabled) "Тестируй кнопки выше перед запуском игры" else "Разреши DualSense Bridge в специальных возможностях", color = Color(0xFFB7BED1), fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("DUALSENSE BRIDGE  •  INPUT TEST BUILD", color = Color(0xFF69738D), fontSize = 10.sp, letterSpacing = 1.sp)
        }
    }
}

private fun isControllerEvent(event: KeyEvent): Boolean {
    val device = event.device ?: return false
    return !device.isVirtual && (
        device.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
        device.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
    )
}

internal fun recordControllerKey(context: Context, event: KeyEvent) {
    if (!isControllerEvent(event)) return
    context.getSharedPreferences(INPUT_PREFS, Context.MODE_PRIVATE).edit()
        .putInt(LAST_KEY, event.keyCode)
        .putString(LAST_ACTION, if (event.action == KeyEvent.ACTION_DOWN) "DOWN" else "UP")
        .putLong(LAST_TIME, System.currentTimeMillis())
        .apply()
}

private fun keyName(code: Int): String = when (code) {
    KeyEvent.KEYCODE_BUTTON_A -> "✕  Cross / A"
    KeyEvent.KEYCODE_BUTTON_B -> "○  Circle / B"
    KeyEvent.KEYCODE_BUTTON_X -> "□  Square / X"
    KeyEvent.KEYCODE_BUTTON_Y -> "△  Triangle / Y"
    KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
    KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
    KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
    KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
    KeyEvent.KEYCODE_BUTTON_START -> "OPTIONS / START"
    KeyEvent.KEYCODE_BUTTON_SELECT -> "CREATE / SELECT"
    KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
    KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
    KeyEvent.KEYCODE_DPAD_UP -> "D-PAD ↑"
    KeyEvent.KEYCODE_DPAD_DOWN -> "D-PAD ↓"
    KeyEvent.KEYCODE_DPAD_LEFT -> "D-PAD ←"
    KeyEvent.KEYCODE_DPAD_RIGHT -> "D-PAD →"
    KeyEvent.KEYCODE_DPAD_CENTER -> "D-PAD CENTER"
    else -> KeyEvent.keyCodeToString(code)
}

private fun findController(context: Context): String? {
    return InputDevice.getDeviceIds().toList().mapNotNull { id ->
        val device = InputDevice.getDevice(id) ?: return@mapNotNull null
        val gamepad = device.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
        val joystick = device.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if ((gamepad || joystick) && !device.isVirtual) device.name else null
    }.firstOrNull { it.contains("DualSense", ignoreCase = true) || it.contains("Wireless Controller", ignoreCase = true) }
}

private fun isServiceEnabled(context: Context): Boolean {
    val expected = "${context.packageName}/${ControllerAccessibilityService::class.java.name}"
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
}
