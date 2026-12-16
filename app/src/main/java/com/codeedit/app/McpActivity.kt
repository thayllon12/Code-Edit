package com.codeedit.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class McpActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private var server: Process? = null
    private var tunnel: Process? = null
    private var token = ""
    private var publicUrl = ""
    private lateinit var status: TextView
    private lateinit var endpoint: TextView
    private lateinit var tokenView: TextView
    private lateinit var logView: TextView
    private lateinit var startButton: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10,10,12)
        window.navigationBarColor = Color.rgb(10,10,12)
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16),dp(12),dp(16),dp(12)); setBackgroundColor(Color.rgb(10,10,12)) }
        val title = TextView(this).apply { text = "MCP SERVER"; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE) }
        status = label("Status: stopped")
        endpoint = label("Public URL: not generated")
        tokenView = label("Access token: hidden")
        logView = label("Logs will appear here.")
        val scroll = ScrollView(this).apply { addView(logView) }
        startButton = button("START MCP + PUBLIC URL") { startMcp() }
        val copyUrl = button("COPY MCP URL") { copy(publicUrl + "/mcp", "MCP URL") }
        val copyToken = button("COPY ACCESS TOKEN") { copy(token, "MCP token") }
        val test = button("TEST PUBLIC CONNECTION") { testConnection() }
        val stop = button("STOP SERVER") { stopMcp() }
        root.addView(title); root.addView(status); root.addView(endpoint); root.addView(tokenView)
        root.addView(startButton); root.addView(copyUrl); root.addView(copyToken); root.addView(test)
        root.addView(stop); root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
    }

    private fun label(text: String) = TextView(this).apply {
        this.text=text; textSize=12f; setTextColor(Color.rgb(210,210,218)); setPadding(0,dp(10),0,dp(10))
    }
    private fun button(text: String, action: () -> Unit) = TextView(this).apply {
        this.text=text; textSize=11f; typeface=Typeface.DEFAULT_BOLD; gravity=Gravity.CENTER
        setTextColor(Color.WHITE); setPadding(dp(12),dp(13),dp(12),dp(13))
        setBackgroundColor(Color.rgb(190,20,30)); setOnClickListener { action() }
    }
    private fun log(line: String) {
        runOnUiThread { logView.append(line + "\n") }
    }
    private fun copy(value: String, what: String) {
        if (value.isBlank()) { Toast.makeText(this, "$what is not available yet", Toast.LENGTH_SHORT).show(); return }
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(what,value))
        Toast.makeText(this, "$what copied", Toast.LENGTH_SHORT).show()
    }

    private fun startMcp() {
        if (server != null) return
        startButton.isEnabled = false
        status.text = "Status: starting local MCP server..."
        worker.execute {
            try {
                val nativeDir = applicationInfo.nativeLibraryDir
                val serverFile = File(nativeDir, "libcode_edit_mcp.so")
                val tunnelFile = File(nativeDir, "libcloudflared.so")
                check(serverFile.exists()) { "MCP server binary is missing from this APK." }
                check(tunnelFile.exists()) { "Cloudflared binary is missing from this APK." }
                val workspace = File(filesDir, "mcp-workspace").apply { mkdirs() }
                serverFile.setExecutable(true, true)
                tunnelFile.setExecutable(true, true)
                val process = ProcessBuilder(serverFile.absolutePath).directory(filesDir).redirectErrorStream(true).apply {
                    environment()["CODE_EDIT_WORKSPACE"] = workspace.absolutePath
                }.start()
                server = process
                val ready = java.util.concurrent.CountDownLatch(1)
                Thread {
                    process.inputStream.bufferedReader().forEachLine { line ->
                        if (line.startsWith("CODE_EDIT_MCP_TOKEN=")) {
                            token = line.substringAfter('=').trim()
                            log("CODE_EDIT_MCP_TOKEN=[hidden]")
                            ready.countDown()
                            runOnUiThread { tokenView.text = "Access token: generated (hidden)"; status.text = "Status: local MCP online" }
                        } else {
                            log(line)
                        }
                    }
                }.start()
                check(ready.await(15, java.util.concurrent.TimeUnit.SECONDS)) { "MCP server did not provide its access token." }
                val tunnelProcess = ProcessBuilder(tunnelFile.absolutePath, "tunnel", "--no-autoupdate", "--url", "http://127.0.0.1:8787", "--protocol", "http2")
                    .directory(filesDir).redirectErrorStream(true).start()
                tunnel = tunnelProcess
                Thread {
                    tunnelProcess.inputStream.bufferedReader().forEachLine { line ->
                        log(line)
                        val match = Regex("https://[a-z0-9-]+\\.trycloudflare\\.com").find(line)
                        if (match != null) {
                            publicUrl = match.value
                            runOnUiThread {
                                endpoint.text = "Public URL: $publicUrl/mcp"
                                status.text = "Status: public tunnel connected"
                                startButton.text = "MCP RUNNING"
                                startButton.isEnabled = true
                            }
                            worker.execute { verifyPublicEndpoint() }
                        }
                    }
                }.start()
                runOnUiThread { status.text = "Status: waiting for Cloudflare URL..." }
            } catch (error: Throwable) {
                log("ERROR: ${error.message}")
                runOnUiThread { status.text = "Status: failed"; startButton.isEnabled = true }
                runOnUiThread { stopMcp() }
            }
        }
    }

    private fun verifyPublicEndpoint() {
        try {
            val result = requestMcp(publicUrl)
            check(result.optJSONObject("result")?.optJSONObject("serverInfo")?.optString("name") == "code-edit-mcp") {
                "Unexpected MCP initialize response."
            }
            runOnUiThread { status.text = "Status: public MCP connection verified" }
            log("PUBLIC MCP TEST: PASS")
        } catch (error: Throwable) {
            log("PUBLIC MCP TEST: FAIL — ${error.message}")
            runOnUiThread { status.text = "Status: tunnel online, connection test failed" }
        }
    }

    private fun testConnection() {
        if (publicUrl.isBlank() || token.isBlank()) { Toast.makeText(this, "Start the MCP server first", Toast.LENGTH_SHORT).show(); return }
        worker.execute { verifyPublicEndpoint() }
    }

    private fun requestMcp(base: String): JSONObject {
        val connection = (URL(base.trimEnd('/') + "/mcp").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 20000; doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
        }
        val payload = JSONObject().put("jsonrpc","2.0").put("id",1).put("method","initialize")
            .put("params",JSONObject().put("protocolVersion","2025-03-26")
                .put("capabilities",JSONObject()).put("clientInfo",JSONObject().put("name","Code Edit self-test").put("version","1.0")))
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
        check(code in 200..299) { "HTTP $code: $body" }
        return JSONObject(body)
    }

    private fun stopMcp() {
        tunnel?.destroy(); tunnel = null
        server?.destroy(); server = null
        publicUrl = ""; token = ""
        if (::endpoint.isInitialized) endpoint.text = "Public URL: not generated"
        if (::tokenView.isInitialized) tokenView.text = "Access token: hidden"
        if (::status.isInitialized) status.text = "Status: stopped"
        if (::startButton.isInitialized) { startButton.text = "START MCP + PUBLIC URL"; startButton.isEnabled = true }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
