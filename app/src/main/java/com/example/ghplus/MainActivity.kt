package com.example.ghplus

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val sharedUris = mutableStateListOf<Uri>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShare(intent)

        val prefs = getSharedPreferences("gh", MODE_PRIVATE)
        GitHubApi.token = prefs.getString("token", null)
        val savedLogin = prefs.getString("login", null)

        setContent {
            GHPlusTheme {
                AppRoot(
                    initialToken = GitHubApi.token,
                    initialLogin = savedLogin,
                    sharedUris = sharedUris,
                    readFile = { uri -> readFile(uri) },
                    onSaveToken = { token, login ->
                        prefs.edit().putString("token", token).putString("login", login).apply()
                    },
                    onLogout = {
                        prefs.edit().remove("token").remove("login").apply()
                        GitHubApi.token = null
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleShare(i: Intent) {
        when (i.action) {
            Intent.ACTION_SEND -> i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { sharedUris.add(it) }
            Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { sharedUris.addAll(it) }
        }
    }

    private fun readFile(u: Uri): Pair<String, ByteArray> {
        val name = contentResolver.query(u, null, null, null, null)?.use {
            if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        } ?: "file_${System.currentTimeMillis()}"
        return name to contentResolver.openInputStream(u)!!.use { it.readBytes() }
    }
}

@Composable
fun AppRoot(
    initialToken: String?,
    initialLogin: String?,
    sharedUris: List<Uri>,
    readFile: (Uri) -> Pair<String, ByteArray>,
    onSaveToken: (String, String) -> Unit,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var loggedIn by remember { mutableStateOf(initialToken != null) }
    var login by remember { mutableStateOf(initialLogin ?: "") }
    var currentTab by remember { mutableStateOf("repos") }
    var repos by remember { mutableStateOf<List<GitHubApi.Repo>>(emptyList()) }

    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            try { repos = withContext(Dispatchers.IO) { GitHubApi.repos() } }
            catch (_: Exception) {}
        }
    }

    if (!loggedIn) {
        AuthScreen(onLoggedIn = { userLogin ->
            login = userLogin
            onSaveToken(GitHubApi.token!!, userLogin)
            loggedIn = true
        })
        return
    }

    Box(Modifier.fillMaxSize().background(Background)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (currentTab) {
                    "repos" -> RepoListScreen(sharedUris = sharedUris, readFile = readFile)
                    "actions" -> ActionsScreen(repos = repos)
                    "prs" -> PullRequestScreen(repos = repos)
                    "search" -> SearchScreen()
                    "profile" -> ProfileScreen(login = login, repos = repos, onLogout = {
                        onLogout()
                        loggedIn = false
                        login = ""
                        repos = emptyList()
                    })
                }
            }
            BottomNav(current = currentTab, onSelect = { currentTab = it })
        }
    }
}
