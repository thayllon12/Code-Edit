package com.codeedit.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined
import java.util.concurrent.Executors

class RunnerActivity : Activity() {
    private val nativeAvailable: Boolean = runCatching {
        System.loadLibrary("code_edit_core")
        true
    }.getOrDefault(false)

    external fun nativeRunLuau(source: String): String
    private val worker = Executors.newSingleThreadExecutor()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = intent.getStringExtra("source").orEmpty()
        val file = intent.getStringExtra("file").orEmpty()
        val extension = file.substringAfterLast('.', "").lowercase()
        val language = when (extension) {
            "lua", "luau" -> "LUAU"
            "js", "jsx", "mjs" -> "JAVASCRIPT"
            "py" -> "PYTHON"
            else -> "UNSUPPORTED"
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(Color.rgb(10, 10, 12))
        }
        val title = TextView(this).apply {
            text = "$language RUNNER"; textSize = 16f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); setPadding(0, 0, 0, dp(12))
        }
        val output = TextView(this).apply {
            text = if (language == "UNSUPPORTED") "Supported runtimes: Luau, JavaScript and Python." else "Output will appear here."
            textSize = 13f; typeface = Typeface.MONOSPACE; setTextColor(Color.rgb(225, 225, 230))
            setPadding(dp(12), dp(12), dp(12), dp(12)); setBackgroundColor(Color.rgb(24, 24, 29))
        }
        val run = TextView(this).apply {
            text = "RUN $language"; gravity = Gravity.CENTER; textSize = 13f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            setPadding(dp(14), dp(13), dp(14), dp(13)); setBackgroundColor(Color.rgb(218, 24, 32))
            isEnabled = language != "UNSUPPORTED"
            setOnClickListener {
                isEnabled = false; text = "RUNNING..."; output.text = "Executing $language..."
                worker.execute {
                    val result = runCatching {
                        when (language) {
                            "LUAU" -> if (nativeAvailable) nativeRunLuau(source) else "Luau runtime unavailable: native core could not be loaded."
                            "JAVASCRIPT" -> runJavaScript(source)
                            "PYTHON" -> runPython(source)
                            else -> "Unsupported file extension: .$extension"
                        }
                    }.getOrElse { "Runtime error: ${it.message}" }
                    runOnUiThread { output.text = result; isEnabled = true; text = "RUN $language" }
                }
            }
        }
        root.addView(title); root.addView(output, LinearLayout.LayoutParams(-1, 0, 1f)); root.addView(run)
        setContentView(root)
    }

    private fun runJavaScript(source: String): String {
        val logs = StringBuilder()
        val context = Context.enter()
        try {
            context.optimizationLevel = -1
            val scope = context.initSafeStandardObjects()
            val print = object : BaseFunction() {
                override fun call(cx: Context, scope: Scriptable, thisObj: Scriptable, args: Array<out Any>): Any {
                    logs.append(args.joinToString(" ") { Context.toString(it) }).append('\n')
                    return Undefined.instance
                }
            }
            ScriptableObject.putProperty(scope, "print", print)
            ScriptableObject.putProperty(scope, "console", context.newObject(scope).apply {
                put("log", this, print); put("error", this, print); put("warn", this, print)
            })
            val result = context.evaluateString(scope, source, "CodeEdit.js", 1, null)
            val value = if (result == Undefined.instance) "" else Context.toString(result)
            if (value.isNotBlank()) logs.append(value)
            return logs.toString().ifBlank { "JavaScript executed successfully." }
        } finally {
            Context.exit()
        }
    }

    private fun runPython(source: String): String {
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        return Python.getInstance().getModule("code_edit_runner").callAttr("run", source).toString()
    }

    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }
}
