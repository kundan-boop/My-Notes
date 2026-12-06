package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.Converters
import com.example.data.local.NoteEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    PDF("PDF Document (.pdf)", "pdf", "application/pdf"),
    MARKDOWN("Markdown (.md)", "md", "text/markdown"),
    TEXT("Plain Text (.txt)", "txt", "text/plain"),
    PNG("Image (.png)", "png", "image/png")
}

object NoteExportHelper {

    private fun safeFileName(title: String, ext: String): String {
        val base = title.trim()
            .ifBlank { "Untitled_Note" }
            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            .take(40)
            .trim()
            .replace(' ', '_')
        return "${base}_${System.currentTimeMillis()}.$ext"
    }

    fun toPlainText(note: NoteEntity): String {
        val sb = StringBuilder()
        val title = note.title.ifBlank { "Untitled Note" }
        sb.appendLine(title)
        sb.appendLine("=".repeat(minOf(title.length, 40)))
        sb.appendLine("Updated: ${SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(note.updatedAt))}")
        sb.appendLine()

        val body = RichTextRenderer.stripHtml(note.content).trim()
        if (body.isNotBlank()) {
            sb.appendLine(body)
            sb.appendLine()
        }

        val checklist = Converters.jsonToChecklist(note.checklistJson)
        if (checklist.isNotEmpty()) {
            sb.appendLine("Checklist:")
            checklist.forEach { item ->
                sb.appendLine("${if (item.isChecked) "[x]" else "[ ]"} ${item.text}")
            }
            sb.appendLine()
        }

        val tags = Converters.jsonToStringList(note.tagsJson)
        if (tags.isNotEmpty()) {
            sb.appendLine("Tags: ${tags.joinToString(", ") { "#$it" }}")
        }
        return sb.toString().trim()
    }

    fun toMarkdown(note: NoteEntity): String {
        val sb = StringBuilder()
        val title = note.title.ifBlank { "Untitled Note" }
        sb.appendLine("# $title")
        sb.appendLine()

        val tags = Converters.jsonToStringList(note.tagsJson)
        if (tags.isNotEmpty()) {
            sb.appendLine("*Tags: ${tags.joinToString(" ") { "`#$it`" }}*")
            sb.appendLine()
        }

        if (note.content.isNotBlank()) {
            var md = note.content
                .replace(Regex("(?is)<h1[^>]*>(.*?)</h1>"), "\n# $1\n")
                .replace(Regex("(?is)<h2[^>]*>(.*?)</h2>"), "\n## $1\n")
                .replace(Regex("(?is)<h3[^>]*>(.*?)</h3>"), "\n### $1\n")
                .replace(Regex("(?is)<(strong|b)[^>]*>(.*?)</\\1>"), "**$2**")
                .replace(Regex("(?is)<(em|i)[^>]*>(.*?)</\\1>"), "*$2*")
                .replace(Regex("(?is)<(del|strike|s)[^>]*>(.*?)</\\1>"), "~~$2~~")
                .replace(Regex("(?is)<code[^>]*>(.*?)</code>"), "`$1`")
                .replace(Regex("(?is)<blockquote[^>]*>(.*?)</blockquote>"), "\n> $1\n")
                .replace(Regex("(?is)<hr\\s*/?>"), "\n---\n")
                .replace(Regex("(?is)<li[^>]*>(.*?)</li>"), "- $1\n")
                .replace(Regex("(?is)<br\\s*/?>"), "\n")
                .replace(Regex("(?is)</p>"), "\n\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&nbsp;", " ")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
            if (md.isNotBlank()) {
                sb.appendLine(md)
                sb.appendLine()
            }
        }

        val checklist = Converters.jsonToChecklist(note.checklistJson)
        if (checklist.isNotEmpty()) {
            sb.appendLine("## Checklist")
            checklist.forEach { item ->
                sb.appendLine("- ${if (item.isChecked) "[x]" else "[ ]"} ${item.text}")
            }
        }
        return sb.toString().trim()
    }

    fun exportAndShare(context: Context, note: NoteEntity, format: ExportFormat) {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, safeFileName(note.title, format.extension))

            when (format) {
                ExportFormat.TEXT -> outFile.writeText(toPlainText(note), Charsets.UTF_8)
                ExportFormat.MARKDOWN -> outFile.writeText(toMarkdown(note), Charsets.UTF_8)
                ExportFormat.PDF -> writePdf(note, outFile)
                ExportFormat.PNG -> writePng(note, outFile)
            }

            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, note.title.ifBlank { "Note Export" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export Note as ${format.extension.uppercase()}"))
        }.onFailure {
            Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportAllNotesAsZip(context: Context, notes: List<NoteEntity>) {
        runCatching {
            val activeNotes = notes.filter { !it.isTrashed }
            val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val zipFile = File(dir, "MyNotes_Export_All_${System.currentTimeMillis()}.zip")

            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                val usedNames = mutableSetOf<String>()
                activeNotes.forEachIndexed { index, note ->
                    val rawBase = (if (note.isProtected) "Protected_Note_${index + 1}" else note.title)
                        .ifBlank { "Untitled_${index + 1}" }
                        .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                        .take(40)
                    var entryName = "$rawBase.md"
                    if (!usedNames.add(entryName)) {
                        entryName = "${rawBase}_${index + 1}.md"
                        usedNames.add(entryName)
                    }
                    val content = if (note.isProtected) {
                        "# Protected Note\n\n*This note is password-protected and cannot be exported in plain text.*"
                    } else {
                        toMarkdown(note)
                    }
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", zipFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "My Notes Export (${activeNotes.size} notes)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Notes ZIP Archive"))
        }.onFailure {
            Toast.makeText(context, "ZIP export failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun writePdf(note: NoteEntity, outFile: File) {
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 48f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - margin) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
            }
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder.obtain(
            note.title.ifBlank { "Untitled Note" },
            0,
            note.title.ifBlank { "Untitled Note" }.length,
            titlePaint,
            contentWidth
        ).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        canvas.save()
        canvas.translate(margin, y)
        titleLayout.draw(canvas)
        canvas.restore()
        y += titleLayout.height + 8f

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 10f
        }
        val dateStr = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(note.updatedAt))
        canvas.drawText("Updated $dateStr", margin, y + 10f, metaPaint)
        y += 24f

        val dividerPaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 16f

        val bodyText = toPlainText(note.copy(title = ""))
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 12f
        }
        val bodyLines = bodyText.split("\n")
        bodyLines.forEach { line ->
            val layout = StaticLayout.Builder.obtain(line, 0, line.length, bodyPaint, contentWidth).build()
            ensureSpace(layout.height + 4f)
            canvas.save()
            canvas.translate(margin, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 4f
        }

        val imagePaths = Converters.jsonToStringList(note.attachmentsJson)
        imagePaths.forEach { path ->
            val file = File(path)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(path)
                if (bmp != null) {
                    val maxW = contentWidth.toFloat()
                    val scale = minOf(maxW / bmp.width, 260f / bmp.height, 1f)
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    ensureSpace(drawH + 12f)
                    canvas.drawBitmap(bmp, null, RectF(margin, y, margin + drawW, y + drawH), null)
                    y += drawH + 12f
                    bmp.recycle()
                }
            }
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    private fun writePng(note: NoteEntity, outFile: File) {
        val width = 1080
        val padding = 64
        val contentWidth = width - padding * 2

        val titleText = note.title.ifBlank { "Untitled Note" }
        val bodyText = buildString {
            val plain = RichTextRenderer.stripHtml(note.content).trim()
            if (plain.isNotBlank()) appendLine(plain)
            val checklist = Converters.jsonToChecklist(note.checklistJson)
            if (checklist.isNotEmpty()) {
                if (isNotEmpty()) appendLine()
                checklist.forEach {
                    appendLine("${if (it.isChecked) "☑" else "☐"} ${it.text}")
                }
            }
            val tags = Converters.jsonToStringList(note.tagsJson)
            if (tags.isNotEmpty()) {
                appendLine()
                append(tags.joinToString("  ") { "#$it" })
            }
        }.trim().ifBlank { "Empty note" }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 32f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 24f
        }

        val titleLayout = StaticLayout.Builder.obtain(titleText, 0, titleText.length, titlePaint, contentWidth).build()
        val bodyLayout = StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth).build()

        val totalHeight = (padding * 2 + titleLayout.height + 28 + bodyLayout.height + 80).coerceIn(420, 4096)
        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#F8FAFC"))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val rect = RectF(24f, 24f, (width - 24).toFloat(), (totalHeight - 24).toFloat())
        canvas.drawRoundRect(rect, 32f, 32f, cardPaint)
        canvas.drawRoundRect(rect, 32f, 32f, borderPaint)

        var y = padding.toFloat()
        canvas.save()
        canvas.translate(padding.toFloat(), y)
        titleLayout.draw(canvas)
        canvas.restore()
        y += titleLayout.height + 24f

        canvas.save()
        canvas.translate(padding.toFloat(), y)
        bodyLayout.draw(canvas)
        canvas.restore()

        val footerText = "My Notes • ${SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(note.updatedAt))}"
        canvas.drawText(footerText, padding.toFloat(), (totalHeight - padding).toFloat(), footerPaint)

        FileOutputStream(outFile).use { fos ->
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
            fos.write(baos.toByteArray())
        }
        bitmap.recycle()
    }
}
