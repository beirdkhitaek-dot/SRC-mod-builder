package com.example.ghplus

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RepoListScreen(sharedUris: List<android.net.Uri>, readFile: (android.net.Uri) -> Pair<String, ByteArray>) {
    val scope = rememberCoroutineScope()
    var repos by remember { mutableStateOf<List<GitHubApi.Repo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var selectedRepo by remember { mutableStateOf<GitHubApi.Repo?>(null) }

    LaunchedEffect(Unit) {
        try {
            repos = withContext(Dispatchers.IO) { GitHubApi.repos() }
        } catch (e: Exception) {
            error = e.message ?: "Failed to load repos"
        } finally {
            loading = false
        }
    }

    if (selectedRepo != null) {
        FileBrowserScreen(
            repo = selectedRepo!!,
            sharedUris = sharedUris,
            readFile = readFile,
            onBack = { selectedRepo = null }
        )
        return
    }

    Column(Modifier.fillMaxSize().background(Background)) {
        TopBar("Repositories", "${repos.size} repos") {
            IconButton(onClick = {
                loading = true
                scope.launch {
                    try { repos = withContext(Dispatchers.IO) { GitHubApi.repos() } }
                    catch (e: Exception) { error = e.message ?: "Error" }
                    finally { loading = false }
                }
            }) { Icon(Icons.Default.Refresh, null, tint = TextSecondary) }
        }

        if (error.isNotEmpty()) ErrorBanner(error) { error = "" }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Purple)
            }
        } else if (repos.isEmpty()) {
            EmptyState(Icons.Default.FolderOpen, "No repositories", "Create a repo on GitHub to get started")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(repos) { repo ->
                    RepoCard(repo) { selectedRepo = repo }
                }
            }
        }
    }
}

