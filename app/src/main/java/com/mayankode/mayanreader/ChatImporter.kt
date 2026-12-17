package com.mayankode.mayanreader

import java.io.InputStream
import java.util.zip.ZipInputStream

data class ChatMessage(val date: String, val sender: String, val body: String)

object ChatImporter {
    private val linePattern = Regex("""^\\[?(\\d{1,2}[/.\\-]\\d{1,2}[/.\\-]\\d{2,4}),?\\s+(\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[APap][Mm])?)\\]?\\s*(?:-|–)?\\s*([^:]+):\\s*(.*)$""")
    fun parse(text: String): List<ChatMessage> {
        val messages = mutableListOf<ChatMessage>()
        text.lineSequence().forEach { line ->
            val match = linePattern.matchEntire(line.trimStart())
            if (match != null) {
                messages.add(ChatMessage(match.groupValues[1] + " " + match.groupValues[2], match.groupValues[3].trim(), match.groupValues[4]))
            } else if (messages.isNotEmpty()) {
                val last = messages.removeAt(messages.lastIndex)
                messages.add(last.copy(body = last.body + "\\n" + line))
            }
        }
        return messages
    }

    fun readZip(input: InputStream): Pair<String, List<ChatMessage>> {
        var selected = ""
        var data = ""
        var total = 0L
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name.endsWith(".txt", true) && !entry.name.contains("__MACOSX")) {
                    val bytes = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    while (true) {
                        val n = zip.read(chunk)
                        if (n < 0) break
                        total += n
                        if (total > 16L * 1024 * 1024) throw IllegalArgumentException("ZIP text exceeds 16 MB safety limit")
                        bytes.write(chunk, 0, n)
                    }
                    val text = bytes.toString("UTF-8")
                    if (selected.isEmpty() || entry.name.contains("chat", true)) {
                        selected = entry.name
                        data = text
                    }
                }
                zip.closeEntry()
            }
        }
        if (selected.isEmpty()) throw IllegalArgumentException("No TXT chat found in ZIP")
        return selected to parse(data)
    }
}
