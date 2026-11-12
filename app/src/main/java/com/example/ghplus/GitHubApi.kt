package com.example.ghplus

import android.util.Base64
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

const val CLIENT_ID = "YOUR_OAUTH_CLIENT_ID"

object GitHubApi {
    var token: String? = null
    // Multi-account: list of (login, token) pairs
    val accounts = mutableListOf<Pair<String, String>>()

    private val http = OkHttpClient()
    private val JSON_MT = "application/json".toMediaType()
    private const val API = "https://api.github.com"

    private fun send(method: String, url: String, body: JSONObject? = null, tok: String? = token): String {
        val rb = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        (tok ?: token)?.let { rb.header("Authorization", "Bearer $it") }
        val reqBody = when {
            body != null -> body.toString().toRequestBody(JSON_MT)
            method == "GET" -> null
            else -> "".toRequestBody(JSON_MT)
        }
        http.newCall(rb.method(method, reqBody).build()).execute().use { r ->
            val s = r.body?.string().orEmpty()
            if (!r.isSuccessful) error("${r.code}: $s")
            return s
        }
    }

    private fun obj(m: String, u: String, b: JSONObject? = null) = JSONObject(send(m, u, b))
    private fun arr(u: String) = JSONArray(send("GET", u))

    // ── Auth ──────────────────────────────────────────────────────────────
    fun startDeviceFlow(): JSONObject {
        val req = Request.Builder().url("https://github.com/login/device/code")
            .header("Accept", "application/json")
            .post(FormBody.Builder().add("client_id", CLIENT_ID).add("scope", "repo,workflow,read:org,notifications").build()).build()
        http.newCall(req).execute().use { return JSONObject(it.body!!.string()) }
    }

    fun pollDeviceFlow(deviceCode: String): String? {
        val req = Request.Builder().url("https://github.com/login/oauth/access_token")
            .header("Accept", "application/json")
            .post(FormBody.Builder()
                .add("client_id", CLIENT_ID)
                .add("device_code", deviceCode)
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code").build()).build()
        http.newCall(req).execute().use {
            val j = JSONObject(it.body!!.string())
            return if (j.has("access_token")) j.getString("access_token") else null
        }
    }

    fun loginWithToken(pat: String): String {
        val req = Request.Builder().url("$API/user")
            .header("Authorization", "Bearer $pat")
            .header("Accept", "application/vnd.github+json").build()
        http.newCall(req).execute().use { r ->
            val j = JSONObject(r.body!!.string())
            if (!r.isSuccessful) error("Invalid token")
            return j.getString("login")
        }
    }

    // ── User ─────────────────────────────────────────────────────────────
    data class User(val login: String, val name: String, val bio: String, val avatarUrl: String,
                    val followers: Int, val following: Int, val publicRepos: Int)

    fun currentUser(): User {
        val j = obj("GET", "$API/user")
        return User(
            j.optString("login"), j.optString("name"), j.optString("bio"),
            j.optString("avatar_url"), j.optInt("followers"),
            j.optInt("following"), j.optInt("public_repos")
        )
    }

    // ── Repos ─────────────────────────────────────────────────────────────
    data class Repo(val fullName: String, val description: String, val language: String,
                    val stars: Int, val forks: Int, val isPrivate: Boolean, val defaultBranch: String)

    fun repos(): List<Repo> {
        val a = arr("$API/user/repos?per_page=100&sort=pushed&affiliation=owner,collaborator")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Repo(o.getString("full_name"), o.optString("description"),
                o.optString("language"), o.optInt("stargazers_count"),
                o.optInt("forks_count"), o.optBoolean("private"),
                o.optString("default_branch", "main"))
        }
    }

    fun defaultBranch(repo: String) = obj("GET", "$API/repos/$repo").getString("default_branch")

    // ── Contents ──────────────────────────────────────────────────────────
    data class Entry(val name: String, val path: String, val isDir: Boolean, val size: Int = 0)

