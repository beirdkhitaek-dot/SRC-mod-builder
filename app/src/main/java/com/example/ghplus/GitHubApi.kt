package com.example.ghplus

import android.util.Base64
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

// Register an OAuth App at github.com/settings/developers and enable "Device Flow".
const val CLIENT_ID = "Ov23li00LbkTI3vjQNs6"

object GitHubApi {
    var token: String? = null
    private val http = OkHttpClient()
    private val JSON_MT = "application/json".toMediaType()

    private fun send(method: String, url: String, body: JSONObject? = null): String {
        val rb = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
        token?.let { rb.header("Authorization", "Bearer $it") }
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
    private const val API = "https://api.github.com"

    // ---- Device flow login ----
    fun startDeviceFlow(): JSONObject {
        val req = Request.Builder().url("https://github.com/login/device/code")
            .header("Accept", "application/json")
            .post(FormBody.Builder().add("client_id", CLIENT_ID).add("scope", "repo").build()).build()
        http.newCall(req).execute().use { return JSONObject(it.body!!.string()) }
    }
    /** Returns token or null if still pending. */
    fun pollDeviceFlow(deviceCode: String): String? {
        val req = Request.Builder().url("https://github.com/login/oauth/access_token")
            .header("Accept", "application/json")
            .post(FormBody.Builder().add("client_id", CLIENT_ID).add("device_code", deviceCode)
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code").build()).build()
        http.newCall(req).execute().use {
            val j = JSONObject(it.body!!.string())
            return if (j.has("access_token")) j.getString("access_token") else null
        }
    }

    // ---- Browsing ----
    fun repos(): List<String> {
        val a = JSONArray(send("GET", "$API/user/repos?per_page=100&sort=pushed"))
        return (0 until a.length()).map { a.getJSONObject(it).getString("full_name") }
    }
    data class Entry(val name: String, val path: String, val isDir: Boolean)
    fun list(repo: String, path: String): List<Entry> {
        val a = JSONArray(send("GET", "$API/repos/$repo/contents/$path"))
        return (0 until a.length()).map { val o = a.getJSONObject(it)
            Entry(o.getString("name"), o.getString("path"), o.getString("type") == "dir") }
            .sortedWith(compareByDescending<Entry> { it.isDir }.thenBy { it.name.lowercase() })
    }
    fun defaultBranch(repo: String) = obj("GET", "$API/repos/$repo").getString("default_branch")

    // ---- Multi-file upload in ONE commit (Git Data API) ----
    fun uploadFiles(repo: String, branch: String, dir: String, files: List<Pair<String, ByteArray>>, message: String) {
        val headSha = obj("GET", "$API/repos/$repo/git/ref/heads/$branch").getJSONObject("object").getString("sha")
        val baseTree = obj("GET", "$API/repos/$repo/git/commits/$headSha").getJSONObject("tree").getString("sha")
        val tree = JSONArray()
        for ((name, bytes) in files) {
            val blob = obj("POST", "$API/repos/$repo/git/blobs", JSONObject()
                .put("content", Base64.encodeToString(bytes, Base64.NO_WRAP)).put("encoding", "base64"))
            tree.put(JSONObject().put("path", if (dir.isEmpty()) name else "$dir/$name")
                .put("mode", "100644").put("type", "blob").put("sha", blob.getString("sha")))
        }
        val newTree = obj("POST", "$API/repos/$repo/git/trees", JSONObject().put("base_tree", baseTree).put("tree", tree))
        val commit = obj("POST", "$API/repos/$repo/git/commits", JSONObject().put("message", message)
            .put("tree", newTree.getString("sha")).put("parents", JSONArray().put(headSha)))
        obj("PATCH", "$API/repos/$repo/git/refs/heads/$branch", JSONObject().put("sha", commit.getString("sha")))
    }
}
