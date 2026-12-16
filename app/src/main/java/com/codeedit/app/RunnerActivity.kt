package com.codeedit.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import java.util.concurrent.Executors

class RunnerActivity : Activity() {
    external fun nativeRunLuau(source: String): String
    private val worker = Executors.newSingleThreadExecutor()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = intent.getStringExtra("source").orEmpty()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(Color.rgb(10, 10, 12))
        }
        val title = TextView(this).apply {
            text = "LUAU RUNNER"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(12))
        }
        val output = TextView(this).apply {
            text = "Output will appear here."
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(225, 225, 230))
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(24, 24, 29))
        }
        val run = TextView(this).apply {
            text = "RUN LUAU"
            gravity = Gravity.CENTER
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setBackgroundColor(Color.rgb(218, 24, 32))
            setOnClickListener {
                isEnabled = false
                text = "RUNNING..."
                output.text = "Executing Luau..."
                worker.execute {
                    val result = nativeRunLuau(source)
                    runOnUiThread {
                        output.text = result
                        isEnabled = true
                        text = "RUN LUAU"
                    }
                }
            }
        }
        root.addView(title)
        root.addView(output, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(run)
        setContentView(root)
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}