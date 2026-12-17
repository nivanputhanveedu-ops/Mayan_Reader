package com.mayankode.mayanreader

import android.content.Context
import java.io.InputStream
import java.io.File
import java.util.zip.ZipInputStream

object MediaImporter {
    data class Result(val chatName: String, val messages: List<ChatMessage>, val files: Map<String, File>)
    fun read(context: Context, input: InputStream): Result {
        val folder = File(context.cacheDir, "whatsapp_media")
        folder.mkdirs()
        folder.listFiles()?.forEach { it.delete() }
        val media = mutableMapOf<String, File>()
        var text: String? = null
        var chatName = "WhatsApp chat"
        var total = 0L
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry
            var count = 0
            while (entry != null) {
                count++
                require(count <= 1500) { "Too many ZIP entries" }
                val name = entry.name.substringAfterLast('/').substringAfterLast('\\')
                if (!entry.isDirectory && name.isNotBlank() && !name.startsWith(".")) {
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext in setOf("txt", "jpg", "jpeg", "png", "webp", "opus", "ogg", "mp3", "m4a", "mp4", "3gp", "pdf")) {
                        val limit = if (ext == "txt") 16L * 1024 * 1024 else 120L * 1024 * 1024
                        var size = 0L
                        val out = File(folder, "${count}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
                        out.outputStream().use { output ->
                            val buffer = ByteArray(16384)
                            while (true) {
                                val n = zip.read(buffer)
                                if (n < 0) break
                                size += n
                                total += n
                                require(size <= limit && total <= 400L * 1024 * 1024) { "ZIP media size limit exceeded" }
                                output.write(buffer, 0, n)
                            }
                        }
                        if (ext == "txt" && text == null) {
                            chatName = name
                            text = out.readText(Charsets.UTF_8)
                            out.delete()
                        } else if (ext != "txt") media[name.lowercase()] = out
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        require(text != null) { "No WhatsApp TXT file found" }
        return Result(chatName, ChatImporter.parse(text!!), media)
    }
}
