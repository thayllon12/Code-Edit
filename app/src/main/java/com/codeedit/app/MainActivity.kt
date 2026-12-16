package com.codeedit.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.Spannable
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.InputType

private data class EditorDocument(var name: String, var content: String)

private class CodeSyntaxSpan(color: Int) : ForegroundColorSpan(color)

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var lineNumbers: TextView
    private lateinit var fileLabel: TextView
    private lateinit var tabsRow: LinearLayout
    private val documents = mutableListOf(EditorDocument("untitled.lua", "local function greet(name)\n    print(\"Hello, \" .. name)\nend\n\ngreet(\"Code Edit\")\n"))
    private var activeDocument = 0
    private var applyingHighlight = false

    external fun nativeVersion(): String
    external fun nativeNormalizeIndent(text: String): String
    external fun nativeCountLines(text: String): Int

    companion object {
        init { System.loadLibrary("code_edit_core") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 10, 12)
        window.navigationBarColor = Color.rgb(10, 10, 12)
        buildInterface()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 10, 12))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(7), dp(10), dp(7))
            setBackgroundColor(Color.rgb(17, 17, 20))
        }
        val brand = TextView(this).apply {
            text = "CODE EDIT"
            textSize = 16f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            letterSpacing = 0.1f
        }
        top.addView(brand, LinearLayout.LayoutParams(0, dp(44), 1f))
        top.addView(toolButton("＋") { addDocument() })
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
            popup.menu.add("Run Luau").setOnMenuItemClickListener {
                runLuau()
                true
            }
            popup.menu.add("AI settings").setOnMenuItemClickListener {
                openAssistant(true)
                true
            }
            popup.menu.add("About Code Edit").setOnMenuItemClickListener {
                Toast.makeText(this, "Code Edit • Rust core ${nativeVersion()}", Toast.LENGTH_SHORT).show()
                true
            }
            popup.show()
        })

        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.rgb(20, 20, 24))
        }
        tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(7), dp(5), dp(7), dp(5))
        }
        tabScroll.addView(tabsRow)

        val fileBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), 0, dp(15), 0)
            setBackgroundColor(Color.rgb(24, 24, 28))
        }
        fileLabel = TextView(this).apply {
            text = documents[0].name
            textSize = 12f
            setTextColor(Color.rgb(220, 220, 225))
            setPadding(0, dp(10), 0, dp(10))
        }
        fileBar.addView(fileLabel)

        val editorArea = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(10, 10, 12))
        }
        lineNumbers = TextView(this).apply {
            text = "1"
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(105, 105, 114))
            gravity = Gravity.TOP or Gravity.END
            setPadding(dp(10), dp(16), dp(10), dp(16))
            setBackgroundColor(Color.rgb(14, 14, 17))
        }
        editorArea.addView(lineNumbers, LinearLayout.LayoutParams(dp(44), -1))

        editor = EditText(this).apply {
            setText(documents[0].content)
            setTextColor(Color.rgb(238, 238, 242))
            setHintTextColor(Color.rgb(110, 110, 120))
            textSize = 14f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(12), dp(16), dp(16), dp(16))
            setBackgroundColor(Color.TRANSPARENT)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = false
            setHorizontallyScrolling(true)
        }
        editor.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!applyingHighlight && documents.isNotEmpty()) documents[activeDocument].content = s?.toString().orEmpty()
                updateLineNumbers()
            }
            override fun afterTextChanged(s: Editable?) {
                if (!applyingHighlight) highlightSyntax()
            }
        })
        editorArea.addView(editor, LinearLayout.LayoutParams(0, -1, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setBackgroundColor(Color.rgb(18, 18, 22))
        }
        val status = TextView(this).apply {
            text = "RUST CORE  •  READY"
            textSize = 10f
            letterSpacing = 0.05f
            setTextColor(Color.rgb(150, 150, 158))
        }
        bottom.addView(status, LinearLayout.LayoutParams(0, dp(42), 1f))
        bottom.addView(bottomButton("RUN") { runLuau() })
        bottom.addView(bottomButton("AI ASSISTANT") { openAssistant(false) })

        root.addView(top)
        root.addView(tabScroll)
        root.addView(fileBar)
        root.addView(editorArea, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(bottom)
        setContentView(root)
        refreshTabs()
        updateLineNumbers()
        highlightSyntax()
    }

    private fun toolButton(label: String, action: (View) -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(245, 65, 72))
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { action(it) }
        }

    private fun bottomButton(label: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(11), dp(12), dp(11), dp(12))
            setBackgroundColor(Color.rgb(205, 22, 31))
            setOnClickListener { action() }
        }

    private fun addDocument() {
        documents[activeDocument].content = editor.text.toString()
        documents.add(EditorDocument("untitled-${documents.size + 1}.lua", ""))
        switchDocument(documents.lastIndex)
    }

    private fun switchDocument(index: Int) {
        if (index !in documents.indices || index == activeDocument) return
        documents[activeDocument].content = editor.text.toString()
        activeDocument = index
        fileLabel.text = documents[index].name
        editor.setText(documents[index].content)
        refreshTabs()
        updateLineNumbers()
        highlightSyntax()
    }

    private fun refreshTabs() {
        if (!::tabsRow.isInitialized) return
        tabsRow.removeAllViews()
        documents.forEachIndexed { index, document ->
            val tab = TextView(this).apply {
                text = (if (index == activeDocument) "● " else "") + document.name
                textSize = 11f
                typeface = if (index == activeDocument) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (index == activeDocument) Color.WHITE else Color.rgb(145, 145, 155))
                setPadding(dp(12), dp(9), dp(12), dp(9))
                setBackgroundColor(if (index == activeDocument) Color.rgb(105, 18, 24) else Color.rgb(29, 29, 34))
                setOnClickListener { switchDocument(index) }
            }
            tabsRow.addView(tab, LinearLayout.LayoutParams(-2, dp(34)).apply { rightMargin = dp(5) })
        }
    }

    private fun highlightSyntax() {
        if (!::editor.isInitialized) return
        val editable = editor.text as? Editable ?: return
        applyingHighlight = true
        editable.getSpans(0, editable.length, CodeSyntaxSpan::class.java).forEach { editable.removeSpan(it) }
        val source = editable.toString()
        val extension = documents[activeDocument].name.substringAfterLast('.', "").lowercase()
        val keywordSet = when (extension) {
            "lua", "luau" -> "and break do else elseif end false for function if in local nil not or repeat return then true until while"
            "rs" -> "as async await break const continue crate dyn else enum extern false fn for if impl in let loop match mod move mut pub ref return self Self static struct super trait true type unsafe use where while"
            "py" -> "and as assert async await break class continue def del elif else except False finally for from global if import in is lambda None nonlocal not or pass raise return True try while with yield"
            "js", "ts", "jsx", "tsx" -> "async await break case catch class const continue debugger default delete do else export extends false finally for function if import in instanceof let new null return static super switch this throw true try typeof var void while yield"
            "json" -> "true false null"
            else -> "if else for while return class function const let var true false null"
        }
        fun paint(pattern: Regex, color: Int) {
            pattern.findAll(source).forEach { match ->
                editable.setSpan(CodeSyntaxSpan(color), match.range.first, match.range.last + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        paint(Regex("\\b(?:$keywordSet)\\b"), Color.rgb(255, 92, 102))
        paint(Regex("\\b\\d+(?:\\.\\d+)?\\b"), Color.rgb(215, 165, 255))
        paint(Regex("""("(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*')"""), Color.rgb(120, 205, 145))
        val commentPattern = when (extension) {
            "lua", "luau", "rs" -> Regex("--.*")
            "py", "sh", "yaml", "yml" -> Regex("#.*")
            else -> Regex("//.*")
        }
        paint(commentPattern, Color.rgb(112, 120, 132))
        applyingHighlight = false
    }

    private fun updateLineNumbers() {
        if (!::editor.isInitialized || !::lineNumbers.isInitialized) return
        val count = nativeCountLines(editor.text.toString()).coerceAtLeast(1)
        lineNumbers.text = (1..count).joinToString("\n")
    }

    private fun openAssistant(settingsOnly: Boolean) {
        val selectionStart = minOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        val selectionEnd = maxOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(selectionStart)
        val selected = editor.text.subSequence(selectionStart, selectionEnd).toString()
        val context = if (selected.isNotBlank()) selected else editor.text.toString()
        startActivity(Intent(this, AiAssistantActivity::class.java)
            .putExtra("settings_only", settingsOnly)
            .putExtra("editor_context", context)
            .putExtra("editor_file", documents[activeDocument].name))
    }

    private fun runLuau() {
        val extension = documents[activeDocument].name.substringAfterLast('.', "").lowercase()
        if (extension != "lua" && extension != "luau") {
            Toast.makeText(this, "The embedded runtime currently supports Luau files only.", Toast.LENGTH_LONG).show()
            return
        }
        startActivity(Intent(this, RunnerActivity::class.java)
            .putExtra("source", editor.text.toString())
            .putExtra("file", documents[activeDocument].name))
    }

    private fun openDocument() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, 40)
    }

    private fun saveDocument() {
        documents[activeDocument].content = editor.text.toString()
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_TITLE, documents[activeDocument].name)
        }
        startActivityForResult(intent, 41)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            40 -> {
                val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
                documents.add(EditorDocument(name, content))
                switchDocument(documents.lastIndex)
            }
            41 -> {
                contentResolver.openOutputStream(uri)?.use { it.write(editor.text.toString().toByteArray(Charsets.UTF_8)) }
                Toast.makeText(this, "File saved", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
