package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

object DocumentParser {
    const val MAX_FILE_BYTES = 5 * 1024 * 1024 // 5 MB limit per PRD

    data class ExtractedDocument(
        val fileName: String,
        val text: String
    )

    fun extractText(context: Context, uri: Uri): Result<ExtractedDocument> {
        return try {
            val resolver = context.contentResolver
            var fileName = "uploaded_notes"
            var fileSize = -1L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                    if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                }
            }

            if (fileSize > MAX_FILE_BYTES) {
                return Result.failure(IllegalArgumentException("File exceeds 5 MB limit."))
            }

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val raw = input.readBytes()
                if (raw.size > MAX_FILE_BYTES) {
                    return Result.failure(IllegalArgumentException("File exceeds 5 MB limit."))
                }
                raw
            } ?: return Result.failure(IllegalStateException("Unable to read selected file."))

            val lower = fileName.lowercase()
            val extracted = when {
                lower.endsWith(".docx") -> extractDocxText(bytes)
                lower.endsWith(".pdf") -> extractPdfTextFallback(bytes)
                else -> String(bytes, StandardCharsets.UTF_8)
            }.replace(Regex("[ \\t\\x0B\\f\\r]+"), " ")
                .replace(Regex("\\n{3,}"), "\n\n")
                .trim()

            if (extracted.isBlank()) {
                return Result.failure(
                    IllegalStateException("No readable text found in $fileName. Try a text-based PDF, DOCX, or TXT file, or paste your topic list.")
                )
            }

            Result.success(ExtractedDocument(fileName = fileName, text = extracted.take(20_000)))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractDocxText(bytes: ByteArray): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val xml = zis.readBytes().toString(StandardCharsets.UTF_8)
                    val withBreaks = xml
                        .replace("</w:p>", "\n")
                        .replace("<w:br/>", "\n")
                        .replace(Regex("<[^>]+>"), " ")
                    sb.append(withBreaks)
                    break
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString()
    }

    private fun extractPdfTextFallback(bytes: ByteArray): String {
        val raw = String(bytes, StandardCharsets.ISO_8859_1)
        // Extract PDF parenthesized text literals `( ... ) Tj` / `TJ`
        val literalRegex = Regex("\\(([^()\\\\]{2,240})\\)")
        val matches = literalRegex.findAll(raw)
            .map { it.groupValues[1] }
            .filter { segment ->
                val printable = segment.count { it.code in 32..126 }
                printable >= segment.length * 0.85 && segment.any { it.isLetter() }
            }
            .joinToString(" ")
        if (matches.length >= 40) return matches

        // Fallback printable runs for uncompressed PDFs/plain text
        return Regex("[A-Za-z0-9 ,.;:?!'\"\\-/\\n]{12,}")
            .findAll(raw)
            .map { it.value.trim() }
            .filterNot { it.startsWith("obj") || it.contains("endobj") || it.contains("xref") || it.contains("stream") }
            .joinToString("\n")
    }
}