@Composable
fun RepoCard(repo: GitHubApi.Repo, onClick: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth().padding(0.dp), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FolderOpen, null, tint = Cyan, modifier = Modifier.size(16.dp))
                    Text(repo.fullName.substringAfter("/"), color = TextPrimary,
                        fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                if (repo.isPrivate) StatusBadge("Private", NeonYellow)
            }
            if (repo.description.isNotEmpty()) {
                Text(repo.description, color = TextSecondary, fontSize = 13.sp, maxLines = 2)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (repo.language.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(langColor(repo.language)))
                        Text(repo.language, color = TextSecondary, fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = NeonYellow, modifier = Modifier.size(12.dp))
                    Text("${repo.stars}", color = TextSecondary, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ForkLeft, null, tint = TextSecondary, modifier = Modifier.size(12.dp))
                    Text("${repo.forks}", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

fun langColor(lang: String) = when (lang.lowercase()) {
    "kotlin" -> Color(0xFF7F52FF)
    "java" -> Color(0xFFB07219)
    "python" -> Color(0xFF3572A5)
    "javascript" -> Color(0xFFF1E05A)
    "typescript" -> Color(0xFF2B7489)
    "swift" -> Color(0xFFFF5733)
    "rust" -> Color(0xFFDEA584)
    "go" -> Color(0xFF00ADD8)
    "dart" -> Color(0xFF00B4AB)
    else -> TextMuted
}

@Composable
fun FileBrowserScreen(
    repo: GitHubApi.Repo,
    sharedUris: List<android.net.Uri>,
    readFile: (android.net.Uri) -> Pair<String, ByteArray>,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var path by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<GitHubApi.Entry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var editingFile by remember { mutableStateOf<String?>(null) }
    var fileContent by remember { mutableStateOf("") }
    var editedContent by remember { mutableStateOf("") }
    var loadingFile by remember { mutableStateOf(false) }
    var showCreateBranch by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("") }

    fun refresh() {
        loading = true
        scope.launch {
            try { items = withContext(Dispatchers.IO) { GitHubApi.list(repo.fullName, path) } }
            catch (e: Exception) { error = e.message ?: "Error" }
            finally { loading = false }
        }
    }

    LaunchedEffect(path) { refresh() }

    BackHandler {
        when {
            editingFile != null -> editingFile = null
            path.isNotEmpty() -> { path = path.substringBeforeLast('/', "") }
            else -> onBack()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            status = "Uploading ${uris.size} file(s)…"
            scope.launch {
                try {
                    val files = uris.map { readFile(it) }
                    withContext(Dispatchers.IO) {
                        GitHubApi.uploadFiles(repo.fullName, repo.defaultBranch, path, files,
                            "Upload ${files.size} file(s) via GitHub Plus")
                    }
                    status = "Uploaded ✓"
                    refresh()
                } catch (e: Exception) { error = e.message ?: "Upload failed" }
            }
        }
    }

    // File editor view
    if (editingFile != null) {
        Column(Modifier.fillMaxSize().background(Background)) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { editingFile = null }) {
                        Icon(Icons.Default.ArrowBack, null, tint = TextSecondary)
                    }
                    Column {
                        Text(editingFile!!.substringAfterLast('/'), color = TextPrimary,
                            fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("Editing", color = TextSecondary, fontSize = 12.sp)
                    }
                }
                GradientButton("Save", onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                GitHubApi.updateFile(repo.fullName, editingFile!!, editedContent,
                                    "Update ${editingFile!!.substringAfterLast('/')} via GitHub Plus",
                                    repo.defaultBranch)
                            }
                            status = "Saved ✓"
                            editingFile = null
                        } catch (e: Exception) { error = e.message ?: "Save failed" }
                    }
                }, icon = Icons.Default.Save)
            }
            if (loadingFile) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Purple)
                }
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .background(Surface1, CardShape)
                        .border(1.dp, GlassStroke, CardShape)
                        .padding(12.dp)
                ) {
                    BasicTextField(
                        value = editedContent,
                        onValueChange = { editedContent = it },
                        modifier = Modifier.fillMaxSize(),
                        textStyle = TextStyle(
                            color = TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        ),
                        cursorBrush = SolidColor(Cyan)
                    )
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().background(Background)) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (path.isEmpty()) onBack()
                    else path = path.substringBeforeLast('/', "")
                }) { Icon(Icons.Default.ArrowBack, null, tint = TextSecondary) }
                Column {
                    Text(repo.fullName.substringAfter("/"), color = TextPrimary,
                        fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(if (path.isEmpty()) "/" else "/$path", color = TextSecondary, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                    Icon(Icons.Default.Upload, null, tint = Cyan)
                }
                IconButton(onClick = { showCreateBranch = true }) {
                    Icon(Icons.Default.AccountTree, null, tint = TextSecondary)
                }
                IconButton(onClick = { refresh() }) {
                    Icon(Icons.Default.Refresh, null, tint = TextSecondary)
                }
            }
        }

        if (sharedUris.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .background(Purple.copy(0.15f), CardShape)
                    .border(1.dp, Purple.copy(0.3f), CardShape)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${sharedUris.size} shared file(s) ready", color = TextPrimary, fontSize = 13.sp)
                GradientButton("Upload here", onClick = {
                    scope.launch {
                        try {
                            val files = sharedUris.map { readFile(it) }
                            withContext(Dispatchers.IO) {
                                GitHubApi.uploadFiles(repo.fullName, repo.defaultBranch, path, files,
                                    "Upload shared files via GitHub Plus")
                            }
                            status = "Uploaded ✓"
                            refresh()
                        } catch (e: Exception) { error = e.message ?: "Upload failed" }
                    }
                })
            }
            Spacer(Modifier.height(8.dp))
        }

        if (error.isNotEmpty()) { ErrorBanner(error) { error = "" }; Spacer(Modifier.height(8.dp)) }
        if (status.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .background(NeonGreen.copy(0.12f), CardShape).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CheckCircle, null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                Text(status, color = NeonGreen, fontSize = 13.sp)
            }
            Spacer(Modifier.height(8.dp))
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Purple)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(items) { entry ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (entry.isDir) {
                                    path = entry.path
                                } else {
                                    editingFile = entry.path
                                    loadingFile = true
                                    scope.launch {
                                        try {
                                            fileContent = withContext(Dispatchers.IO) {
                                                GitHubApi.fileContent(repo.fullName, entry.path)
                                            }
                                            editedContent = fileContent
                                        } catch (e: Exception) {
                                            error = e.message ?: "Failed to load file"
                                            editingFile = null
                                        } finally { loadingFile = false }
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (entry.isDir) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                            null,
                            tint = if (entry.isDir) Cyan else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(entry.name, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (!entry.isDir && entry.size > 0) {
                            Text(formatSize(entry.size), color = TextMuted, fontSize = 11.sp)
                        }
                        if (entry.isDir) {
                            Icon(Icons.Default.ChevronRight, null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                    Divider(color = GlassStroke, thickness = 0.5.dp)
                }
            }
        }
    }

    if (showCreateBranch) {
        AlertDialog(
            onDismissRequest = { showCreateBranch = false },
            containerColor = Surface1,
            title = { Text("Create Branch", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newBranchName,
                    onValueChange = { newBranchName = it },
                    label = { Text("Branch name", color = TextSecondary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = Purple, unfocusedBorderColor = GlassStroke
                    )
                )
            },
            confirmButton = {
                GradientButton("Create", onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                GitHubApi.createBranch(repo.fullName, newBranchName, repo.defaultBranch)
                            }
                            status = "Branch '$newBranchName' created"
                            showCreateBranch = false
                            newBranchName = ""
                        } catch (e: Exception) { error = e.message ?: "Failed" }
                    }
                })
            },
            dismissButton = {
                TextButton(onClick = { showCreateBranch = false }) { Text("Cancel", color = TextMuted) }
            }
        )
    }
}

fun formatSize(bytes: Int) = when {
    bytes < 1024 -> "${bytes}B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> "${bytes / (1024 * 1024)}MB"
}
