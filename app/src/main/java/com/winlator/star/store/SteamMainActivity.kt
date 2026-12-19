package com.winlator.star.store

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.winlator.star.ui.theme.WinlatorTheme

class SteamMainActivity : ComponentActivity() {

    companion object {
        private const val REQ_NOTIFICATIONS = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SteamPrefs.init(this)

        setContent {
            WinlatorTheme { SteamMainContent() }
        }

        if (needsNotificationPermission()) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQ_NOTIFICATIONS,
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // No-op: the chooser stays visible; the user picks where to go.
    }

    private fun needsNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
    }

    private fun proceed() {
        SteamForegroundService.start(this)
        if (SteamPrefs.isLoggedIn) {
            startActivity(Intent(this, SteamGamesActivity::class.java))
        } else {
            startActivity(Intent(this, SteamLoginActivity::class.java))
        }
        finish()
    }
}

@Composable
private fun SteamMainContent() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Steam", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                SteamForegroundService.start(ctx)
                ctx.startActivity(
                    Intent(ctx, if (SteamPrefs.isLoggedIn) SteamGamesActivity::class.java else SteamLoginActivity::class.java)
                )
                (ctx as? android.app.Activity)?.finish()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Steam 商店 / 游戏库") }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { ctx.startActivity(Intent(ctx, SteamLiteActivity::class.java)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("SteamLite 组件（真客户端 / 掉卡 / 在线）") }
    }
}
