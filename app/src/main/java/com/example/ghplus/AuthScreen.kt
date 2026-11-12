package com.example.ghplus

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AuthScreen(onLoggedIn: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var mode by remember { mutableStateOf("choice") } // choice | device | pat
    var userCode by remember { mutableStateOf("") }
    var deviceCode by remember { mutableStateOf("") }
    var interval by remember { mutableStateOf(5L) }
    var patValue by remember { mutableStateOf("") }
    var patVisible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Box(
        Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        // Background gradient orbs
        Box(
            Modifier
                .size(300.dp)
                .offset(x = (-60).dp, y = (-120).dp)
                .background(
                    Brush.radialGradient(listOf(Purple.copy(0.15f), Color.Transparent)),
                    RoundedCornerShape(50)
                )
        )
        Box(
            Modifier
                .size(250.dp)
                .offset(x = 80.dp, y = 100.dp)
                .background(
                    Brush.radialGradient(listOf(Cyan.copy(0.1f), Color.Transparent)),
                    RoundedCornerShape(50)
                )
        )

        Column(
            Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Logo area
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(NeonGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Code, null, tint = TextPrimary, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("GitHub Plus", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                Text("The GitHub client you deserve", color = TextSecondary, fontSize = 14.sp)
            }

            if (error.isNotEmpty()) {
                ErrorBanner(error) { error = "" }
            }

            when (mode) {
                "choice" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        GradientButton(
                            "Sign in with GitHub",
                            onClick = { mode = "device" },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Default.Language
                        )
                        OutlinedButton(
                            onClick = { mode = "pat" },
                            modifier = Modifier.fillMaxWidth(),
                            shape = PillShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GlassStroke)
                        ) {
                            Icon(Icons.Default.Key, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Use Personal Access Token")
                        }
                    }
                }

                "device" -> {
                    if (userCode.isEmpty()) {
                        if (loading) {
                            CircularProgressIndicator(color = Purple, modifier = Modifier.size(40.dp))
                            Text("Connecting to GitHub…", color = TextSecondary, fontSize = 13.sp)
                        } else {
                            LaunchedEffect(Unit) {
                                loading = true
                                try {
                                    val d = withContext(Dispatchers.IO) { GitHubApi.startDeviceFlow() }
                                    userCode = d.getString("user_code")
                                    deviceCode = d.getString("device_code")
                                    interval = d.optLong("interval", 5)
                                    context.startActivity(Intent(Intent.ACTION_VIEW,
                                        Uri.parse(d.getString("verification_uri"))))
                                    scope.launch {
                                        while (true) {
                                            delay(interval * 1000)
                                            val t = withContext(Dispatchers.IO) {
                                                runCatching { GitHubApi.pollDeviceFlow(deviceCode) }.getOrNull()
                                            }
                                            if (t != null) {
                                                GitHubApi.token = t
                                                val login = withContext(Dispatchers.IO) { GitHubApi.currentUser().login }
                                                onLoggedIn(login)
                                                break
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    error = e.message ?: "Failed to start login"
                                    mode = "choice"
                                } finally {
                                    loading = false
                                }
                            }
                        }
                    } else {
                        GlassCard(Modifier.fillMaxWidth().padding(4.dp)) {
                            Column(
                                Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text("Enter this code on GitHub", color = TextSecondary, fontSize = 13.sp)
                                Text(
                                    userCode,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 32.sp,
                                    letterSpacing = 6.sp,
                                    textAlign = TextAlign.Center
                                )
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(color = Cyan, modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp)
                                    Text("Waiting for authorization…", color = TextSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                        TextButton(onClick = { mode = "choice"; userCode = "" }) {
                            Text("Cancel", color = TextMuted)
                        }
                    }
                }

                "pat" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Personal Access Token", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = patValue,
                            onValueChange = { patValue = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("ghp_xxxxxxxxxxxx", color = TextMuted) },
                            visualTransformation = if (patVisible) VisualTransformation.None
                            else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { patVisible = !patVisible }) {
                                    Icon(if (patVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        null, tint = TextMuted)
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedBorderColor = Purple,
                                unfocusedBorderColor = GlassStroke,
                                cursorColor = Purple
                            ),
                            shape = CardShape
                        )
                        GradientButton(
                            if (loading) "Verifying…" else "Sign in",
                            enabled = patValue.isNotBlank() && !loading,
                            onClick = {
                                scope.launch {
                                    loading = true
                                    error = ""
                                    try {
                                        val login = withContext(Dispatchers.IO) { GitHubApi.loginWithToken(patValue) }
                                        GitHubApi.token = patValue
                                        onLoggedIn(login)
                                    } catch (e: Exception) {
                                        error = "Invalid token: ${e.message}"
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Default.Login
                        )
                        TextButton(onClick = { mode = "choice" }) {
                            Text("Back", color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}