    fun list(repo: String, path: String): List<Entry> {
        val url = if (path.isEmpty()) "$API/repos/$repo/contents" else "$API/repos/$repo/contents/$path"
        val a = JSONArray(send("GET", url))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Entry(o.getString("name"), o.getString("path"), o.getString("type") == "dir", o.optInt("size"))
        }.sortedWith(compareByDescending<Entry> { it.isDir }.thenBy { it.name.lowercase() })
    }

    fun fileContent(repo: String, path: String): String {
        val j = obj("GET", "$API/repos/$repo/contents/$path")
        val encoded = j.getString("content").replace("\n", "")
        return String(Base64.decode(encoded, Base64.DEFAULT))
    }

    fun updateFile(repo: String, path: String, content: String, message: String, branch: String) {
        val j = obj("GET", "$API/repos/$repo/contents/$path")
        val sha = j.getString("sha")
        val encoded = Base64.encodeToString(content.toByteArray(), Base64.NO_WRAP)
        obj("PUT", "$API/repos/$repo/contents/$path", JSONObject()
            .put("message", message).put("content", encoded)
            .put("sha", sha).put("branch", branch))
    }

    // ── Upload (Git Data API) ─────────────────────────────────────────────
    fun uploadFiles(repo: String, branch: String, dir: String, files: List<Pair<String, ByteArray>>, message: String) {
        val headSha = obj("GET", "$API/repos/$repo/git/ref/heads/$branch")
            .getJSONObject("object").getString("sha")
        val baseTree = obj("GET", "$API/repos/$repo/git/commits/$headSha")
            .getJSONObject("tree").getString("sha")
        val tree = JSONArray()
        for ((name, bytes) in files) {
            val blob = obj("POST", "$API/repos/$repo/git/blobs", JSONObject()
                .put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
                .put("encoding", "base64"))
            tree.put(JSONObject()
                .put("path", if (dir.isEmpty()) name else "$dir/$name")
                .put("mode", "100644").put("type", "blob")
                .put("sha", blob.getString("sha")))
        }
        val newTree = obj("POST", "$API/repos/$repo/git/trees",
            JSONObject().put("base_tree", baseTree).put("tree", tree))
        val commit = obj("POST", "$API/repos/$repo/git/commits", JSONObject()
            .put("message", message)
            .put("tree", newTree.getString("sha"))
            .put("parents", JSONArray().put(headSha)))
        obj("PATCH", "$API/repos/$repo/git/refs/heads/$branch",
            JSONObject().put("sha", commit.getString("sha")))
    }

    // ── Branches ──────────────────────────────────────────────────────────
    fun branches(repo: String): List<String> {
        val a = arr("$API/repos/$repo/branches?per_page=100")
        return (0 until a.length()).map { a.getJSONObject(it).getString("name") }
    }

    fun createBranch(repo: String, name: String, fromBranch: String) {
        val sha = obj("GET", "$API/repos/$repo/git/ref/heads/$fromBranch")
            .getJSONObject("object").getString("sha")
        obj("POST", "$API/repos/$repo/git/refs",
            JSONObject().put("ref", "refs/heads/$name").put("sha", sha))
    }

    // ── Pull Requests ─────────────────────────────────────────────────────
    data class PR(val number: Int, val title: String, val state: String,
                  val author: String, val body: String, val head: String, val base: String,
                  val createdAt: String, val draft: Boolean)

    fun pullRequests(repo: String, state: String = "open"): List<PR> {
        val a = arr("$API/repos/$repo/pulls?state=$state&per_page=50")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            PR(o.getInt("number"), o.getString("title"), o.getString("state"),
                o.getJSONObject("user").getString("login"),
                o.optString("body"), o.getJSONObject("head").getString("ref"),
                o.getJSONObject("base").getString("ref"),
                o.getString("created_at"), o.optBoolean("draft"))
        }
    }

    fun createPR(repo: String, title: String, body: String, head: String, base: String): PR {
        val o = obj("POST", "$API/repos/$repo/pulls", JSONObject()
            .put("title", title).put("body", body)
            .put("head", head).put("base", base))
        return PR(o.getInt("number"), o.getString("title"), o.getString("state"),
            o.getJSONObject("user").getString("login"), o.optString("body"),
            o.getJSONObject("head").getString("ref"),
            o.getJSONObject("base").getString("ref"),
            o.getString("created_at"), o.optBoolean("draft"))
    }

    fun mergePR(repo: String, number: Int) {
        obj("PUT", "$API/repos/$repo/pulls/$number/merge",
            JSONObject().put("merge_method", "merge"))
    }

    fun closePR(repo: String, number: Int) {
        obj("PATCH", "$API/repos/$repo/pulls/$number",
            JSONObject().put("state", "closed"))
    }

    // ── Actions ───────────────────────────────────────────────────────────
    data class Workflow(val id: Long, val name: String, val path: String, val state: String)
    data class WorkflowRun(val id: Long, val name: String, val status: String,
                           val conclusion: String?, val branch: String,
                           val createdAt: String, val headCommit: String)

    fun workflows(repo: String): List<Workflow> {
        val a = obj("GET", "$API/repos/$repo/actions/workflows").getJSONArray("workflows")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Workflow(o.getLong("id"), o.getString("name"), o.getString("path"), o.getString("state"))
        }
    }

    fun workflowRuns(repo: String, workflowId: Long? = null): List<WorkflowRun> {
        val url = if (workflowId != null)
            "$API/repos/$repo/actions/workflows/$workflowId/runs?per_page=20"
        else "$API/repos/$repo/actions/runs?per_page=20"
        val a = obj("GET", url).getJSONArray("workflow_runs")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            WorkflowRun(o.getLong("id"), o.getString("name"),
                o.getString("status"), o.optString("conclusion").ifEmpty { null },
                o.getString("head_branch"), o.getString("created_at"),
                o.optJSONObject("head_commit")?.optString("message") ?: "")
        }
    }

    fun triggerWorkflow(repo: String, workflowId: Long, branch: String) {
        obj("POST", "$API/repos/$repo/actions/workflows/$workflowId/dispatches",
            JSONObject().put("ref", branch))
    }

    fun workflowRunLogs(repo: String, runId: Long): String {
        val jobs = obj("GET", "$API/repos/$repo/actions/runs/$runId/jobs")
        val sb = StringBuilder()
        val jobsArr = jobs.getJSONArray("jobs")
        for (i in 0 until jobsArr.length()) {
            val job = jobsArr.getJSONObject(i)
            sb.appendLine("── ${job.getString("name")} [${job.getString("status")}] ──")
            val steps = job.getJSONArray("steps")
            for (s in 0 until steps.length()) {
                val step = steps.getJSONObject(s)
                sb.appendLine("  ${step.getInt("number")}. ${step.getString("name")} → ${step.getString("status")}")
            }
        }
        return sb.toString()
    }

    fun cancelRun(repo: String, runId: Long) {
        send("POST", "$API/repos/$repo/actions/runs/$runId/cancel")
    }

    fun rerunWorkflow(repo: String, runId: Long) {
        send("POST", "$API/repos/$repo/actions/runs/$runId/rerun")
    }

    // ── Releases ──────────────────────────────────────────────────────────
    data class Release(val id: Long, val tagName: String, val name: String,
                       val body: String, val draft: Boolean, val prerelease: Boolean,
                       val createdAt: String, val assets: List<String>)

    fun releases(repo: String): List<Release> {
        val a = arr("$API/repos/$repo/releases?per_page=20")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            val assets = o.getJSONArray("assets")
            Release(o.getLong("id"), o.getString("tag_name"), o.optString("name"),
                o.optString("body"), o.optBoolean("draft"), o.optBoolean("prerelease"),
                o.getString("created_at"),
                (0 until assets.length()).map { i -> assets.getJSONObject(i).getString("name") })
        }
    }

    fun createRelease(repo: String, tag: String, name: String, body: String,
                      draft: Boolean = false, prerelease: Boolean = false): Release {
        val o = obj("POST", "$API/repos/$repo/releases", JSONObject()
            .put("tag_name", tag).put("name", name).put("body", body)
            .put("draft", draft).put("prerelease", prerelease))
        return Release(o.getLong("id"), o.getString("tag_name"), o.optString("name"),
            o.optString("body"), o.optBoolean("draft"), o.optBoolean("prerelease"),
            o.getString("created_at"), emptyList())
    }

    fun deleteRelease(repo: String, releaseId: Long) {
        send("DELETE", "$API/repos/$repo/releases/$releaseId")
    }

    // ── Notifications ─────────────────────────────────────────────────────
    data class Notification(val id: String, val title: String, val type: String,
                            val repoName: String, val unread: Boolean, val updatedAt: String)

    fun notifications(): List<Notification> {
        val a = arr("$API/notifications?per_page=50")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Notification(o.getString("id"),
                o.getJSONObject("subject").getString("title"),
                o.getJSONObject("subject").getString("type"),
                o.getJSONObject("repository").getString("full_name"),
                o.getBoolean("unread"), o.getString("updated_at"))
        }
    }

    fun markNotificationRead(id: String) {
        send("PATCH", "$API/notifications/threads/$id")
    }

    fun markAllRead() {
        send("PUT", "$API/notifications")
    }

    // ── Insights ──────────────────────────────────────────────────────────
    data class TrafficViews(val count: Int, val uniques: Int, val daily: List<Pair<String, Int>>)

    fun trafficViews(repo: String): TrafficViews {
        val j = obj("GET", "$API/repos/$repo/traffic/views")
        val views = j.getJSONArray("views")
        val daily = (0 until views.length()).map {
            val o = views.getJSONObject(it)
            o.getString("timestamp").take(10) to o.getInt("count")
        }
        return TrafficViews(j.getInt("count"), j.getInt("uniques"), daily)
    }

    fun trafficClones(repo: String): TrafficViews {
        val j = obj("GET", "$API/repos/$repo/traffic/clones")
        val clones = j.getJSONArray("clones")
        val daily = (0 until clones.length()).map {
            val o = clones.getJSONObject(it)
            o.getString("timestamp").take(10) to o.getInt("count")
        }
        return TrafficViews(j.getInt("count"), j.getInt("uniques"), daily)
    }

    fun topReferrers(repo: String): List<Pair<String, Int>> {
        val a = arr("$API/repos/$repo/traffic/popular/referrers")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            o.getString("referrer") to o.getInt("count")
        }
    }

    // ── Secrets ───────────────────────────────────────────────────────────
    data class Secret(val name: String, val updatedAt: String)

    fun secrets(repo: String): List<Secret> {
        val a = obj("GET", "$API/repos/$repo/actions/secrets").getJSONArray("secrets")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Secret(o.getString("name"), o.getString("updated_at"))
        }
    }

    fun variables(repo: String): List<Pair<String, String>> {
        val a = obj("GET", "$API/repos/$repo/actions/variables").getJSONArray("variables")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            o.getString("name") to o.getString("value")
        }
    }

    fun createVariable(repo: String, name: String, value: String) {
        obj("POST", "$API/repos/$repo/actions/variables",
            JSONObject().put("name", name).put("value", value))
    }

    fun deleteSecret(repo: String, name: String) {
        send("DELETE", "$API/repos/$repo/actions/secrets/$name")
    }

    // ── Search ────────────────────────────────────────────────────────────
    data class SearchResult(val path: String, val repo: String, val snippet: String)

    fun searchCode(query: String, repo: String? = null): List<SearchResult> {
        val q = if (repo != null) "$query repo:$repo" else query
        val j = obj("GET", "$API/search/code?q=${q.replace(" ", "+")}&per_page=30")
        val items = j.getJSONArray("items")
        return (0 until items.length()).map {
            val o = items.getJSONObject(it)
            SearchResult(o.getString("path"),
                o.getJSONObject("repository").getString("full_name"),
                o.optString("text_matches", ""))
        }
    }

    fun searchRepos(query: String): List<Repo> {
        val j = obj("GET", "$API/search/repositories?q=${query.replace(" ", "+")}&per_page=20&sort=stars")
        val items = j.getJSONArray("items")
        return (0 until items.length()).map {
            val o = items.getJSONObject(it)
            Repo(o.getString("full_name"), o.optString("description"),
                o.optString("language"), o.optInt("stargazers_count"),
                o.optInt("forks_count"), o.optBoolean("private"),
                o.optString("default_branch", "main"))
        }
    }
}
