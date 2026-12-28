package com.xailaxpro.dualsensebridge

import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.os.Bundle
import android.provider.Settings
import android.view.InputDevice
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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

private val Ink = Color(0xFF101322)
private val Panel = Color(0xFF1C2238)
private val Violet = Color(0xFF8B5CF6)
private val Cyan = Color(0xFF38BDF8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BridgeScreen(this) }
    }
}

@Composable
private fun BridgeScreen(activity: MainActivity) {
    var controllerName by remember { mutableStateOf(findController(activity)) }
    var serviceEnabled by remember { mutableStateOf(isServiceEnabled(activity)) }
    val connected = controllerName != null

    LaunchedEffect(Unit) {
        while (true) {
            controllerName = findController(activity)
            serviceEnabled = isServiceEnabled(activity)
            kotlinx.coroutines.delay(1500)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Violet,
        secondary = Cyan, onBackground = Color.White, onSurface = Color.White
    )) {
        Box(
            modifier = Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF171A32), Ink, Color(0xFF111827))))
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DUALSENSE", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Text("BRIDGE  •  ANDROID", color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp)
                    }
                    Icon(Icons.Default.Gamepad, null, tint = Violet, modifier = Modifier.size(38.dp))
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.BluetoothConnected, null, tint = Cyan)
                            Spacer(Modifier.width(10.dp))
                            Text("КОНТРОЛЛЕР", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Spacer(Modifier.weight(1f))
                            Surface(color = if (connected) Color(0xFF164E3B) else Color(0xFF55312D), shape = RoundedCornerShape(50)) {
                                Text(if (connected) "ПОДКЛЮЧЁН" else "НЕ НАЙДЕН", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 10.sp, color = Color.White)
                            }
                        }
                        Text(controllerName ?: "Подключи DualSense по Bluetooth или USB", color = if (connected) Color.White else Color(0xFF9CA3AF), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Поиск устройств выполняется автоматически", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ИГРОВОЙ ПРОФИЛЬ", color = Cyan, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Geometry Dash", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("ПРОФИЛЬ 01", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Кнопка Cross / A → касание экрана", color = Color(0xFFB7BED1), fontSize = 13.sp)
                        Text("Начальная схема управления. Настройка и проверка на устройстве ещё впереди.", color = Color(0xFF8992AA), fontSize = 11.sp)
                    }
                }

                Button(
                    onClick = {
                        if (!serviceEnabled) {
                            activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        } else {
                            val launch = activity.packageManager.getLaunchIntentForPackage("com.robtopx.geometryjump")
                            if (launch != null) activity.startActivity(launch)
                        }
                    },
                    enabled = connected || !serviceEnabled,
                    modifier = Modifier.fillMaxWidth().height(62.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Violet, disabledContainerColor = Color(0xFF34384C))
                ) {
                    Icon(Icons.Default.PowerSettingsNew, null)
                    Spacer(Modifier.width(10.dp))
                    Text(if (!serviceEnabled) "ВКЛЮЧИТЬ СЛУЖБУ" else "ЗАПУСТИТЬ GEOMETRY DASH", fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
                }

                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF182B3A)), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Settings, null, tint = Cyan)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(if (serviceEnabled) "Служба управления включена" else "Нужна одна настройка Android", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(if (serviceEnabled) "Можно переходить к проверке управления" else "Разреши DualSense Bridge в специальных возможностях", color = Color(0xFFB7BED1), fontSize = 11.sp)
                        }
                    }
                }

                Text("DUALSENSE BRIDGE  •  EARLY ACCESS 0.1.0", color = Color(0xFF69738D), fontSize = 10.sp, letterSpacing = 1.sp)
            }
        }
    }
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
