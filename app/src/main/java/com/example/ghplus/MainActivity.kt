package com.example.ghplus

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val shared = mutableStateListOf<Uri>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShare(intent)
        val prefs = getSharedPreferences("gh", MODE_PRIVATE)
        GitHubApi.token = prefs.getString("token", null)
        setContent { MaterialTheme { App(prefs.edit()) { shared } } }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleShare(intent) }

    @Suppress("DEPRECATION")
    private fun handleShare(i: Intent) {
        when (i.action) {
            Intent.ACTION_SEND -> i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { shared.add(it) }
            Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { shared.addAll(it) }
        }
    }

    private fun readFile(u: Uri): Pair<String, ByteArray> {
        val name = contentResolver.query(u, null, null, null, null)?.use {
            if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        } ?: "file_${System.currentTimeMillis()}"
        return name to contentResolver.openInputStream(u)!!.use { it.readBytes() }
    }

    @Composable
    fun App(prefs: android.content.SharedPreferences.Editor, sharedFn: () -> MutableList<Uri>) {
        val scope = rememberCoroutineScope()
        var loggedIn by remember { mutableStateOf(GitHubApi.token != null) }
        var code by remember { mutableStateOf<String?>(null) }
        var repo by remember { mutableStateOf<String?>(null) }
        var path by remember { mutableStateOf("") }
        var items by remember { mutableStateOf<List<GitHubApi.Entry>>(emptyList()) }
        var repos by remember { mutableStateOf<List<String>>(emptyList()) }
        var status by remember { mutableStateOf("") }
        val pending = sharedFn()

        fun <T> io(block: () -> T, ok: (T) -> Unit) = scope.launch {
            try { ok(withContext(Dispatchers.IO) { block() }) } catch (e: Exception) { status = e.message ?: "error" }
        }
        fun refresh() { repo?.let { r -> io({ GitHubApi.list(r, path) }) { items = it } } }
        fun upload(uris: List<Uri>) {
            val r = repo ?: return
            status = "Uploading ${uris.size} file(s)…"
            io({
                val files = uris.map { readFile(it) }
                GitHubApi.uploadFiles(r, GitHubApi.defaultBranch(r), path, files, "Upload ${files.size} file(s) via GitHub Plus")
            }) { status = "Uploaded ✓"; pending.clear(); refresh() }
        }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) upload(it) }

        LaunchedEffect(loggedIn) { if (loggedIn) io({ GitHubApi.repos() }) { repos = it } }
        BackHandler(repo != null) {
            if (path.isEmpty()) repo = null else { path = path.substringBeforeLast('/', ""); refresh() }
        }

        Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
            when {
                !loggedIn -> {
                    Button(onClick = {
                        scope.launch {
                            try {
                                val d = withContext(Dispatchers.IO) { GitHubApi.startDeviceFlow() }
                                code = d.getString("user_code")
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(d.getString("verification_uri"))))
                                while (true) {
                                    delay(d.optLong("interval", 5) * 1000)
                                    val t = withContext(Dispatchers.IO) { GitHubApi.pollDeviceFlow(d.getString("device_code")) }
                                    if (t != null) { GitHubApi.token = t; prefs.putString("token", t).apply(); loggedIn = true; break }
                                }
                            } catch (e: Exception) { status = e.message ?: "error" }
                        }
                    }) { Text("Log in with GitHub") }
                    code?.let { Text("Enter this code on GitHub: $it", style = MaterialTheme.typography.headlineSmall) }
                }
                repo == null -> {
                    Text("Your repos", style = MaterialTheme.typography.titleLarge)
                    if (pending.isNotEmpty()) Text("${pending.size} shared file(s) ready: open a repo and tap Upload here")
                    LazyColumn { items(repos) { r ->
                        Text(r, Modifier.fillMaxWidth().clickable { repo = r; path = ""; refresh() }.padding(12.dp))
                    } }
                }
                else -> {
                    Text("$repo/$path", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Import files") }
                        if (pending.isNotEmpty()) Button(onClick = { upload(pending.toList()) }) { Text("Upload ${pending.size} here") }
                    }
                    LazyColumn { items(items) { e ->
                        Text((if (e.isDir) "📁 " else "📄 ") + e.name,
                            Modifier.fillMaxWidth().clickable { if (e.isDir) { path = e.path; refresh() } }.padding(12.dp))
                    } }
                }
            }
            if (status.isNotEmpty()) Text(status, color = MaterialTheme.colorScheme.primary)
        }
    }
}
