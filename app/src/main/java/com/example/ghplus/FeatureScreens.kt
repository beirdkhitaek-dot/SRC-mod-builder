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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ══════════════════════════════════════════════════════════════════════════════
// PULL REQUESTS
// ══════════════════════════════════════════════════════════════════════════════
@Composable
fun PullRequestScreen(repos: List<GitHubApi.Repo>) {
    val scope = rememberCoroutineScope()
    var selectedRepo by remember { mutableStateOf<GitHubApi.Repo?>(null) }
    var prs by remember { mutableStateOf<List<GitHubApi.PR>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var stateFilter by remember { mutableStateOf("open") }
    var showCreate by remember { mutableStateOf(false) }
    var showRepoPicker by remember { mutableStateOf(false) }
    var newPrTitle by remember { mutableStateOf("") }
    var newPrBody by remember { mutableStateOf("") }
    var newPrHead by remember { mutableStateOf("") }
    var branches by remember { mutableStateOf<List<String>>(emptyList()) }

    fun loadPRs(repo: GitHubApi.Repo) {
        loading = true
        scope.launch {
            try {
                prs = withContext(Dispatchers.IO) { GitHubApi.pullRequests(repo.fullName, stateFilter) }
                branches = withContext(Dispatchers.IO) { GitHubApi.branches(repo.fullName) }
            } catch (e: Exception) { error = e.message ?: "Error" }
            finally { loading = false }
        }
    }

    Column(Modifier.fillMaxSize().background(Background)) {
        TopBar("Pull Requests", selectedRepo?.fullName?.substringAfter("/") ?: "Select a repo") {
            IconButton(onClick = { showRepoPicker = true }) {
                Icon(Icons.Default.SwapHoriz, null, tint = Cyan)
            }
            if (selectedRepo != null) {
                IconButton(onClick = { showCreate = true }) {
                    Icon(Icons.Default.Add, null, tint = NeonGreen)
                }
            }
        }

        if (selectedRepo != null) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("open", "closed").forEach { s ->
                    FilterChip(
                        selected = stateFilter == s,
                        onClick = { stateFilter = s; selectedRepo?.let { loadPRs(it) } },
                        label = { Text(s.replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Purple.copy(0.3f),
                            selectedLabelColor = TextPrimary,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        if (error.isNotEmpty()) { ErrorBanner(error) { error = "" }; Spacer(Modifier.height(8.dp)) }

        when {
            selectedRepo == null -> EmptyState(Icons.Default.MergeType, "No repo selected", "Tap swap to pick a repo")
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Purple)
            }
            prs.isEmpty() -> EmptyState(Icons.Default.MergeType, "No ${stateFilter} PRs", "")
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(prs) { pr -> PRCard(pr,
                    onMerge = {
                        scope.launch {
                            try { withContext(Dispatchers.IO) { GitHubApi.mergePR(selectedRepo!!.fullName, pr.number) }
                                selectedRepo?.let { loadPRs(it) }
                            } catch (e: Exception) { error = e.message ?: "Merge failed" }
                        }
                    },
                    onClose = {
                        scope.launch {
                            try { withContext(Dispatchers.IO) { GitHubApi.closePR(selectedRepo!!.fullName, pr.number) }
                                selectedRepo?.let { loadPRs(it) }
                            } catch (e: Exception) { error = e.message ?: "Close failed" }
                        }
                    }
                )}
            }
        }
    }

    if (showRepoPicker) {
        AlertDialog(onDismissRequest = { showRepoPicker = false }, containerColor = Surface1,
            title = { Text("Select Repository", color = TextPrimary) },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(repos) { repo ->
                        Row(Modifier.fillMaxWidth().clip(CardShape).clickable {
                            selectedRepo = repo; showRepoPicker = false; loadPRs(repo)
                        }.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FolderOpen, null, tint = Cyan, modifier = Modifier.size(16.dp))
                            Text(repo.fullName.substringAfter("/"), color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }, confirmButton = {})
    }

    if (showCreate && selectedRepo != null) {
        AlertDialog(onDismissRequest = { showCreate = false }, containerColor = Surface1,
            title = { Text("New Pull Request", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = newPrTitle, onValueChange = { newPrTitle = it },
                        label = { Text("Title", color = TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple,
                            unfocusedBorderColor = GlassStroke), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPrHead, onValueChange = { newPrHead = it },
                        label = { Text("Head branch", color = TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple,
                            unfocusedBorderColor = GlassStroke), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPrBody, onValueChange = { newPrBody = it },
                        label = { Text("Description", color = TextSecondary) }, minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple,
                            unfocusedBorderColor = GlassStroke), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                GradientButton("Create PR", onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                GitHubApi.createPR(selectedRepo!!.fullName, newPrTitle, newPrBody,
                                    newPrHead, selectedRepo!!.defaultBranch)
                            }
                            showCreate = false; newPrTitle = ""; newPrBody = ""; newPrHead = ""
                            selectedRepo?.let { loadPRs(it) }
                        } catch (e: Exception) { error = e.message ?: "Failed" }
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel", color = TextMuted) } }
        )
    }
}

@Composable
fun PRCard(pr: GitHubApi.PR, onMerge: () -> Unit, onClose: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(if (pr.draft) "Draft" else pr.state,
                        if (pr.draft) TextMuted else if (pr.state == "open") NeonGreen else NeonRed)
                    Text("#${pr.number}", color = TextMuted, fontSize = 12.sp)
                }
                Text(pr.createdAt.take(10), color = TextMuted, fontSize = 11.sp)
            }
            Text(pr.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Person, null, tint = TextMuted, modifier = Modifier.size(12.dp))
                Text(pr.author, color = TextSecondary, fontSize = 12.sp)
                Text("·", color = TextMuted)
                StatusBadge(pr.head, Purple)
                Text("→", color = TextMuted, fontSize = 12.sp)
                StatusBadge(pr.base, Cyan)
            }
            if (pr.state == "open" && !pr.draft) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton("Merge", onClick = onMerge, modifier = Modifier.weight(1f).height(36.dp),
                        icon = Icons.Default.MergeType)
                    OutlinedButton(onClick = onClose, shape = PillShape, modifier = Modifier.height(36.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonRed),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonRed.copy(0.4f))) {
                        Text("Close", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// SEARCH
// ══════════════════════════════════════════════════════════════════════════════
@Composable
fun SearchScreen() {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searchType by remember { mutableStateOf("repos") } // repos | code
    var repoResults by remember { mutableStateOf<List<GitHubApi.Repo>>(emptyList()) }
    var codeResults by remember { mutableStateOf<List<GitHubApi.SearchResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(Background)) {
        TopBar("Search")

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search GitHub…", color = TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextMuted) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = {
                        loading = true; error = ""
                        scope.launch {
                            try {
                                if (searchType == "repos") repoResults = withContext(Dispatchers.IO) { GitHubApi.searchRepos(query) }
                                else codeResults = withContext(Dispatchers.IO) { GitHubApi.searchCode(query) }
                            } catch (e: Exception) { error = e.message ?: "Search failed" }
                            finally { loading = false }
                        }
                    }) { Icon(Icons.Default.ArrowForward, null, tint = Cyan) }
                },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary, focusedBorderColor = Purple,
                    unfocusedBorderColor = GlassStroke, cursorColor = Purple),
                shape = PillShape, singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("repos", "code").forEach { t ->
                    FilterChip(selected = searchType == t, onClick = { searchType = t },
                        label = { Text(t.replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Purple.copy(0.3f),
                            selectedLabelColor = TextPrimary, labelColor = TextSecondary))
                }
            }
        }

        if (error.isNotEmpty()) { Spacer(Modifier.height(8.dp)); ErrorBanner(error) { error = "" } }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Purple)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (searchType == "repos" && repoResults.isNotEmpty()) {
                    item { Text("${repoResults.size} repositories", color = TextSecondary, fontSize = 13.sp) }
                    items(repoResults) { repo -> RepoCard(repo) {} }
                } else if (searchType == "code" && codeResults.isNotEmpty()) {
                    item { Text("${codeResults.size} results", color = TextSecondary, fontSize = 13.sp) }
                    items(codeResults) { result ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(result.path, color = Cyan, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text(result.repo, color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                } else if (query.isEmpty()) {
                    item { EmptyState(Icons.Default.Search, "Start searching", "Find repos, code, and more") }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// PROFILE (Notifications + Insights + Releases + Secrets)
// ══════════════════════════════════════════════════════════════════════════════
@Composable
fun ProfileScreen(login: String, repos: List<GitHubApi.Repo>, onLogout: () -> Unit) {
    var tab by remember { mutableStateOf("notifications") }

    Column(Modifier.fillMaxSize().background(Background)) {
        TopBar("Profile", "@$login") {
            IconButton(onClick = onLogout) {
                Icon(Icons.Default.Logout, null, tint = NeonRed)
            }
        }

        // Tab row
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "notifications" to Icons.Default.Notifications,
                "releases" to Icons.Default.NewReleases,
                "insights" to Icons.Default.BarChart,
                "secrets" to Icons.Default.Lock
            ).forEach { (t, icon) ->
                val active = tab == t
                Row(
                    Modifier
                        .clip(PillShape)
                        .background(if (active) Purple.copy(0.25f) else Color.Transparent)
                        .border(1.dp, if (active) Purple.copy(0.5f) else GlassStroke, PillShape)
                        .clickable { tab = t }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, null, tint = if (active) Cyan else TextMuted, modifier = Modifier.size(14.dp))
                    Text(t.replaceFirstChar { it.uppercase() }, color = if (active) TextPrimary else TextMuted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        when (tab) {
            "notifications" -> NotificationsTab()
            "releases" -> ReleasesTab(repos)
            "insights" -> InsightsTab(repos)
            "secrets" -> SecretsTab(repos)
        }
    }
}

@Composable
fun NotificationsTab() {
    val scope = rememberCoroutineScope()
    var notifications by remember { mutableStateOf<List<GitHubApi.Notification>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try { notifications = withContext(Dispatchers.IO) { GitHubApi.notifications() } }
        catch (e: Exception) { error = e.message ?: "Error" }
        finally { loading = false }
    }

    if (error.isNotEmpty()) { ErrorBanner(error) { error = "" }; return }

    if (loading) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Purple) }; return }

    if (notifications.isEmpty()) { EmptyState(Icons.Default.Notifications, "All caught up!", "No unread notifications"); return }

    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${notifications.count { it.unread }} unread", color = TextSecondary, fontSize = 13.sp)
                TextButton(onClick = {
                    scope.launch {
                        try { withContext(Dispatchers.IO) { GitHubApi.markAllRead() }
                            notifications = notifications.map { it.copy(unread = false) }
                        } catch (_: Exception) {}
                    }
                }) { Text("Mark all read", color = Cyan, fontSize = 12.sp) }
            }
        }
        items(notifications) { notif ->
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (notif.unread) Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Cyan))
                    else Box(Modifier.size(8.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(notif.title, color = if (notif.unread) TextPrimary else TextSecondary,
                            fontWeight = if (notif.unread) FontWeight.SemiBold else FontWeight.Normal, fontSize = 14.sp, maxLines = 2)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusBadge(notif.type, Purple)
                            Text(notif.repoName, color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReleasesTab(repos: List<GitHubApi.Repo>) {
    val scope = rememberCoroutineScope()
    var selectedRepo by remember { mutableStateOf<GitHubApi.Repo?>(null) }
    var releases by remember { mutableStateOf<List<GitHubApi.Release>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var showRepoPicker by remember { mutableStateOf(false) }
    var newTag by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newBody by remember { mutableStateOf("") }
    var isDraft by remember { mutableStateOf(false) }
    var isPrerelease by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(selectedRepo?.fullName?.substringAfter("/") ?: "Select a repo", color = TextSecondary, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { showRepoPicker = true }) { Icon(Icons.Default.SwapHoriz, null, tint = Cyan) }
                if (selectedRepo != null) IconButton(onClick = { showCreate = true }) { Icon(Icons.Default.Add, null, tint = NeonGreen) }
            }
        }

        if (error.isNotEmpty()) { ErrorBanner(error) { error = "" }; Spacer(Modifier.height(4.dp)) }

        when {
            selectedRepo == null -> EmptyState(Icons.Default.NewReleases, "No repo selected", "")
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Purple) }
            releases.isEmpty() -> EmptyState(Icons.Default.NewReleases, "No releases", "Create your first release")
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(releases) { rel ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rel.name.ifEmpty { rel.tagName }, color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (rel.draft) StatusBadge("Draft", NeonYellow)
                                    if (rel.prerelease) StatusBadge("Pre", Purple)
                                }
                            }
                            StatusBadge(rel.tagName, Cyan)
                            if (rel.assets.isNotEmpty()) {
                                Text("Assets: ${rel.assets.joinToString(", ")}", color = TextSecondary, fontSize = 12.sp)
                            }
                            Text(rel.createdAt.take(10), color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    if (showRepoPicker) {
        AlertDialog(onDismissRequest = { showRepoPicker = false }, containerColor = Surface1,
            title = { Text("Select Repository", color = TextPrimary) },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(repos) { repo ->
                        Row(Modifier.fillMaxWidth().clip(CardShape).clickable {
                            selectedRepo = repo; showRepoPicker = false
                            loading = true
                            scope.launch {
                                try { releases = withContext(Dispatchers.IO) { GitHubApi.releases(repo.fullName) } }
                                catch (e: Exception) { error = e.message ?: "Error" }
                                finally { loading = false }
                            }
                        }.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FolderOpen, null, tint = Cyan, modifier = Modifier.size(16.dp))
                            Text(repo.fullName.substringAfter("/"), color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }, confirmButton = {})
    }

    if (showCreate && selectedRepo != null) {
        AlertDialog(onDismissRequest = { showCreate = false }, containerColor = Surface1,
            title = { Text("New Release", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = newTag, onValueChange = { newTag = it },
                        label = { Text("Tag (e.g. v1.0.0)", color = TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple, unfocusedBorderColor = GlassStroke),
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newName, onValueChange = { newName = it },
                        label = { Text("Release name", color = TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple, unfocusedBorderColor = GlassStroke),
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newBody, onValueChange = { newBody = it },
                        label = { Text("Release notes", color = TextSecondary) }, minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple, unfocusedBorderColor = GlassStroke),
                        modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isDraft, onCheckedChange = { isDraft = it },
                            colors = CheckboxDefaults.colors(checkedColor = Purple))
                        Text("Draft", color = TextSecondary, fontSize = 13.sp)
                        Spacer(Modifier.width(16.dp))
                        Checkbox(checked = isPrerelease, onCheckedChange = { isPrerelease = it },
                            colors = CheckboxDefaults.colors(checkedColor = Purple))
                        Text("Pre-release", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                GradientButton("Publish", onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                GitHubApi.createRelease(selectedRepo!!.fullName, newTag, newName, newBody, isDraft, isPrerelease)
                            }
                            showCreate = false; releases = withContext(Dispatchers.IO) { GitHubApi.releases(selectedRepo!!.fullName) }
                        } catch (e: Exception) { error = e.message ?: "Failed" }
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel", color = TextMuted) } }
        )
    }
}

@Composable
fun InsightsTab(repos: List<GitHubApi.Repo>) {
    val scope = rememberCoroutineScope()
    var selectedRepo by remember { mutableStateOf<GitHubApi.Repo?>(null) }
    var views by remember { mutableStateOf<GitHubApi.TrafficViews?>(null) }
    var clones by remember { mutableStateOf<GitHubApi.TrafficViews?>(null) }
    var referrers by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showRepoPicker by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(selectedRepo?.fullName?.substringAfter("/") ?: "Select a repo", color = TextSecondary, fontSize = 13.sp)
            IconButton(onClick = { showRepoPicker = true }) { Icon(Icons.Default.SwapHoriz, null, tint = Cyan) }
        }

        if (error.isNotEmpty()) { ErrorBanner(error) { error = "" }; return }
        if (selectedRepo == null) { EmptyState(Icons.Default.BarChart, "No repo selected", ""); return }
        if (loading) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Purple) }; return }

        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            views?.let { v ->
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader("Page Views (14 days)")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                StatItem("${v.count}", "Total Views", Cyan)
                                StatItem("${v.uniques}", "Unique Visitors", Purple)
                            }
                            MiniBarChart(v.daily)
                        }
                    }
                }
            }
            clones?.let { c ->
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader("Clones (14 days)")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                StatItem("${c.count}", "Total Clones", NeonGreen)
                                StatItem("${c.uniques}", "Unique Cloners", NeonYellow)
                            }
                        }
                    }
                }
            }
            if (referrers.isNotEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader("Top Referrers")
                            referrers.take(5).forEach { (ref, count) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ref.ifEmpty { "Direct" }, color = TextSecondary, fontSize = 13.sp)
                                    Text("$count", color = Cyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRepoPicker) {
        AlertDialog(onDismissRequest = { showRepoPicker = false }, containerColor = Surface1,
            title = { Text("Select Repository", color = TextPrimary) },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(repos) { repo ->
                        Row(Modifier.fillMaxWidth().clip(CardShape).clickable {
                            selectedRepo = repo; showRepoPicker = false; loading = true
                            scope.launch {
                                try {
                                    views = withContext(Dispatchers.IO) { GitHubApi.trafficViews(repo.fullName) }
                                    clones = withContext(Dispatchers.IO) { GitHubApi.trafficClones(repo.fullName) }
                                    referrers = withContext(Dispatchers.IO) { GitHubApi.topReferrers(repo.fullName) }
                                } catch (e: Exception) { error = e.message ?: "Error" }
                                finally { loading = false }
                            }
                        }.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FolderOpen, null, tint = Cyan, modifier = Modifier.size(16.dp))
                            Text(repo.fullName.substringAfter("/"), color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }, confirmButton = {})
    }
}

@Composable
fun StatItem(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text(label, color = TextSecondary, fontSize = 11.sp)
    }
}

