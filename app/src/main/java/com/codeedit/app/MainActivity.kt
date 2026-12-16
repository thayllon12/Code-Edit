package com.codeedit.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var lineNumbers: TextView
    private lateinit var fileLabel: TextView
    private var currentFile = "untitled.txt"

    external fun nativeVersion(): String
    external fun nativeNormalizeIndent(text: String): String
    external fun nativeCountLines(text: String): Int

    companion object {
        init { System.loadLibrary("code_edit_core") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 14, 18)
        window.navigationBarColor = Color.rgb(12, 14, 18)
        buildInterface()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 17, 22))
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.rgb(20, 23, 30))
        }

        val brand = TextView(this).apply {
            text = "CODE EDIT"
            textSize = 16f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.08f
        }
        top.addView(brand, LinearLayout.LayoutParams(0, dp(42), 1f))
        top.addView(toolButton("Open") { openDocument() })
        top.addView(toolButton("Save") { saveDocument() })
        top.addView(toolButton("⋮") { anchor ->
            val popup = PopupMenu(this, anchor)
            popup.menu.add("Normalize whitespace").setOnMenuItemClickListener {
                editor.setText(nativeNormalizeIndent(editor.text.toString()))
                true
            }
            popup.menu.add("Select all").setOnMenuItemClickListener {
                editor.selectAll()
                true
            }
            popup.menu.add("About Code Edit").setOnMenuItemClickListener {
                Toast.makeText(this, "Code Edit • Rust core ${nativeVersion()}", Toast.LENGTH_LONG).show()
                true
            }
            popup.show()
        })

        val fileBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)
            setBackgroundColor(Color.rgb(25, 28, 36))
        }
        fileLabel = TextView(this).apply {
            text = currentFile
            textSize = 13f
            setTextColor(Color.rgb(190, 198, 213))
            setPadding(0, dp(12), 0, dp(12))
        }
        fileBar.addView(fileLabel)

        val editorArea = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(15, 17, 22))
        }

        lineNumbers = TextView(this).apply {
            text = "1"
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(91, 101, 119))
            gravity = Gravity.TOP or Gravity.END
            setPadding(dp(12), dp(16), dp(12), dp(16))
            setBackgroundColor(Color.rgb(18, 20, 26))
        }
        editorArea.addView(lineNumbers, LinearLayout.LayoutParams(dp(48), -1))

        editor = EditText(this).apply {
            setText("fn main() {\n    println!(\"Hello, Code Edit!\");\n}\n")
            setTextColor(Color.rgb(224, 230, 240))
            setHintTextColor(Color.rgb(100, 110, 126))
            textSize = 14f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(12), dp(16), dp(16), dp(16))
            setBackgroundColor(Color.TRANSPARENT)
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = false
            setHorizontallyScrolling(true)
        }
        editor.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateLineNumbers()
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        editorArea.addView(editor, LinearLayout.LayoutParams(0, -1, 1f))

        val bottom = TextView(this).apply {
            text = "Rust core  •  Ready"
            textSize = 11f
            setTextColor(Color.rgb(125, 137, 157))
            setPadding(dp(16), dp(9), dp(16), dp(9))
            setBackgroundColor(Color.rgb(20, 23, 30))
        }

        root.addView(top)
        root.addView(fileBar)
        root.addView(editorArea, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(bottom)
        setContentView(root)
        updateLineNumbers()
    }

    private fun toolButton(label: String, action: (View) -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.rgb(110, 170, 255))
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(8), dp(9), dp(8))
            setOnClickListener { action(it) }
        }
    }

    private fun updateLineNumbers() {
        if (!::editor.isInitialized || !::lineNumbers.isInitialized) return
        val count = nativeCountLines(editor.text.toString()).coerceAtLeast(1)
        lineNumbers.text = (1..count).joinToString("\n")
    }

    private fun openDocument() {
        val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, 40)
    }

    private fun saveDocument() {
        val intent = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(android.content.Intent.EXTRA_TITLE, currentFile)
        }
        startActivityForResult(intent, 41)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            40 -> {
                val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return
                editor.setText(content)
                currentFile = uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
                fileLabel.text = currentFile
            }
            41 -> {
                contentResolver.openOutputStream(uri)?.use {
                    it.write(editor.text.toString().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this, "File saved", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
