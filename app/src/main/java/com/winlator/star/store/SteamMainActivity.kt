package com.winlator.star.store

import com.winlator.star.cn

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

        // Store port: the SteamLite package ships inside the APK — install it silently in the
        // background (no UI entry); the Valve client lib is fetched from Valve's CDN when missing.
        Thread({
            try {
                if (!SteamLiteComponent.isInstalled(this)) SteamLiteComponent.installFromBundledAsset(this) {}
            } catch (_: Throwable) {}
            try {
                if (!SteamHostComponent.isInstalled(this)) SteamHostComponent.downloadAsync(this, SteamHostComponent.ProgressCallback {}, SteamHostComponent.DoneCallback { _, _ -> })
            } catch (_: Throwable) {}
        }, "steamlite-bundle-install").start()

        if (needsNotificationPermission()) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQ_NOTIFICATIONS,
            )
        } else {
            proceed()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        proceed()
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}
