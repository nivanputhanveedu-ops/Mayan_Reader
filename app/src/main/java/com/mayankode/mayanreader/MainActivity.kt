package com.mayankode.mayanreader

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.text.Editable
import android.text.TextWatcher

class MainActivity : Activity() {
    private val messages = mutableListOf<ChatMessage>()
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var search: EditText
    private val pickerCode = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 24, 18, 12)
            setBackgroundColor(Color.rgb(236, 242, 239))
        }
        val title = TextView(this).apply {
            text = "MAYAN READER"
            textSize = 25f
            setTextColor(Color.rgb(0, 90, 75))
            gravity = Gravity.CENTER
        }
        root.addView(title)
        val button = Button(this).apply {
            text = "Open WhatsApp TXT / ZIP"
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }, pickerCode)
            }
        }
        root.addView(button)
        status = TextView(this).apply { text = "Choose an exported WhatsApp chat (.txt or .zip)."; textSize = 14f }
        root.addView(status)
        search = EditText(this).apply { hint = "Search messages"; setSingleLine(true) }
        root.addView(search)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(4, 8, 4, 8) }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render()
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    @Deprecated("Uses Android document picker result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickerCode || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val filename = android.provider.OpenableColumns.DISPLAY_NAME.let { col ->
                contentResolver.query(uri, arrayOf(col), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            } ?: "chat"
            val imported = contentResolver.openInputStream(uri)?.use { input ->
                if (filename.endsWith(".zip", true)) ChatImporter.readZip(input)
                else {
                    val bytes = input.readBytes()
                    require(bytes.size <= 16 * 1024 * 1024) { "TXT exceeds 16 MB safety limit" }
                    filename to ChatImporter.parse(bytes.toString(Charsets.UTF_8))
                }
            } ?: throw IllegalArgumentException("Cannot open file")
            messages.clear()
            messages.addAll(imported.second)
            status.text = "${imported.first}: ${messages.size} messages"
            render()
        } catch (e: Exception) {
            status.text = "Import failed: ${e.message}"
        }
    }

    private fun render() {
        list.removeAllViews()
        val query = search.text.toString().trim()
        messages.asSequence().filter {
            query.isEmpty() || it.sender.contains(query, true) || it.body.contains(query, true)
        }.take(1500).forEach { msg ->
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 10, 16, 10)
                setBackgroundColor(if (msg.sender.equals("You", true)) Color.rgb(207, 247, 205) else Color.WHITE)
            }
            bubble.addView(TextView(this).apply {
                text = msg.sender + " · " + msg.date
                textSize = 12f
                setTextColor(Color.DKGRAY)
            })
            bubble.addView(TextView(this).apply {
                text = msg.body
                textSize = 16f
                setTextColor(Color.BLACK)
            })
            list.addView(bubble, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 10
            })
        }
    }
}
