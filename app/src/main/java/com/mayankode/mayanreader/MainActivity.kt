package com.mayankode.mayanreader

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.BitmapFactory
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

class MainActivity : Activity() {
    private data class Theme(val name: String, val bg: Int, val card: Int, val accent: Int, val ink: Int)
    private val themes = listOf(
        Theme("WhatsApp Classic", 0xFFE9F1EC.toInt(), Color.WHITE, 0xFF087E69.toInt(), 0xFF172A26.toInt()),
        Theme("Red & Black", 0xFF131014.toInt(), 0xFF292027.toInt(), 0xFFE94C62.toInt(), Color.WHITE),
        Theme("Midnight Blue", 0xFF101B32.toInt(), 0xFF213354.toInt(), 0xFF6FA9FF.toInt(), Color.WHITE),
        Theme("Royal Purple", 0xFF1C1530.toInt(), 0xFF322447.toInt(), 0xFFC7A0FF.toInt(), Color.WHITE),
        Theme("Emerald Dark", 0xFF0E2722.toInt(), 0xFF1A3D34.toInt(), 0xFF75D9AC.toInt(), Color.WHITE),
        Theme("AMOLED Black & Gold", Color.BLACK, 0xFF202020.toInt(), 0xFFE7C46D.toInt(), Color.WHITE)
    )
    private val messages = mutableListOf<ChatMessage>()
    private val media = mutableMapOf<String, File>()
    private var player: MediaPlayer? = null
    private lateinit var root: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var search: EditText
    private lateinit var title: TextView
    private lateinit var open: Button
    private lateinit var themeButton: Button
    private val pickerCode = 101
    private var themeIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeIndex = getSharedPreferences("mayan", MODE_PRIVATE).getInt("theme", 0).coerceIn(0, 5)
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
            text = "📂  Open WhatsApp TXT / ZIP"
            setOnClickListener {
                animateIcon(this)
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }, pickerCode)
            }
        }
        root.addView(open)
        status = TextView(this).apply { text = "Choose an exported WhatsApp chat (.txt or .zip)."; textSize = 14f }
        root.addView(status)
        search = EditText(this).apply { hint = "🔎  Search messages"; setSingleLine(true) }
        root.addView(search)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(4, 8, 4, 8) }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render() }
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
        if (!::list.isInitialized || !::search.isInitialized) return
        list.removeAllViews()
        val t = themes[themeIndex]
        val query = search.text.toString().trim()
        messages.asSequence().filter {
            query.isEmpty() || it.sender.contains(query, true) || it.body.contains(query, true)
        }.take(1500).forEach { msg ->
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
            list.addView(bubble, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 12
            })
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
