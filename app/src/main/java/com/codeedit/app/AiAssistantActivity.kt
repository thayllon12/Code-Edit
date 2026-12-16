package com.codeedit.app

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.InputType
import android.util.Base64
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.Executors

class AiAssistantActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var transcript: LinearLayout
    private lateinit var input: EditText
    private lateinit var send: TextView
    private lateinit var providerLabel: TextView
    private var provider = "OpenAI"
    private var model = "gpt-4o-mini"
    private var apiKey = ""
    private val history = JSONArray()
    private var editorContext = ""
    private var editorFile = ""

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        editorContext = intent.getStringExtra("editor_context").orEmpty()
        editorFile = intent.getStringExtra("editor_file").orEmpty()
        window.statusBarColor = Color.rgb(10, 10, 12)
        window.navigationBarColor = Color.rgb(10, 10, 12)
        loadConfig()
        createNotificationChannel()
        buildChat()
        if (intent.getBooleanExtra("settings_only", false)) showSettings()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 701)
        }
    }

    private fun buildChat() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 10, 12))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.rgb(19, 19, 23))
        }
        val title = TextView(this).apply {
            text = "AI ASSISTANT"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = .08f
            setTextColor(Color.WHITE)
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))
        header.addView(actionButton("SETUP") { showSettings() })
        header.addView(actionButton("×") { finish() })

        providerLabel = TextView(this).apply {
            text = "$provider  •  $model"
            textSize = 11f
            setTextColor(Color.rgb(235, 65, 72))
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        val scroll = ScrollView(this)
        transcript = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(16))
        }
        scroll.addView(transcript)
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(20, 20, 24))
        }
        input = EditText(this).apply {
            hint = "Ask Code Edit AI..."
            setHintTextColor(Color.rgb(120, 120, 130))
            setTextColor(Color.WHITE)
            textSize = 14f
            minLines = 1
            maxLines = 4
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.rgb(31, 31, 36))
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = actionButton("SEND") { sendMessage() }
        composer.addView(send)
        root.addView(header)
        root.addView(providerLabel)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(composer)
        setContentView(root)
        addMessage("assistant", "Code Edit AI is ready. The current editor content can be used as context. Open SETUP to configure OpenAI or Anthropic.")
        if (apiKey.isBlank()) showSettings()
    }

    private fun actionButton(label: String, click: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(13), dp(11), dp(13), dp(11))
            setOnClickListener { click() }
        }

    private fun addMessage(role: String, message: String) {
        val bubble = TextView(this).apply {
            text = (if (role == "user") "YOU\n" else "CODE EDIT AI\n") + message
            textSize = 13f
            setTextColor(if (role == "user") Color.WHITE else Color.rgb(230, 230, 235))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(if (role == "user") Color.rgb(105, 20, 26) else Color.rgb(28, 28, 33))
        }
        transcript.addView(bubble, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
    }

    private fun loadConfig() {
        val prefs = getSharedPreferences("code_edit_ai", Context.MODE_PRIVATE)
        provider = prefs.getString("provider", "OpenAI") ?: "OpenAI"
        model = prefs.getString("model", "gpt-4o-mini") ?: "gpt-4o-mini"
        apiKey = runCatching { SecureKeyStore.decrypt(prefs.getString("secret", "") ?: "") }.getOrDefault("")
    }

    private fun showSettings() {
        val dialog = android.app.Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            setBackgroundColor(Color.rgb(22, 22, 27))
        }
        val heading = TextView(this).apply {
            text = "AI PROVIDER SETTINGS"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        val providerRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val openAi = actionButton(if (provider == "OpenAI") "● OPENAI" else "OPENAI") {
            provider = "OpenAI"
            if (model.startsWith("claude")) model = "gpt-4o-mini"
            dialog.dismiss()
            showSettings()
        }
        val anthropic = actionButton(if (provider == "Anthropic") "● CLAUDE" else "CLAUDE") {
            provider = "Anthropic"
            if (!model.startsWith("claude")) model = "claude-3-5-haiku-latest"
            dialog.dismiss()
            showSettings()
        }
        providerRow.addView(openAi, LinearLayout.LayoutParams(0, -2, 1f))
        providerRow.addView(anthropic, LinearLayout.LayoutParams(0, -2, 1f))
        val modelField = EditText(this).apply {
            setText(model)
            hint = "Model ID"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(38, 38, 44))
        }
        val keyField = EditText(this).apply {
            hint = if (apiKey.isBlank()) "Paste API key" else "API key saved • enter to replace"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(38, 38, 44))
        }
        val save = actionButton("SAVE SECURELY") {
            val key = keyField.text.toString().ifBlank { apiKey }
            val chosenModel = modelField.text.toString().trim()
            if (key.isBlank() || chosenModel.isBlank()) {
                Toast.makeText(this, "Enter a model and API key", Toast.LENGTH_SHORT).show()
                return@actionButton
            }
            runCatching {
                val encrypted = SecureKeyStore.encrypt(key)
                getSharedPreferences("code_edit_ai", Context.MODE_PRIVATE).edit()
                    .putString("provider", provider)
                    .putString("model", chosenModel)
                    .putString("secret", encrypted)
                    .apply()
                apiKey = key
                model = chosenModel
                if (::providerLabel.isInitialized) providerLabel.text = "$provider  •  $model"
                Toast.makeText(this, "Settings saved securely", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }.onFailure {
                Toast.makeText(this, "Could not secure API key: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
        panel.addView(heading)
        panel.addView(Space(this), LinearLayout.LayoutParams(1, dp(12)))
        panel.addView(providerRow)
        panel.addView(modelField)
        panel.addView(Space(this), LinearLayout.LayoutParams(1, dp(10)))
        panel.addView(keyField)
        panel.addView(Space(this), LinearLayout.LayoutParams(1, dp(12)))
        panel.addView(save)
        dialog.setContentView(panel)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * .92).toInt(), -2)
    }

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        if (apiKey.isBlank()) { showSettings(); return }
        input.setText("")
        addMessage("user", prompt)
        history.put(JSONObject().put("role", "user").put("content", prompt))
        send.isEnabled = false
        send.text = "..."
        worker.execute {
            val answer = runCatching { requestAssistant() }.getOrElse { "Request failed: ${it.message}" }
            runOnUiThread {
                addMessage("assistant", answer)
                history.put(JSONObject().put("role", "assistant").put("content", answer))
                send.isEnabled = true
                send.text = "SEND"
                notifyFinished()
            }
        }
    }

    private fun requestAssistant(): String {
        val endpoint = if (provider == "OpenAI") "https://api.openai.com/v1/chat/completions" else "https://api.anthropic.com/v1/messages"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 90000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (provider == "OpenAI") setRequestProperty("Authorization", "Bearer $apiKey")
            else {
                setRequestProperty("x-api-key", apiKey)
                setRequestProperty("anthropic-version", "2023-06-01")
            }
        }
        val systemPrompt = if (editorContext.isBlank()) {
            "You are the coding assistant inside Code Edit. Give accurate, practical programming help."
        } else {
            "You are the coding assistant inside Code Edit. The active file is $editorFile. Treat this as editor context, not the whole project.\n\n$editorContext"
        }
        val body = if (provider == "OpenAI") {
            val messages = JSONArray().put(JSONObject().put("role", "system").put("content", systemPrompt))
            for (i in 0 until history.length()) messages.put(history.getJSONObject(i))
            JSONObject().put("model", model).put("messages", messages)
        } else {
            val messages = JSONArray()
            for (i in 0 until history.length()) {
                val item = history.getJSONObject(i)
                val role = item.optString("role")
                if (role == "user" || role == "assistant") {
                    messages.put(JSONObject().put("role", role).put("content", item.getString("content")))
                }
            }
            JSONObject().put("model", model).put("max_tokens", 2048)
                .put("system", systemPrompt).put("messages", messages)
        }
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            .bufferedReader().use { it.readText() }
        if (code !in 200..299) {
            val detail = runCatching { JSONObject(response).optJSONObject("error")?.optString("message") }.getOrNull()
            throw IllegalStateException(detail?.takeIf { !it.isNullOrBlank() } ?: "HTTP $code")
        }
        val json = JSONObject(response)
        return if (provider == "OpenAI") {
            json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } else {
            json.getJSONArray("content").getJSONObject(0).getString("text")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("ai_finished", "AI responses", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notifyFinished() {
        val manager = getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(this, "ai_finished")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Code Edit AI")
            .setContentText("Your AI response is ready.")
            .setAutoCancel(true)
            .build()
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            manager.notify(7001, notification)
        } else if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 701)
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}

private object SecureKeyStore {
    private const val ALIAS = "CodeEditAiKey"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(android.security.keystore.KeyGenParameterSpec.Builder(
            ALIAS,
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String {
        if (encoded.isBlank()) return ""
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
        return String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8)
    }
}
