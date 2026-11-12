package com.example.ghplus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ActionsScreen(repos: List<GitHubApi.Repo>) {
    val scope = rememberCoroutineScope()
    var selectedRepo by remember { mutableStateOf<GitHubApi.Repo?>(null) }
    var workflows by remember { mutableStateOf<List<GitHubApi.Workflow>>(emptyList()) }
    var runs by remember { mutableStateOf<List<GitHubApi.WorkflowRun>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var logs by remember { mutableStateOf<String?>(null) }
    var logsRunId by remember { mutableStateOf<Long?>(null) }
    var showRepoPicker by remember { mutableStateOf(false) }

    fun loadRuns(repo: GitHubApi.Repo) {
        loading = true
        scope.launch {
            try {
                workflows = withContext(Dispatchers.IO) { GitHubApi.workflows(repo.fullName) }
                runs = withContext(Dispatchers.IO) { GitHubApi.workflowRuns(repo.fullName) }
            } catch (e: Exception) { error = e.message ?: "Error" }
            finally { loading = false }
        }
    }

    // Log view
    if (logs != null) {
        Column(Modifier.fillMaxSize().background(Background)) {
            Row(Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { logs = null }) {
                        Icon(Icons.Default.ArrowBack, null, tint = TextSecondary)
                    }
                    Text("Run Logs", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = {
                        logsRunId?.let { id ->
                            selectedRepo?.let { repo ->
                                scope.launch {
                                    try { withContext(Dispatchers.IO) { GitHubApi.rerunWorkflow(repo.fullName, id) }
                                    } catch (e: Exception) { error = e.message ?: "Error" }
                                }
                            }
                        }
                    }) { Icon(Icons.Default.Replay, null, tint = Cyan) }
                    IconButton(onClick = {
                        logsRunId?.let { id ->
                            selectedRepo?.let { repo ->
                                scope.launch {
                                    try { withContext(Dispatchers.IO) { GitHubApi.cancelRun(repo.fullName, id) }
                                    } catch (e: Exception) { error = e.message ?: "Error" }
                                }
                            }
                        }
                    }) { Icon(Icons.Default.Stop, null, tint = NeonRed) }
                }
            }
            Box(
                Modifier.fillMaxSize().padding(horizontal = 16.dp)
                    .background(Color(0xFF0D1117), RoundedCornerShape(12.dp))
                    .border(1.dp, GlassStroke, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                LazyColumn {
                    item {
                        Text(logs ?: "", color = NeonGreen, fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().background(Background)) {
        TopBar(
            "Actions",
            selectedRepo?.fullName?.substringAfter("/") ?: "Select a repo"
        ) {
            IconButton(onClick = { showRepoPicker = true }) {
                Icon(Icons.Default.SwapHoriz, null, tint = Cyan)
            }
            if (selectedRepo != null) {
                IconButton(onClick = { selectedRepo?.let { loadRuns(it) } }) {
                    Icon(Icons.Default.Refresh, null, tint = TextSecondary)
                }
            }
        }

        if (error.isNotEmpty()) { ErrorBanner(error) { error = "" }; Spacer(Modifier.height(8.dp)) }

        if (selectedRepo == null) {
            EmptyState(Icons.Default.PlayCircle, "No repo selected",
                "Tap the swap icon to pick a repository")
        } else if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Purple)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Workflows
                if (workflows.isNotEmpty()) {
                    item { SectionHeader("Workflows") }
                    items(workflows) { wf ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlayCircleOutline, null, tint = Cyan,
                                        modifier = Modifier.size(20.dp))
                                    Column {
                                        Text(wf.name, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                        Text(wf.path, color = TextMuted, fontSize = 11.sp)
                                    }
                                }
                                GradientButton("Run", onClick = {
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                GitHubApi.triggerWorkflow(selectedRepo!!.fullName,
                                                    wf.id, selectedRepo!!.defaultBranch)
                                            }
                                            loadRuns(selectedRepo!!)
                                        } catch (e: Exception) { error = e.message ?: "Error" }
                                    }
                                }, modifier = Modifier.height(36.dp))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }

                // Recent runs
                if (runs.isNotEmpty()) {
                    item { SectionHeader("Recent Runs") }
                    items(runs) { run ->
                        RunCard(run, onClick = {
                            logsRunId = run.id
                            scope.launch {
                                try {
                                    logs = withContext(Dispatchers.IO) {
                                        GitHubApi.workflowRunLogs(selectedRepo!!.fullName, run.id)
                                    }
                                } catch (e: Exception) { error = e.message ?: "Failed to load logs" }
                            }
                        })
                    }
                }
            }
        }
    }

    if (showRepoPicker) {
        AlertDialog(
            onDismissRequest = { showRepoPicker = false },
            containerColor = Surface1,
            title = { Text("Select Repository", color = TextPrimary) },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(repos) { repo ->
                        Row(
                            Modifier.fillMaxWidth().clip(CardShape)
                                .clickable {
                                    selectedRepo = repo
                                    showRepoPicker = false
                                    loadRuns(repo)
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.FolderOpen, null, tint = Cyan, modifier = Modifier.size(16.dp))
                            Text(repo.fullName.substringAfter("/"), color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
fun RunCard(run: GitHubApi.WorkflowRun, onClick: () -> Unit) {
    val (statusColor, statusIcon) = when {
        run.status == "completed" && run.conclusion == "success" -> NeonGreen to Icons.Default.CheckCircle
        run.status == "completed" && run.conclusion == "failure" -> NeonRed to Icons.Default.Cancel
        run.status == "in_progress" -> NeonYellow to Icons.Default.HourglassTop
        run.status == "queued" -> TextSecondary to Icons.Default.Schedule
        else -> TextMuted to Icons.Default.Circle
    }

    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(statusIcon, null, tint = statusColor, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(run.name, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text(run.headCommit.take(60), color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(run.branch, Cyan)
                    Text(run.createdAt.take(10), color = TextMuted, fontSize = 11.sp)
                }
            }
            Icon(Icons.Default.ChevronRight, null, tint = TextMuted, modifier = Modifier.size(16.dp))
        }
    }
}
