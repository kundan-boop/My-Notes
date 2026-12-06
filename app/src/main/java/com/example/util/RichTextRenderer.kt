package com.example.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat

object RichTextRenderer {

    private val MULTI_NEWLINE_REGEX = Regex("\n{2,}")
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val DECIMAL_ENTITY_REGEX = Regex("&#([0-9]+);")
    private val HEX_ENTITY_REGEX = Regex("&#x([0-9a-fA-F]+);")
    private val COLOR_HEX_REGEX = Regex("#[A-Fa-f0-9]{6}")

    /**
     * Strips all HTML tags and decodes HTML entities to return clean, readable plain text.
     */
    fun stripHtml(html: String): String {
        if (html.isBlank()) return ""
        if (!html.contains('<') && !html.contains('&')) {
            return MULTI_NEWLINE_REGEX.replace(html, "\n").trim()
        }
        val decoded = decodeHtmlEntities(html)
        return try {
            val raw = HtmlCompat.fromHtml(decoded, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
            MULTI_NEWLINE_REGEX.replace(raw, "\n").trim()
        } catch (e: Exception) {
            val raw = HTML_TAG_REGEX.replace(decoded, "")
            MULTI_NEWLINE_REGEX.replace(raw, "\n").trim()
        }
    }

    /**
     * Fast plain-text snippet for note cards & preloading.
     */
    fun stripHtmlPreview(html: String, maxChars: Int = 360): String {
        if (html.isBlank()) return ""
        if (!html.contains('<') && !html.contains('&')) {
            val trimmed = html.trim()
            return if (trimmed.length <= maxChars) trimmed else trimmed.substring(0, maxChars)
        }
        val plain = stripHtml(html)
        return if (plain.length <= maxChars) plain else plain.substring(0, maxChars)
    }

    /**
     * Decodes common named HTML entities and all numeric decimal (&#8226;) and hex (&#x2022;) entities.
     */
    fun decodeHtmlEntities(text: String): String {
        if (!text.contains('&')) return text
        var decoded = text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&bull;", "•")
            .replace("&check;", "✓")
            .replace("&rarr;", "➔")
            .replace("&larr;", "◄")

        if (decoded.contains("&#")) {
            decoded = DECIMAL_ENTITY_REGEX.replace(decoded) { match ->
                val code = match.groupValues[1].toIntOrNull()
                if (code != null && code in 1..0x10FFFF) {
                    try {
                        Character.toChars(code).concatToString()
                    } catch (e: Exception) {
                        match.value
                    }
                } else match.value
            }
            decoded = HEX_ENTITY_REGEX.replace(decoded) { match ->
                val code = match.groupValues[1].toIntOrNull(16)
                if (code != null && code in 1..0x10FFFF) {
                    try {
                        Character.toChars(code).concatToString()
                    } catch (e: Exception) {
                        match.value
                    }
                } else match.value
            }
        }
        return decoded
    }

    /**
     * Parses HTML / Markdown rich content into Jetpack Compose AnnotatedString for display
     * in NoteCard, detail previews, or search results.
     */
    fun parseRichText(content: String, defaultColor: Color = Color.Unspecified): AnnotatedString {
        if (content.isBlank()) return AnnotatedString("")

        val cleanContent = decodeHtmlEntities(content)

        // Fast path for simple plain text with no tags or entities
        if (!cleanContent.contains('<') && !cleanContent.contains('&')) {
            return AnnotatedString(cleanContent.trim())
        }

        return try {
            buildRichAnnotatedString(cleanContent, defaultColor)
        } catch (e: Exception) {
            AnnotatedString(stripHtml(cleanContent))
        }
    }

    private data class StyleState(
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val isUnderline: Boolean = false,
        val isStrikethrough: Boolean = false,
        val textColor: Color? = null,
        val backgroundColor: Color? = null,
        val fontSize: Float? = null
    ) {
        fun isPlainDefault(): Boolean {
            return !isBold &&
                !isItalic &&
                !isUnderline &&
                !isStrikethrough &&
                textColor == null &&
                backgroundColor == null &&
                fontSize == null
        }

        fun toSpanStyle(defaultColor: Color): SpanStyle {
            val decoration = when {
                isUnderline && isStrikethrough ->
                    TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                isUnderline -> TextDecoration.Underline
                isStrikethrough -> TextDecoration.LineThrough
                else -> TextDecoration.None
            }

            return SpanStyle(
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = decoration,
                color = textColor ?: defaultColor,
                background = backgroundColor ?: Color.Transparent,
                fontSize = if (fontSize != null) fontSize.sp else TextUnit.Unspecified
            )
        }
    }

    private fun buildRichAnnotatedString(input: String, defaultColor: Color): AnnotatedString {
        return buildAnnotatedString {
            var i = 0
            val len = input.length

            val styleStack = ArrayDeque<StyleState>()
            styleStack.addLast(StyleState())

            val runBuffer = StringBuilder()
            var lastChar = '\u0000'
            var hasContent = false

            fun currentStyle(): StyleState = styleStack.last()

            fun flushRun() {
                if (runBuffer.isEmpty()) return
                val text = runBuffer.toString()
                runBuffer.setLength(0)
                lastChar = text.last()
                hasContent = true
                val style = currentStyle()
                if (style.isPlainDefault() && defaultColor == Color.Unspecified) {
                    append(text)
                } else {
                    withStyle(style.toSpanStyle(defaultColor)) {
                        append(text)
                    }
                }
            }

            fun ensureNewline() {
                flushRun()
                if (hasContent && lastChar != '\n') {
                    append('\n')
                    lastChar = '\n'
                }
            }

            fun appendLiteral(text: String) {
                if (text.isEmpty()) return
                flushRun()
                append(text)
                lastChar = text.last()
                hasContent = true
            }

            while (i < len) {
                if (input[i] == '<') {
                    val tagEnd = input.indexOf('>', i)
                    if (tagEnd != -1) {
                        val tagFull = input.substring(i, tagEnd + 1)
                        val tagLower = tagFull.lowercase()

                        // Handle line breaks & horizontal rules
                        if (tagLower == "<br>" || tagLower == "<br/>" || tagLower == "<br />") {
                            ensureNewline()
                            i = tagEnd + 1
                            continue
                        }
                        if (tagLower.startsWith("<hr")) {
                            ensureNewline()
                            appendLiteral("──────────")
                            ensureNewline()
                            i = tagEnd + 1
                            continue
                        }

                        // Handle opening list items
                        if (tagLower.startsWith("<li")) {
                            ensureNewline()
                            appendLiteral("• ")
                            i = tagEnd + 1
                            continue
                        }

                        // Handle block element closing tags
                        if (tagLower.startsWith("</li") || tagLower.startsWith("</p") || tagLower.startsWith("</div") ||
                            tagLower.startsWith("</ul") || tagLower.startsWith("</ol") ||
                            tagLower.startsWith("</h1") || tagLower.startsWith("</h2") || tagLower.startsWith("</h3") ||
                            tagLower.startsWith("</blockquote") || tagLower.startsWith("</pre")
                        ) {
                            ensureNewline()
                            if (styleStack.size > 1 && (tagLower.startsWith("</div") || tagLower.startsWith("</p") ||
                                    tagLower.startsWith("</h") || tagLower.startsWith("</blockquote") || tagLower.startsWith("</pre"))) {
                                styleStack.removeLast()
                            }
                            i = tagEnd + 1
                            continue
                        }

                        // Opening block tags
                        if (tagLower.startsWith("<p") || tagLower.startsWith("<div") || tagLower.startsWith("<ul") || tagLower.startsWith("<ol")) {
                            ensureNewline()
                            styleStack.addLast(currentStyle())
                            i = tagEnd + 1
                            continue
                        }

                        // Closing inline tag
                        if (tagLower.startsWith("</")) {
                            flushRun()
                            if (styleStack.size > 1) {
                                styleStack.removeLast()
                            }
                            i = tagEnd + 1
                            continue
                        }

                        // Opening formatting tags
                        var newStyle = currentStyle()
                        var isRecognized = false

                        if (tagLower.startsWith("<h1")) {
                            ensureNewline()
                            newStyle = newStyle.copy(isBold = true, fontSize = 20f)
                            isRecognized = true
                        } else if (tagLower.startsWith("<h2")) {
                            ensureNewline()
                            newStyle = newStyle.copy(isBold = true, fontSize = 18f)
                            isRecognized = true
                        } else if (tagLower.startsWith("<h3")) {
                            ensureNewline()
                            newStyle = newStyle.copy(isBold = true, fontSize = 16f)
                            isRecognized = true
                        } else if (tagLower.startsWith("<blockquote")) {
                            ensureNewline()
                            appendLiteral("▎ ")
                            newStyle = newStyle.copy(isItalic = true)
                            isRecognized = true
                        } else if (tagLower.startsWith("<code") || tagLower.startsWith("<pre") || tagLower.startsWith("<tt")) {
                            newStyle = newStyle.copy(backgroundColor = Color(0x2264748B))
                            isRecognized = true
                        } else if (tagLower.startsWith("<a")) {
                            newStyle = newStyle.copy(isUnderline = true, textColor = Color(0xFF2563EB))
                            isRecognized = true
                        } else if (tagLower.startsWith("<b") || tagLower.startsWith("<strong")) {
                            newStyle = newStyle.copy(isBold = true)
                            isRecognized = true
                        } else if (tagLower.startsWith("<i") || tagLower.startsWith("<em")) {
                            newStyle = newStyle.copy(isItalic = true)
                            isRecognized = true
                        } else if (tagLower.startsWith("<u") || tagLower.startsWith("<ins")) {
                            newStyle = newStyle.copy(isUnderline = true)
                            isRecognized = true
                        } else if (tagLower.startsWith("<s") || tagLower.startsWith("<del") || tagLower.startsWith("<strike")) {
                            newStyle = newStyle.copy(isStrikethrough = true)
                            isRecognized = true
                        } else if (tagLower.startsWith("<mark")) {
                            val colorHex = extractColorHex(tagFull) ?: "#FEF08A"
                            newStyle = newStyle.copy(
                                backgroundColor = parseHexColor(colorHex, Color(0xFFFEF08A)),
                                textColor = Color(0xFF1E293B)
                            )
                            isRecognized = true
                        } else if (tagLower.startsWith("<font")) {
                            var fontStyle = newStyle
                            if (tagLower.contains("color=")) {
                                val colorHex = extractColorHex(tagFull)
                                if (colorHex != null) {
                                    fontStyle = fontStyle.copy(textColor = parseHexColor(colorHex, defaultColor))
                                }
                            }
                            if (tagLower.contains("size=")) {
                                val fontSize = extractFontSize(tagFull)
                                if (fontSize != null) {
                                    fontStyle = fontStyle.copy(fontSize = fontSize)
                                }
                            }
                            newStyle = fontStyle
                            isRecognized = true
                        } else if (tagLower.startsWith("<span")) {
                            var spanStyle = newStyle
                            if (tagLower.contains("color:")) {
                                val colorHex = extractColorHex(tagFull) ?: "#EF4444"
                                spanStyle = spanStyle.copy(textColor = parseHexColor(colorHex, defaultColor))
                            }
                            if (tagLower.contains("background")) {
                                val colorHex = extractColorHex(tagFull) ?: "#FEF08A"
                                spanStyle = spanStyle.copy(backgroundColor = parseHexColor(colorHex, Color(0xFFFEF08A)))
                            }
                            if (tagLower.contains("font-size:")) {
                                val fontSize = extractFontSize(tagFull)
                                if (fontSize != null) {
                                    spanStyle = spanStyle.copy(fontSize = fontSize)
                                }
                            }
                            newStyle = spanStyle
                            isRecognized = true
                        }

                        if (isRecognized) {
                            flushRun()
                            styleStack.addLast(newStyle)
                            i = tagEnd + 1
                            continue
                        } else {
                            i = tagEnd + 1
                            continue
                        }
                    }
                }

                runBuffer.append(input[i])
                i++
            }
            flushRun()
        }
    }

    private fun extractColorHex(tag: String): String? {
        return COLOR_HEX_REGEX.find(tag)?.value
    }

    private fun extractFontSize(tag: String): Float? {
        return when {
            tag.contains("size=\"1\"", ignoreCase = true) || tag.contains("font-size:small", ignoreCase = true) -> 12f
            tag.contains("size=\"5\"", ignoreCase = true) || tag.contains("font-size:large", ignoreCase = true) -> 20f
            tag.contains("size=\"6\"", ignoreCase = true) || tag.contains("font-size:x-large", ignoreCase = true) -> 24f
            tag.contains("size=\"3\"", ignoreCase = true) || tag.contains("font-size:normal", ignoreCase = true) -> 16f
            else -> null
        }
    }

    private fun parseHexColor(hex: String, fallback: Color): Color {
        return try {
            val colorLong = java.lang.Long.parseLong(hex.removePrefix("#"), 16)
            Color((0xFF000000 or colorLong).toInt())
        } catch (e: Exception) {
            fallback
        }
    }
}
