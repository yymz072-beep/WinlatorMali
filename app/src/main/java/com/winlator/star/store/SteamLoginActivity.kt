package com.winlator.star.store

import com.winlator.star.cn

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.winlator.star.ui.theme.WinlatorTheme

class SteamLoginActivity : ComponentActivity(), SteamAuthManager.AuthListener {

    private var username by mutableStateOf("")
    private var password by mutableStateOf("")
    private var isLoading by mutableStateOf(false)
    private var statusText by mutableStateOf("")
    private var isStatusError by mutableStateOf(false)
    private var guardDialog by mutableStateOf<GuardDialogData?>(null)

    private var connectWaitListener: SteamRepository.SteamEventListener? = null
    private var pendingUsername: String? = null
    private var pendingPassword: String? = null
    private var reachState = 0
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val connectTimeoutRunnable = Runnable {
        connectWaitListener?.let { SteamRepository.getInstance().removeListener(it) }
        connectWaitListener = null
        pendingUsername = null; pendingPassword = null
        val msg = when (reachState) {
            1    -> "Steam CM 连接超时（27017 端口可能被挡）—— 正在改走 443 WebSocket 或试试 VPN / 移动数据。"
            2    -> "当前网络屏蔽了 Steam，需要 VPN。"
            3    -> "检测不到网络连接。"
            else -> "连不上 Steam 服务器：TCP 27017 不通，已启用 443 WebSocket 通道，请重试登录。"
        }
        onFailure(msg)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WinlatorTheme {
                SteamLoginScreen(
                    username = username,
                    password = password,
                    isLoading = isLoading,
                    statusText = statusText,
                    isStatusError = isStatusError,
                    onUsernameChange = { username = it },
                    onPasswordChange = { password = it },
                    onLoginClick = { onLoginClicked() },
                    onQrClick = {
                        startActivity(Intent(this@SteamLoginActivity, QrLoginActivity::class.java))
                    },
                )
                guardDialog?.let { data ->
                    SteamGuardDialog(
                        title = data.title,
                        message = data.message,
                        onDismiss = { guardDialog = null },
                        onSubmit = { code ->
                            guardDialog = null
                            statusText = "Verifying…"
                            isStatusError = false
                            isLoading = true
                            SteamAuthManager.getInstance().submitGuardCode(code)
                        },
                        onCancel = {
                            guardDialog = null
                            SteamAuthManager.getInstance().cancelAuth()
                            statusText = "Sign-in cancelled."
                            isStatusError = false
                            isLoading = false
                        },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(connectTimeoutRunnable)
        connectWaitListener?.let { SteamRepository.getInstance().removeListener(it) }
        connectWaitListener = null
        super.onDestroy()
        SteamAuthManager.getInstance().cancelAuth()
    }

    private fun onLoginClicked() {
        val u = username.trim()
        val p = password
        if (u.isEmpty()) { statusText = "Enter your username."; isStatusError = true; return }
        if (p.isEmpty())  { statusText = "Enter your password."; isStatusError = true; return }
        hideKeyboard()
        isStatusError = false
        statusText = "Connecting to Steam\u2026"
        isLoading = true

        val repo = SteamRepository.getInstance()
        if (repo.isConnected) {
            SteamAuthManager.getInstance().startCredentialLogin(u, p, this)
        } else {
            pendingUsername = u
            pendingPassword = p
            val listener = object : SteamRepository.SteamEventListener {
                override fun onEvent(event: String) {
                    when {
                        event == "Reachable"     -> reachState = 1
                        event == "SteamBlocked"  -> reachState = 2
                        event == "NoInternet"    -> reachState = 3
                        event == "Connected" -> {
                            repo.removeListener(this)
                            connectWaitListener = null
                            mainHandler.removeCallbacks(connectTimeoutRunnable)
                            val u = pendingUsername ?: return
                            val p = pendingPassword ?: return
                            pendingUsername = null; pendingPassword = null
                            runOnUiThread { SteamAuthManager.getInstance().startCredentialLogin(u, p, this@SteamLoginActivity) }
                        }
                        event.startsWith("Disconnected") -> {
                            repo.removeListener(this)
                            connectWaitListener = null
                            pendingUsername = null; pendingPassword = null
                            runOnUiThread { onFailure("Could not connect to Steam") }
                        }
                    }
                }
            }
            reachState = 0
            connectWaitListener = listener
            repo.addListener(listener)
            mainHandler.postDelayed(connectTimeoutRunnable, 10_000L)
        }
    }

    override fun onSteamGuardEmailRequired(emailDomain: String, codeWrong: Boolean) {
        isLoading = false
        statusText = ""
        guardDialog = GuardDialogData(
            title     = if (codeWrong) "Incorrect code — try again" else "Steam Guard",
            message   = "Enter the code Steam sent to your email ending in \u2026$emailDomain",
            isNumeric = false,
        )
    }

    override fun onSteamGuardTotpRequired(codeWrong: Boolean) {
        isLoading = false
        statusText = ""
        guardDialog = GuardDialogData(
            title     = if (codeWrong) "Incorrect code — try again" else "Steam Guard",
            message   = "Enter the code from your Steam Guard Mobile Authenticator app",
            isNumeric = true,
        )
    }

    override fun onDeviceConfirmationRequired() {
        statusText = "Approve the login in your Steam mobile app\u2026"
        isStatusError = false
        isLoading = true
    }

    override fun onSuccess(username: String, refreshToken: String) {
        SteamRepository.getInstance().loginWithToken(username, refreshToken)
        statusText = "Signed in!"
        isStatusError = false
        isLoading = false
        startActivity(Intent(this, SteamGamesActivity::class.java))
        finish()
    }

    override fun onFailure(reason: String) {
        isLoading = false
        statusText = "登录失败：$reason"
        isStatusError = true
        writeDiag(reason)
    }

    /** Writes 下载/steam_diag.txt: status + directory probe + TCP/WS reachability for CM endpoints. */
    private fun writeDiag(reason: String) {
        Thread {
            try {
                val sb = StringBuilder()
                sb.appendLine("time=" + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(java.util.Date()))
                sb.appendLine("reason=" + reason)
                sb.appendLine("reachState=" + reachState)
                sb.appendLine("username=" + pendingUsername.orEmpty())
                try { sb.appendLine("status=" + SteamRepository.getInstance().status) } catch (t: Throwable) { sb.appendLine("status=? " + t) }
                fun probe(type: String, label: String) {
                    try {
                        val u = java.net.URL("https://api.steampowered.com/ISteamDirectory/GetCMListForConnect/v1/?cellid=0&cmtype=" + type + "&maxcount=8&realm=steamglobal")
                        val c = u.openConnection() as java.net.HttpURLConnection
                        c.connectTimeout = 8000; c.readTimeout = 8000
                        val body = c.inputStream.bufferedReader().readText()
                        sb.appendLine("directory[$label] http=" + c.responseCode + " len=" + body.length)
                        val eps = Regex("\"endpoint\"\\s*:\\s*\"([^\"]+)\"").findAll(body).map { it.groupValues[1] }.take(4).toList()
                        sb.appendLine("endpoints[$label]=" + eps)
                        for (ep in eps) {
                            val host = ep.substringBefore(":"); val port = ep.substringAfter(":").toIntOrNull() ?: 443
                            val t0 = System.currentTimeMillis()
                            try {
                                java.net.Socket().use { it.connect(java.net.InetSocketAddress(host, port), 4000) }
                                sb.appendLine("connect $ep OK " + (System.currentTimeMillis() - t0) + "ms")
                            } catch (e: Throwable) {
                                sb.appendLine("connect $ep FAIL " + (System.currentTimeMillis() - t0) + "ms " + e)
                            }
                        }
                    } catch (t: Throwable) { sb.appendLine("probe[$label] failed: " + t) }
                }
                probe("websockets", "wss443")
                probe("netfilter", "tcp27017")
                val dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                val f = java.io.File(dir, "steam_diag.txt")
                f.writeText(sb.toString())
            } catch (_: Throwable) { }
        }.start()
    }

    private fun hideKeyboard() {
        currentFocus?.let { v ->
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(v.windowToken, 0)
        }
    }
}

private data class GuardDialogData(
    val title: String,
    val message: String,
    val isNumeric: Boolean,
)

@Composable
private fun SteamGuardDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(5) },
                    label = { Text("Code".cn()) },
                    singleLine = true,
                    placeholder = { Text(if (title.contains("Authenticator")) "5-digit code" else "5-character code") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (title.contains("Authenticator")) KeyboardType.Number else KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmit(code.trim()) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onCancel) { Text("Cancel".cn()) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSubmit(code.trim()) },
                        enabled = code.trim().isNotEmpty(),
                    ) { Text("Submit".cn()) }
                }
            }
        }
    }
}

@Composable
private fun SteamLoginScreen(
    username: String,
    password: String,
    isLoading: Boolean,
    statusText: String,
    isStatusError: Boolean,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLoginClick: () -> Unit,
    onQrClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Steam".cn(),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Sign in to your account",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))

        OutlinedTextField(
            value = username,
            onValueChange = onUsernameChange,
            label = { Text("Username".cn()) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("Password".cn()) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onLoginClick() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onLoginClick,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(8.dp),
        ) { Text("Sign In".cn()) }
        Spacer(Modifier.height(12.dp))

        // QR sign-in re-enabled: a QR-originated session stores the same
        // username + refresh_token as a password login (SteamQrAuthManager →
        // saveSession), so it is recovered by the same logoff/reconnect path
        // (SteamRepository.onLoggedOff / reconnectNow). The QR screen shows an
        // advisory to fall back to username + password if downloads or the
        // session keep dropping after signing in this way.
        TextButton(onClick = onQrClick) {
            Text("Sign in with QR Code".cn())
        }
        Spacer(Modifier.height(16.dp))

        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.height(8.dp))
        }

        if (statusText.isNotEmpty()) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isStatusError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