@Composable
fun MiniBarChart(data: List<Pair<String, Int>>) {
    if (data.isEmpty()) return
    val max = data.maxOfOrNull { it.second }?.toFloat() ?: 1f
    Row(Modifier.fillMaxWidth().height(60.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom) {
        data.forEach { (_, v) ->
            val frac = if (max == 0f) 0f else v / max
            Box(Modifier.weight(1f).fillMaxHeight(frac.coerceAtLeast(0.05f))
                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                .background(Purple.copy(0.6f + 0.4f * frac)))
        }
    }
}

@Composable
fun SecretsTab(repos: List<GitHubApi.Repo>) {
    val scope = rememberCoroutineScope()
    var selectedRepo by remember { mutableStateOf<GitHubApi.Repo?>(null) }
    var secrets by remember { mutableStateOf<List<GitHubApi.Secret>>(emptyList()) }
    var variables by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showRepoPicker by remember { mutableStateOf(false) }
    var showAddVar by remember { mutableStateOf(false) }
    var newVarName by remember { mutableStateOf("") }
    var newVarValue by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(selectedRepo?.fullName?.substringAfter("/") ?: "Select a repo", color = TextSecondary, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { showRepoPicker = true }) { Icon(Icons.Default.SwapHoriz, null, tint = Cyan) }
                if (selectedRepo != null) IconButton(onClick = { showAddVar = true }) { Icon(Icons.Default.Add, null, tint = NeonGreen) }
            }
        }

        if (error.isNotEmpty()) { ErrorBanner(error) { error = "" }; return }
        if (selectedRepo == null) { EmptyState(Icons.Default.Lock, "No repo selected", ""); return }
        if (loading) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Purple) }; return }

        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (secrets.isNotEmpty()) {
                item { SectionHeader("Secrets") }
                items(secrets) { s ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, null, tint = NeonYellow, modifier = Modifier.size(16.dp))
                                Column {
                                    Text(s.name, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                    Text("Updated ${s.updatedAt.take(10)}", color = TextMuted, fontSize = 11.sp)
                                }
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    try { withContext(Dispatchers.IO) { GitHubApi.deleteSecret(selectedRepo!!.fullName, s.name) }
                                        secrets = secrets.filter { it.name != s.name }
                                    } catch (e: Exception) { error = e.message ?: "Error" }
                                }
                            }) { Icon(Icons.Default.Delete, null, tint = NeonRed, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
            if (variables.isNotEmpty()) {
                item { Spacer(Modifier.height(4.dp)); SectionHeader("Variables") }
                items(variables) { (name, value) ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.DataObject, null, tint = Cyan, modifier = Modifier.size(16.dp))
                                Column {
                                    Text(name, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                    Text(value, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRepoPicker) {
        AlertDialog(onDismissRequest = { showRepoPicker = false }, containerColor = Surface1,
            title = { Text("Select Repository", color = TextPrimary) },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(repos) { repo ->
                        Row(Modifier.fillMaxWidth().clip(CardShape).clickable {
                            selectedRepo = repo; showRepoPicker = false; loading = true
                            scope.launch {
                                try {
                                    secrets = withContext(Dispatchers.IO) { GitHubApi.secrets(repo.fullName) }
                                    variables = withContext(Dispatchers.IO) { GitHubApi.variables(repo.fullName) }
                                } catch (e: Exception) { error = e.message ?: "Error" }
                                finally { loading = false }
                            }
                        }.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FolderOpen, null, tint = Cyan, modifier = Modifier.size(16.dp))
                            Text(repo.fullName.substringAfter("/"), color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }, confirmButton = {})
    }

    if (showAddVar) {
        AlertDialog(onDismissRequest = { showAddVar = false }, containerColor = Surface1,
            title = { Text("Add Variable", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = newVarName, onValueChange = { newVarName = it },
                        label = { Text("Name", color = TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple, unfocusedBorderColor = GlassStroke),
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newVarValue, onValueChange = { newVarValue = it },
                        label = { Text("Value", color = TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary, focusedBorderColor = Purple, unfocusedBorderColor = GlassStroke),
                        modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                GradientButton("Add", onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { GitHubApi.createVariable(selectedRepo!!.fullName, newVarName, newVarValue) }
                            variables = variables + (newVarName to newVarValue)
                            showAddVar = false; newVarName = ""; newVarValue = ""
                        } catch (e: Exception) { error = e.message ?: "Failed" }
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showAddVar = false }) { Text("Cancel", color = TextMuted) } }
        )
    }
}
