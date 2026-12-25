package com.mayankode.mayanreader

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Html
import org.json.JSONObject
import org.json.JSONArray
import java.util.zip.ZipInputStream
import android.media.MediaPlayer
import androidx.core.content.FileProvider
import java.io.File
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import android.content.Context
import android.view.inputmethod.InputMethodManager

class MainActivity : Activity() {
    private data class Theme(val name: String, val bg: Int, val card: Int, val accent: Int, val ink: Int)
    private val themes = listOf(
        Theme("WhatsApp Classic", 0xFFE9F1EC.toInt(), Color.WHITE, 0xFF087E69.toInt(), 0xFF172A26.toInt()),
        Theme("Red & Black", 0xFF131014.toInt(), 0xFF292027.toInt(), 0xFFE94C62.toInt(), Color.WHITE),
        Theme("Midnight Blue", 0xFF101B32.toInt(), 0xFF213354.toInt(), 0xFF6FA9FF.toInt(), Color.WHITE),
        Theme("Royal Purple", 0xFF1C1530.toInt(), 0xFF322447.toInt(), 0xFFC7A0FF.toInt(), Color.WHITE),
        Theme("Emerald Dark", 0xFF0E2722.toInt(), 0xFF1A3D34.toInt(), 0xFF75D9AC.toInt(), Color.WHITE),
        Theme("AMOLED Black & Gold", Color.BLACK, 0xFF202020.toInt(), 0xFFE7C46D.toInt(), Color.WHITE),
        Theme("Ocean Teal", 0xFF102C36.toInt(), 0xFF214653.toInt(), 0xFF6CE0D1.toInt(), Color.WHITE),
        Theme("Sunset Orange", 0xFFFFE9DC.toInt(), Color.WHITE, 0xFFB94E25.toInt(), 0xFF42251A.toInt()),
        Theme("Rose Pink", 0xFFFFE8F1.toInt(), Color.WHITE, 0xFFB72F6E.toInt(), 0xFF482039.toInt()),
        Theme("Paper Sepia", 0xFFF4E9D2.toInt(), 0xFFFFF8E9.toInt(), 0xFF846139.toInt(), 0xFF382D21.toInt())
    )
    private val messages = mutableListOf<ChatMessage>()
    private val media = mutableMapOf<String, File>()
    private var player: MediaPlayer? = null
    private lateinit var root: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var results: LinearLayout
    private val messageViews = mutableMapOf<Int, View>()
    private var visibleStart = 0
    private lateinit var status: TextView
    private lateinit var search: EditText
    private lateinit var title: TextView
    private lateinit var open: Button
    private lateinit var themeButton: Button
    private val pickerCode = 101
    private var themeIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeIndex = getSharedPreferences("mayan", MODE_PRIVATE).getInt("theme", 0).coerceIn(0, 9)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 24, 18, 12)
        }
        title = TextView(this).apply {
            text = "✦ MAYAN READER"
            textSize = 25f
            gravity = Gravity.CENTER
        }
        root.addView(title)
        themeButton = Button(this).apply {
            text = "🎨  Themes"
            setOnClickListener {
                animateIcon(this)
                val names = themes.map { it.name }.toTypedArray()
                android.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle("Choose a theme")
                    .setSingleChoiceItems(names, themeIndex) { dialog, selected ->
                        themeIndex = selected
                        getSharedPreferences("mayan", MODE_PRIVATE).edit().putInt("theme", selected).apply()
                        applyTheme(true)
                        dialog.dismiss()
                    }.setNegativeButton("Cancel", null).show()
            }
        }
        root.addView(themeButton)
        open = Button(this).apply {
            text = "📂  Open ZIP / TXT / JSON / HTML / PDF / DOCX"
            setOnClickListener {
                animateIcon(this)
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "application/zip", "application/x-zip-compressed", "application/octet-stream", "application/pdf", "text/html", "application/json", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                }, pickerCode)
            }
        }
        root.addView(open)
        status = TextView(this).apply { text = "Choose an exported WhatsApp chat (.txt or .zip)."; textSize = 14f }
        root.addView(status)
        search = EditText(this).apply { hint = "🔎  Search messages"; setSingleLine(true) }
        root.addView(search)
        results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(results)
        scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(4, 8, 4, 8) }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { results.visibility = View.VISIBLE; render() }
            override fun afterTextChanged(s: Editable?) {}
        })
        applyTheme(false)
    }

    private fun animateIcon(view: View) {
        view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(110).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
        }.start()
    }

    private fun rounded(color: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = 22f }

    private fun applyTheme(animate: Boolean) {
        val t = themes[themeIndex]
        if (animate) root.animate().alpha(0.25f).setDuration(100).withEndAction {
            paint(t)
            root.animate().alpha(1f).setDuration(230).start()
        }.start() else paint(t)
    }

    private fun paint(t: Theme) {
        root.setBackgroundColor(t.bg)
        title.setTextColor(t.accent)
        status.setTextColor(t.ink)
        search.setTextColor(t.ink)
        search.setHintTextColor(t.accent)
        search.backgroundTintList = android.content.res.ColorStateList.valueOf(t.accent)
        results.setBackgroundColor(t.card)
        themeButton.setTextColor(t.ink)
        themeButton.backgroundTintList = android.content.res.ColorStateList.valueOf(t.card)
        open.setTextColor(t.ink)
        open.backgroundTintList = android.content.res.ColorStateList.valueOf(t.card)
        render()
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
                if (filename.endsWith(".zip", true)) {
                    val result = MediaImporter.read(this, input)
                    media.clear()
                    media.putAll(result.files)
                    result.chatName to result.messages
                }
                else {
                    media.clear()
                    val bytes = input.readBytes()
                    require(bytes.size <= 32 * 1024 * 1024) { "File exceeds 32 MB safety limit" }
                    val content = readDocument(filename, bytes)
                    val parsed = if (filename.endsWith(".txt", true)) ChatImporter.parse(content) else emptyList()
                    filename to (if (parsed.isNotEmpty()) parsed else content.lineSequence().filter { it.isNotBlank() }.take(4000).mapIndexed { index, line -> ChatMessage("Line ${index + 1}", "Document", line) }.toList())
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
        if (!::list.isInitialized || !::search.isInitialized) return
        list.removeAllViews()
        val t = themes[themeIndex]
        val query = search.text.toString().trim()
        results.removeAllViews()
        if (query.isEmpty()) results.visibility = View.VISIBLE
        messageViews.clear()
        if (query.isNotEmpty()) {
            val matches = messages.withIndex().filter { it.value.sender.contains(query, true) || it.value.body.contains(query, true) }
            results.addView(TextView(this).apply {
                text = "🔎 ${matches.size} matches · tap a result to jump"
                setTextColor(t.accent)
            })
            matches.take(30).forEach { (index, msg) ->
                results.addView(TextView(this).apply {
                    text = "↪ ${msg.sender}: ${msg.body.take(90)}"
                    setTextColor(t.ink)
                    setPadding(10, 8, 10, 8)
                    setOnClickListener {
                        jumpToMessage(index)
                    }
                })
            }
        }
        messages.withIndex().drop(visibleStart).take(500).forEach { (index, msg) ->
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(18, 12, 18, 12)
                background = rounded(t.card)
                elevation = 3f
            }
            bubble.addView(TextView(this).apply {
                text = msg.sender + " · " + msg.date
                textSize = 12f
                setTextColor(t.accent)
            })
            val filename = msg.body.substringBefore(" (file attached)").trim()
            val file = media[filename.lowercase()]
            if (file != null) {
                when (file.extension.lowercase()) {
                    "jpg", "jpeg", "png", "webp" -> {
                        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.path, options)
                        val scale = (maxOf(options.outWidth, options.outHeight) / 900).coerceAtLeast(1)
                        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = scale })
                        bubble.addView(ImageView(this).apply {
                            setImageBitmap(bitmap)
                            adjustViewBounds = true
                            setOnClickListener { openMedia(file, "image/*") }
                        })
                    }
                    "opus", "ogg", "mp3", "m4a" -> bubble.addView(Button(this).apply {
                        text = "▶ Voice message"
                        setOnClickListener { animateIcon(this); playAudio(file, this) }
                    })
                    "mp4", "3gp" -> bubble.addView(Button(this).apply {
                        text = "▶ Play video"
                        setOnClickListener { animateIcon(this); openMedia(file, "video/*") }
                    })
                    "pdf" -> bubble.addView(Button(this).apply {
                        text = "📄 Open PDF"
                        setOnClickListener { animateIcon(this); openMedia(file, "application/pdf") }
                    })
                }
            } else bubble.addView(TextView(this).apply {
                text = msg.body
                textSize = 16f
                setTextColor(t.ink)
            })
            messageViews[index] = bubble
            list.addView(bubble, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 12
            })
        }
        if (messages.size > visibleStart + 500) {
            list.addView(Button(this).apply {
                text = "Next 500 messages →"
                setOnClickListener { visibleStart += 500; render(); scroll.scrollTo(0, 0) }
            })
        }
        if (visibleStart > 0) {
            list.addView(Button(this).apply {
                text = "← Previous 500 messages"
                setOnClickListener { visibleStart = (visibleStart - 500).coerceAtLeast(0); render(); scroll.scrollTo(0, 0) }
            }, 0)
        }
    }
    private fun jumpToMessage(index: Int) {
        if (index !in messages.indices) return
        visibleStart = (index - 5).coerceAtLeast(0)
        // Collapse results so the destination chat is actually visible.
        results.visibility = View.GONE
        search.clearFocus()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(search.windowToken, 0)
        render()
        scroll.post {
            val target = messageViews[index] ?: return@post
            // Coordinates must be resolved after the new page is laid out.
            val rect = android.graphics.Rect()
            target.getDrawingRect(rect)
            list.offsetDescendantRectToMyCoords(target, rect)
            scroll.scrollTo(0, rect.top.coerceAtLeast(0))
            target.animate().alpha(0.3f).setDuration(180).withEndAction {
                target.animate().alpha(1f).setDuration(450).start()
            }.start()
        }
    }

    private fun readDocument(name: String, bytes: ByteArray): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "html", "htm" -> Html.fromHtml(bytes.toString(Charsets.UTF_8), Html.FROM_HTML_MODE_LEGACY).toString()
            "json" -> {
                val raw = bytes.toString(Charsets.UTF_8)
                try { JSONObject(raw).toString(2) } catch (_: Exception) {
                    try { JSONArray(raw).toString(2) } catch (_: Exception) { raw }
                }
            }
            "pdf" -> {
                val temp = File(cacheDir, "reader_document.pdf")
                temp.writeBytes(bytes)
                val fd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
                PdfRenderer(fd).use { pdf ->
                    buildString {
                        append("PDF document: ${pdf.pageCount} pages. Page previews are available in a PDF viewer.\n")
                        append("This version cannot search text inside PDF pages.")
                    }
                }
            }
            "docx" -> {
                var document = ""
                ZipInputStream(bytes.inputStream()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.name == "word/document.xml") {
                            val xml = zip.readBytes().toString(Charsets.UTF_8)
                            document = xml.replace(Regex("</w:p>"), "\n")
                                .replace(Regex("<[^>]*>"), "")
                                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                            break
                        }
                        zip.closeEntry()
                    }
                }
                document.ifBlank { "No readable DOCX text found" }
            }
            else -> bytes.toString(Charsets.UTF_8)
        }
    }

    private fun playAudio(file: File, button: Button) {
        try {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener { button.text = "▶ Voice message" }
                start()
            }
            button.text = "⏸ Playing..."
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot play audio", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openMedia(file: File, mime: String) {
        try {
            val uri = FileProvider.getUriForFile(this, packageName + ".files", file)
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (e: Exception) {
            Toast.makeText(this, "No compatible viewer", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        player?.release()
        super.onDestroy()
    }

}
