package com.example.boostdeck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private val Orange = Color(0xFFFF8A1F)
private val Bg = Color(0xFF111015)
private val CardBg = Color(0xFF1B1A22)

class MainActivity : ComponentActivity() {
    private var granted by mutableStateOf(false)
    private var binderUp by mutableStateOf(false)

    private val permListener =
        Shizuku.OnRequestPermissionResultListener { _, _ -> granted = Shell.ready() }
    private val binderListener = Shizuku.OnBinderReceivedListener {
        binderUp = true
        granted = Shell.ready()
    }
    private val deadListener = Shizuku.OnBinderDeadListener {
        binderUp = false
        granted = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addBinderDeadListener(deadListener)
        binderUp = try { Shizuku.pingBinder() } catch (e: Throwable) { false }
        granted = Shell.ready()

        val store = Store(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(primary = Orange, background = Bg, surface = CardBg)
            ) {
                Surface(Modifier.fillMaxSize(), color = Bg) { Screen(store) }
            }
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        Shizuku.removeBinderReceivedListener(binderListener)
        Shizuku.removeBinderDeadListener(deadListener)
        super.onDestroy()
    }

    @Composable
    fun Screen(st: Store) {
        val scope = rememberCoroutineScope()
        var game by remember { mutableStateOf(st.game) }
        var log by remember { mutableStateOf("Siap.") }
        var busy by remember { mutableStateOf(false) }
        val states = remember {
            mutableStateMapOf<String, Boolean>().apply { features.forEach { put(it.id, st.on(it.id)) } }
        }

        fun runFeature(f: Feature, turnOn: Boolean) {
            if (!granted) { log = "Shizuku belum aktif / belum diizinkan"; return }
            st.game = game
            scope.launch {
                busy = true
                val res = withContext(Dispatchers.IO) {
                    if (turnOn) f.enable(st) else { f.disable(st); "Dikembalikan" }
                }
                if (!f.oneShot) { st.setOn(f.id, turnOn); states[f.id] = turnOn }
                log = "${f.title}: $res"
                busy = false
            }
        }

        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("BoostDeck", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Orange)
            Text("Optimasi game via Shizuku", color = Color.Gray, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))

            // Status Shizuku
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                granted -> "Shizuku: Terhubung ✔"
                                binderUp -> "Shizuku: Aktif, belum diizinkan"
                                else -> "Shizuku: Belum jalan"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!binderUp) Text("Buka app Shizuku lalu Start", color = Color.Gray, fontSize = 12.sp)
                    }
                    if (binderUp && !granted) {
                        Button(onClick = { Shizuku.requestPermission(1) }) { Text("Izinkan") }
                    } else if (!binderUp) {
                        OutlinedButton(onClick = {
                            packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                                ?.let { startActivity(it) }
                        }) { Text("Buka Shizuku") }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Pilih game
            OutlinedTextField(
                value = game,
                onValueChange = { game = it.trim() },
                label = { Text("Package game") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                AssistChip(onClick = { game = "com.dts.freefireth" }, label = { Text("FF") })
                AssistChip(onClick = { game = "com.dts.freefiremax" }, label = { Text("FF MAX") })
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(features) { f ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(f.title, fontWeight = FontWeight.SemiBold)
                                Text(f.desc, color = Color.Gray, fontSize = 12.sp)
                            }
                            if (f.oneShot) {
                                Button(enabled = !busy, onClick = { runFeature(f, true) }) { Text("Jalankan") }
                            } else {
                                Switch(
                                    checked = states[f.id] == true,
                                    enabled = !busy,
                                    onCheckedChange = { runFeature(f, it) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(if (busy) "Memproses..." else log, color = Orange, fontSize = 12.sp)
        }
    }
}