package com.winlator.star.store

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.winlator.star.ui.theme.WinlatorTheme

/**
 * Store-port: download/update surface for the two SteamLite native packages.
 *
 *  - SteamLite (agent + genuine Steam client + headless host) → imagefs/opt/steamlite
 *  - Steam host (Valve's androidarm64 libsteamclient.so)      → imagefs/usr/lib/steam-host
 *
 * Once both are installed, XServerDisplayActivity stages the real client for Steam shortcuts.
 */
class SteamLiteActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WinlatorTheme { SteamLiteScreen() }
        }
    }
}

@Composable
private fun SteamLiteScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var liteInstalled by remember { mutableStateOf(SteamLiteComponent.isInstalled(ctx)) }
    var hostInstalled by remember { mutableStateOf(SteamHostComponent.isInstalled(ctx)) }
    var busy by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var message by remember { mutableStateOf<String?>(null) }

    Scaffold { pad ->
        Column(
            Modifier
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("SteamLite（真 Steam 客户端）", style = MaterialTheme.typography.titleLarge)

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("SteamLite 包", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (liteInstalled)
                            "已安装：${SteamLiteComponent.versionLabel(SteamLiteComponent.installedVersion(ctx))}"
                        else "未安装（没有它启动仍走 Goldberg）",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (busy != null) return@Button
                            busy = "lite"; progress = 0f; message = null
                            SteamLiteComponent.downloadAsync(
                                ctx,
                                SteamLiteComponent.ProgressCallback { f -> progress = f },
                                SteamLiteComponent.DoneCallback { ok, msg ->
                                    busy = null; message = msg
                                    liteInstalled = SteamLiteComponent.isInstalled(ctx)
                                    if (ok) message = null
                                },
                            )
                        },
                        enabled = busy == null,
                    ) { Text(if (liteInstalled) "更新 SteamLite" else "下载 SteamLite") }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("Steam 宿主（Valve 客户端库）", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (hostInstalled)
                            "已安装：${SteamHostComponent.installedVersion(ctx)}"
                        else "未安装（libsteamclient.so 运行时从 Valve CDN 下载）",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (busy != null) return@Button
                            busy = "host"; progress = 0f; message = null
                            SteamHostComponent.downloadAsync(
                                ctx,
                                SteamHostComponent.ProgressCallback { f -> progress = f },
                                SteamHostComponent.DoneCallback { ok, msg ->
                                    busy = null; message = msg
                                    hostInstalled = SteamHostComponent.isInstalled(ctx)
                                    if (ok) message = null
                                },
                            )
                        },
                        enabled = busy == null,
                    ) { Text(if (hostInstalled) "更新宿主" else "下载宿主") }
                }
            }

            busy?.let {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("下载中… ${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            }
            message?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "两个都装好后，从快捷方式启动 Steam 游戏时才会走真 Steam 客户端（SteamLite）；" +
                    "否则照旧走 Goldberg。",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
