package com.example.boostdeck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        granted = Shell.ready()
    }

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

        binderUp = try {
            Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
        granted = Shell.ready()

        val store = Store(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Orange,
                    background = Bg,
                    surface = CardBg
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    Screen(store)
                }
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
            mutableStateMapOf<String, Boolean>().also { m ->
                features.forEach { f -> m[f.id] = st.on(f.id) }
            }
        }

        fun runFeature(f: Feature, turnOn: Boolean) {
            if (!granted) {
                log = "Shizuku belum aktif / belum diizinkan"
                return
            }
            st.game = game
            scope.launch {
                busy = true
                val res = withContext(Dispatchers.IO) {
                    if (turnOn) {
                        f.enable(st)
                    } else {
                        f.disable(st)
                        "Dikembalikan"
                    }
                }
                if (!f.oneShot) {
                    st.setOn(f.id, turnOn)
                    states[f.id] = turnOn
                }
                log = f.title + ": " + res
                busy = false
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text("BoostDeck", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Orange)
            Text("Optimasi game via Shizuku", color = Color.Gray, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(12.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val status = when {
                            granted -> "Shizuku: Terhubung"
                            binderUp -> "Shizuku: Aktif, belum diizinkan"
                            else -> "Shizuku: Belum jalan"
                        }
                        Text(status, fontWeight = FontWeight.SemiBold)
                        if (!binderUp) {
                            Text(
                                "Buka app Shizuku lalu Start",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                    }
                    if (binderUp && !granted) {
                        Button(onClick = { Shizuku.requestPermission(1) }) {
                            Text("Izinkan")
                        }
                    } else if (!binderUp) {
                        OutlinedButton(onClick = {
                            val i = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                            if (i != null) startActivity(i)
                        }) {
                            Text("Buka Shizuku")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = game,
                onValueChange = { game = it.trim() },
                label = { Text("Package game") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                AssistChip(onClick = { game = "com.dts.freefireth" }, label = { Text("FF") })
                AssistChip(onClick = { game = "com.dts.freefiremax" }, label = { Text("FF MAX") })
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(features) { f ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Text(f.title, fontWeight = FontWeight.SemiBold)
                                Text(f.desc, color = Color.Gray, fontSize = 12.sp)
                            }
                            if (f.oneShot) {
                                Button(enabled = !busy, onClick = { runFeature(f, true) }) {
                                    Text("Jalankan")
                                }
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

            Spacer(modifier = Modifier.height(8.dp))
            Text(if (busy) "Memproses..." else log, color = Orange, fontSize = 12.sp)
        }
    }
}