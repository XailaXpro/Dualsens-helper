package com.xailaxpro.dualsensebridge

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import com.xailaxpro.dualsensebridge.hid.ShizukuHidBridge

private val Background = Color(0xFF0B0D14)
private val Panel = Color(0xFF171A26)
private val Cyan = Color(0xFF62E6D5)
private val Violet = Color(0xFF806BFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Background) {
                    var hidStatus by remember { mutableStateOf(ShizukuHidBridge.status) }
                    val activity = LocalContext.current
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("DUALSENSE HELPER", color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
                                Text("Ввод: ${ShizukuHidBridge.inputStatus()}", color = Color(0xFF9CA3AF), fontSize = 10.sp)
                                Text("Диагностика: ${ShizukuHidBridge.diagnostics()}", color = Color(0xFF9CA3AF), fontSize = 10.sp)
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
                                activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Violet)
                        ) {
                            Text("НАСТРОЙКИ ДОСТУПНОСТИ")
                        }
                    }
                }
            }
        }
    }
}
