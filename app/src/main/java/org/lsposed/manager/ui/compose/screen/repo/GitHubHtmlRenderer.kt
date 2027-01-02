/*
 * This file is part of LSPosed.
 *
 * LSPosed is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LSPosed is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LSPosed.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.lsposed.manager.ui.compose.screen.repo

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

private const val MAX_CONSECUTIVE_NEWLINES = 2
private const val MAX_ENTITY_SCAN_LEN = 16
private const val HR_TEXT = "──────────"
private const val TABLE_SEPARATOR = "  |  "
private const val BLOCKQUOTE_PREFIX = "▎ "
private const val SUMMARY_PREFIX = "▸ "
private const val CHECKBOX_CHECKED = "☑ "
private const val CHECKBOX_UNCHECKED = "☐ "

private val KNOWN_HTML_TAGS = hashSetOf(
    "a", "abbr", "article", "aside", "audio", "b", "blockquote", "body", "br", "button",
    "caption", "center", "cite", "code", "col", "colgroup", "dd", "del", "details", "dfn",
    "div", "dl", "dt", "em", "figcaption", "figure", "font", "footer", "form", "h1", "h2",
    "h3", "h4", "h5", "h6", "head", "header", "hr", "html", "i", "iframe", "img", "input",
    "ins", "kbd", "label", "li", "link", "main", "mark", "meta", "nav", "ol", "option", "p",
    "picture", "pre", "q", "s", "samp", "script", "section", "select", "small", "source",
    "span", "strike", "strong", "style", "sub", "summary", "sup", "svg", "table", "tbody",
    "td", "textarea", "tfoot", "th", "thead", "time", "tr", "u", "ul", "var", "video", "wbr",
)

private val NAMED_ENTITIES = hashMapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to " ",
    "ensp" to " ",
    "emsp" to "  ",
    "thinsp" to " ",
    "mdash" to "\u2014",
    "ndash" to "\u2013",
    "hellip" to "\u2026",
    "copy" to "\u00A9",
    "reg" to "\u00AE",
    "trade" to "\u2122",
    "times" to "\u00D7",
    "divide" to "\u00F7",
    "plusmn" to "\u00B1",
    "bull" to "\u2022",
    "middot" to "\u00B7",
    "laquo" to "\u00AB",
    "raquo" to "\u00BB",
    "lsquo" to "\u2018",
    "rsquo" to "\u2019",
    "ldquo" to "\u201C",
    "rdquo" to "\u201D",
    "rarr" to "\u2192",
    "larr" to "\u2190",
    "harr" to "\u2194",
    "uarr" to "\u2191",
    "darr" to "\u2193",
    "shy" to "",
    "zwj" to "\u200D",
    "zwnj" to "\u200C",
)

private enum class HtmlStyleKind {
    BOLD,
    ITALIC,
    STRIKETHROUGH,
    UNDERLINE,
    INLINE_CODE,
    PRE_CODE,
    BLOCKQUOTE,
    HEADING_1,
    HEADING_2,
    HEADING_3,
    HEADING_4,
    HEADING_5,
    DIVIDER,
    ANCHOR_TEXT_ONLY,
}

private class OpenStyle(
    val kind: HtmlStyleKind,
    var start: Int,
)

private class OpenLink(
    val url: String,
    var start: Int,
)

private class StyledRange(
    val kind: HtmlStyleKind,
    val start: Int,
    val end: Int,
)

private class LinkRange(
    val url: String,
    val start: Int,
    val end: Int,
)

private class ListContext(
    val ordered: Boolean,
    var nextIndex: Int,
)

private class ParsedTag(
    val name: String,
    val isClosing: Boolean,
    val isSelfClosing: Boolean,
    val rawAttrs: String,
    val endIndex: Int,
)

/**
 * 将 GitHub README 与 Release HTML 安全、线性时间地转换为 Compose [AnnotatedString]。
 *
 * 相比 `HtmlCompat.fromHtml`，完整保留标题层级、嵌套目录列表、任务列表复选框、
 * `<details>`/`<summary>`、表格、代码块、引用块、分割线与行内样式，避免文字粘连和 `<img>` 乱码框。
 */
internal fun renderGitHubHtmlToAnnotatedString(
    html: String,
    linkColor: Color,
    codeBgColor: Color,
    quoteColor: Color,
    dividerColor: Color,
    baseUrl: String? = null,
    onOpenUrl: (String) -> Unit,
): AnnotatedString {
    if (html.isEmpty()) return AnnotatedString("")

    // 纯文本/纯 Markdown 不含 HTML 标签时保留原始换行，避免被空白折叠规则压成一行。
    if (!looksLikeHtml(html)) {
        return AnnotatedString(normalizePlainText(html))
    }

    val parser = GitHubHtmlParser(html, baseUrl)
    val result = parser.parse()
    val text = result.text
    if (text.isEmpty()) return AnnotatedString("")

    return buildAnnotatedString {
        append(text)
        val length = text.length

        for (span in result.spans) {
            val start = span.start.coerceIn(0, length)
            val end = span.end.coerceIn(start, length)
            if (start >= end) continue
            addStyle(styleForKind(span.kind, linkColor, codeBgColor, quoteColor, dividerColor), start, end)
        }

        for (link in result.links) {
            val start = link.start.coerceIn(0, length)
            val end = link.end.coerceIn(start, length)
            if (start >= end) continue
            val targetUrl = link.url
            addLink(
                url = LinkAnnotation.Url(
                    url = targetUrl,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline,
                        ),
                    ),
                    linkInteractionListener = { onOpenUrl(targetUrl) },
                ),
                start = start,
                end = end,
            )
        }
    }
}

private fun styleForKind(
    kind: HtmlStyleKind,
    linkColor: Color,
    codeBgColor: Color,
    quoteColor: Color,
    dividerColor: Color,
): SpanStyle = when (kind) {
    HtmlStyleKind.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    HtmlStyleKind.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    HtmlStyleKind.STRIKETHROUGH -> SpanStyle(textDecoration = TextDecoration.LineThrough)
    HtmlStyleKind.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
    HtmlStyleKind.INLINE_CODE -> SpanStyle(
        fontFamily = FontFamily.Monospace,
        background = codeBgColor,
    )
    HtmlStyleKind.PRE_CODE -> SpanStyle(
        fontFamily = FontFamily.Monospace,
        background = codeBgColor,
    )
    HtmlStyleKind.BLOCKQUOTE -> SpanStyle(
        color = quoteColor,
        fontStyle = FontStyle.Italic,
    )
    HtmlStyleKind.HEADING_1 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp)
    HtmlStyleKind.HEADING_2 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp)
    HtmlStyleKind.HEADING_3 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.5.sp)
    HtmlStyleKind.HEADING_4 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp)
    HtmlStyleKind.HEADING_5 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp)
    HtmlStyleKind.DIVIDER -> SpanStyle(color = dividerColor)
    HtmlStyleKind.ANCHOR_TEXT_ONLY -> SpanStyle(color = linkColor)
}

private fun looksLikeHtml(input: String): Boolean {
    val len = input.length
    var i = 0
    while (i < len) {
        val lt = input.indexOf('<', i)
        if (lt < 0 || lt + 1 >= len) return false
        if (input.startsWith("<!--", lt)) return true
        var p = lt + 1
        if (input[p] == '/') p++
        if (p < len && isAsciiLetter(input[p])) {
            val start = p
            while (p < len && isAsciiAlphaNum(input[p])) p++
            val name = input.substring(start, p).lowercase()
            if (name in KNOWN_HTML_TAGS) {
                val close = input.indexOf('>', p)
                if (close >= p) return true
            }
        }
        i = lt + 1
    }
    return false
}

private fun normalizePlainText(input: String): String {
    val sb = StringBuilder(input.length)
    var newlines = 0
    var i = 0
    val len = input.length
    while (i < len) {
        val ch = input[i]
        if (ch == '\r') {
            if (i + 1 < len && input[i + 1] == '\n') i++
            if (sb.isNotEmpty() && newlines < MAX_CONSECUTIVE_NEWLINES) {
                sb.append('\n')
                newlines++
            }
        } else if (ch == '\n') {
            if (sb.isNotEmpty() && newlines < MAX_CONSECUTIVE_NEWLINES) {
                sb.append('\n')
                newlines++
            }
        } else {
            newlines = 0
            sb.append(ch)
        }
        i++
    }
    return sb.toString().trim()
}

private class ParseResult(
    val text: String,
    val spans: List<StyledRange>,
    val links: List<LinkRange>,
)

private class GitHubHtmlParser(
    private val input: String,
    private val baseUrl: String?,
) {
    private val sb = StringBuilder(input.length.coerceAtMost(8192))
    private val spans = ArrayList<StyledRange>()
    private val links = ArrayList<LinkRange>()
    private val openStyles = ArrayList<OpenStyle>()
    private val openLinks = ArrayList<OpenLink>()
    private val listStack = ArrayDeque<ListContext>()
    private val headingStack = ArrayDeque<HtmlStyleKind>()

    private var hasUnstartedSpan = false
    private var preDepth = 0
    private var blockquoteDepth = 0
    private var tableDepth = 0
    private var tableCellDepth = 0
    private var tableCellIndex = 0
    private var skipAnchorDepth = 0
    private var skipPictureDepth = 0
    private var listItemDepth = 0

    private var atLineStart = true
    private var trailingNewlines = 0
    private var pendingSpace = false
    private var needsBlockquotePrefix = false
    private var justEmittedListMarker = false
    private var canReplaceMarkerWithCheckbox = false
    private var lastMarkerStart = -1
    private var lastMarkerEnd = -1

    fun parse(): ParseResult {
        val len = input.length
        var i = 0
        while (i < len) {
            val ch = input[i]
            if (ch == '<') {
                if (input.startsWith("<!--", i)) {
                    val endComment = input.indexOf("-->", i + 4)
                    i = if (endComment >= 0) endComment + 3 else len
                    continue
                }
                if (input.startsWith("<!", i) || input.startsWith("<?", i)) {
                    val endDecl = input.indexOf('>', i + 2)
                    i = if (endDecl >= 0) endDecl + 1 else len
                    continue
                }
                val tag = parseTag(i)
                if (tag != null) {
                    i = handleTag(tag)
                    continue
                }
                appendText("<")
                i++
            } else if (ch == '&') {
                val (decoded, nextIndex) = decodeEntity(i)
                if (decoded != null) {
                    appendText(decoded)
                    i = nextIndex
                } else {
                    appendText("&")
                    i++
                }
            } else {
                val nextLt = input.indexOf('<', i)
                val nextAmp = input.indexOf('&', i)
                val nextSpecial = when {
                    nextLt < 0 && nextAmp < 0 -> len
                    nextLt < 0 -> nextAmp
                    nextAmp < 0 -> nextLt
                    else -> minOf(nextLt, nextAmp)
                }
                appendTextRange(input, i, nextSpecial)
                i = nextSpecial
            }
        }

        // 关闭尚未正常闭合的样式与链接，容忍不规范 HTML。
        closeAllPending()

        // 裁剪末尾多余空白字符，同时保证已记录的 span/link 范围安全越界保护。
        var endTrim = sb.length
        while (endTrim > 0 && sb[endTrim - 1].isWhitespace()) {
            endTrim--
        }
        val finalText = if (endTrim < sb.length) sb.substring(0, endTrim) else sb.toString()
        return ParseResult(finalText, spans, links)
    }

    private fun parseTag(start: Int): ParsedTag? {
        val len = input.length
        var p = start + 1
        if (p >= len) return null
        val isClosing = input[p] == '/'
        if (isClosing) p++
        if (p >= len || !isAsciiLetter(input[p])) return null

        val nameStart = p
        while (p < len && isAsciiAlphaNum(input[p])) p++
        val name = input.substring(nameStart, p).lowercase()
        val attrsStart = p

        var quote = '\u0000'
        while (p < len) {
            val c = input[p]
            if (quote != '\u0000') {
                if (c == quote) quote = '\u0000'
            } else {
                if (c == '"' || c == '\'') {
                    quote = c
                } else if (c == '>') {
                    break
                }
            }
            p++
        }
        if (p >= len) return null

        var attrsEnd = p
        var isSelfClosing = false
        if (!isClosing && attrsEnd > attrsStart && input[attrsEnd - 1] == '/') {
            isSelfClosing = true
            attrsEnd--
        }
        val rawAttrs = if (attrsEnd > attrsStart) input.substring(attrsStart, attrsEnd) else ""
        return ParsedTag(
            name = name,
            isClosing = isClosing,
            isSelfClosing = isSelfClosing,
            rawAttrs = rawAttrs,
            endIndex = p + 1,
        )
    }

    private fun handleTag(tag: ParsedTag): Int {
        val name = tag.name

        // 静默跳过 script/style/svg 及其全部内部内容。
        if (!tag.isClosing && (name == "script" || name == "style" || name == "svg")) {
            return if (tag.isSelfClosing) tag.endIndex else skipRawElement(name, tag.endIndex)
        }

        // 正在跳过 GitHub 标题锚点 <a> 时，仅维护嵌套深度并丢弃内部内容。
        if (skipAnchorDepth > 0) {
            if (name == "a") {
                if (tag.isClosing) {
                    skipAnchorDepth--
                } else if (!tag.isSelfClosing) {
                    skipAnchorDepth++
                }
            }
            return tag.endIndex
        }

        if (skipPictureDepth > 0) {
            if (name == "picture") {
                if (tag.isClosing) {
                    skipPictureDepth--
                } else if (!tag.isSelfClosing) {
                    skipPictureDepth++
                }
            }
            return tag.endIndex
        }

        if (!tag.isClosing) {
            handleOpenTag(tag)
        } else {
            handleCloseTag(tag)
        }
        return tag.endIndex
    }

    private fun handleOpenTag(tag: ParsedTag) {
        when (tag.name) {
            "img", "source", "wbr", "meta", "link", "col" -> return
            "picture" -> {
                if (!tag.isSelfClosing) skipPictureDepth++
                return
            }
            "a" -> {
                val cls = extractAttr(tag.rawAttrs, "class")
                if (cls != null && hasCssClass(cls, "anchor")) {
                    if (!tag.isSelfClosing) skipAnchorDepth++
                    return
                }
                if (tag.isSelfClosing) return
                val rawHref = extractAttr(tag.rawAttrs, "href")
                val decodedHref = rawHref?.let { decodeAllEntities(it).trim() }
                val resolved = resolveUrl(decodedHref, baseUrl)
                if (resolved != null) {
                    openLinks.add(OpenLink(resolved, -1))
                    hasUnstartedSpan = true
                } else if (!decodedHref.isNullOrEmpty() && decodedHref.startsWith('#')) {
                    // 页内锚点在纯 Text 中无法滚跳转，仅保留链接色但不挂无效点击。
                    pushStyle(HtmlStyleKind.ANCHOR_TEXT_ONLY)
                }
            }
            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
                val kind = when (tag.name) {
                    "h1" -> HtmlStyleKind.HEADING_1
                    "h2" -> HtmlStyleKind.HEADING_2
                    "h3" -> HtmlStyleKind.HEADING_3
                    "h4" -> HtmlStyleKind.HEADING_4
                    else -> HtmlStyleKind.HEADING_5
                }
                headingStack.addLast(kind)
                pushStyle(kind)
            }
            "p" -> {
                if (tableCellDepth > 0) {
                    if (!atLineStart && sb.isNotEmpty()) pendingSpace = true
                } else if (justEmittedListMarker) {
                    // 宽松列表 `<li><p>...</p></li>` 紧跟项目符号，不要提前换行。
                } else {
                    ensureNewlines(if (listItemDepth > 0) 1 else MAX_CONSECUTIVE_NEWLINES)
                }
            }
            "div", "section", "article", "header", "footer", "main", "nav", "aside", "figure", "figcaption" -> {
                if (tableCellDepth > 0) {
                    if (!atLineStart && sb.isNotEmpty()) pendingSpace = true
                } else if (!justEmittedListMarker) {
                    ensureNewlines(1)
                }
            }
            "br" -> {
                emitExplicitNewline()
            }
            "hr" -> {
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
                appendLiteralBlock(HR_TEXT, HtmlStyleKind.DIVIDER)
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
            }
            "ul", "ol" -> {
                val ordered = tag.name == "ol"
                val startNum = if (ordered) {
                    extractAttr(tag.rawAttrs, "start")?.trim()?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                } else {
                    1
                }
                ensureNewlines(if (listStack.isEmpty()) MAX_CONSECUTIVE_NEWLINES else 1)
                listStack.addLast(ListContext(ordered = ordered, nextIndex = startNum))
            }
            "li" -> {
                listItemDepth++
                ensureNewlines(1)
                val depth = listStack.size.coerceAtLeast(1)
                val indent = "  ".repeat(depth - 1)
                val top = listStack.lastOrNull()
                val marker = if (top != null && top.ordered) {
                    "${top.nextIndex++}. "
                } else {
                    when (depth) {
                        1 -> "• "
                        2 -> "◦ "
                        else -> "▪ "
                    }
                }
                emitPendingPrefixes()
                pendingSpace = false
                sb.append(indent)
                val markerStart = sb.length
                sb.append(marker)
                val markerEnd = sb.length
                atLineStart = false
                trailingNewlines = 0
                justEmittedListMarker = true
                canReplaceMarkerWithCheckbox = top == null || !top.ordered
                lastMarkerStart = markerStart
                lastMarkerEnd = markerEnd
            }
            "input" -> {
                val type = extractAttr(tag.rawAttrs, "type")?.trim()?.lowercase()
                if (type == "checkbox") {
                    val checked = hasAttr(tag.rawAttrs, "checked")
                    val checkbox = if (checked) CHECKBOX_CHECKED else CHECKBOX_UNCHECKED
                    if (canReplaceMarkerWithCheckbox && lastMarkerStart >= 0 && lastMarkerEnd == sb.length) {
                        sb.replace(lastMarkerStart, lastMarkerEnd, checkbox)
                        lastMarkerEnd = sb.length
                        canReplaceMarkerWithCheckbox = false
                    } else {
                        emitPendingPrefixes()
                        sb.append(checkbox)
                        atLineStart = false
                        trailingNewlines = 0
                        canReplaceMarkerWithCheckbox = false
                    }
                }
            }
            "details" -> {
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
            }
            "summary" -> {
                ensureNewlines(1)
                pushStyle(HtmlStyleKind.BOLD)
                appendRaw(SUMMARY_PREFIX)
            }
            "table" -> {
                tableDepth++
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
            }
            "tr" -> {
                tableCellIndex = 0
                ensureNewlines(1)
            }
            "th", "td" -> {
                if (tableCellIndex > 0) {
                    emitPendingPrefixes()
                    pendingSpace = false
                    val sepStart = sb.length
                    sb.append(TABLE_SEPARATOR)
                    spans.add(StyledRange(HtmlStyleKind.DIVIDER, sepStart, sb.length))
                    atLineStart = false
                    trailingNewlines = 0
                }
                tableCellIndex++
                tableCellDepth++
                pendingSpace = false
                if (tag.name == "th") {
                    pushStyle(HtmlStyleKind.BOLD)
                }
            }
            "pre" -> {
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
                preDepth++
                pushStyle(HtmlStyleKind.PRE_CODE)
            }
            "code", "kbd", "samp", "var" -> {
                if (preDepth == 0) {
                    pushStyle(HtmlStyleKind.INLINE_CODE)
                }
            }
            "blockquote" -> {
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
                blockquoteDepth++
                needsBlockquotePrefix = true
                pushStyle(HtmlStyleKind.BLOCKQUOTE)
            }
            "strong", "b" -> pushStyle(HtmlStyleKind.BOLD)
            "em", "i", "cite", "dfn" -> pushStyle(HtmlStyleKind.ITALIC)
            "del", "s", "strike" -> pushStyle(HtmlStyleKind.STRIKETHROUGH)
            "u", "ins" -> pushStyle(HtmlStyleKind.UNDERLINE)
        }
    }

    private fun handleCloseTag(tag: ParsedTag) {
        when (tag.name) {
            "a" -> {
                if (openLinks.isNotEmpty()) {
                    closeLink(openLinks.removeAt(openLinks.lastIndex))
                } else {
                    popStyle(HtmlStyleKind.ANCHOR_TEXT_ONLY)
                }
            }
            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                val expected = headingStack.removeLastOrNull()
                if (expected != null) {
                    popStyle(expected)
                }
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
            }
            "p" -> {
                if (tableCellDepth > 0) {
                    if (!atLineStart && sb.isNotEmpty()) pendingSpace = true
                } else {
                    ensureNewlines(if (listItemDepth > 0) 1 else MAX_CONSECUTIVE_NEWLINES)
                }
            }
            "div", "section", "article", "header", "footer", "main", "nav", "aside", "figure", "figcaption" -> {
                if (tableCellDepth > 0) {
                    if (!atLineStart && sb.isNotEmpty()) pendingSpace = true
                } else {
                    ensureNewlines(1)
                }
            }
            "ul", "ol" -> {
                listStack.removeLastOrNull()
                ensureNewlines(if (listStack.isEmpty()) MAX_CONSECUTIVE_NEWLINES else 1)
            }
            "li" -> {
                if (listItemDepth > 0) listItemDepth--
                justEmittedListMarker = false
                canReplaceMarkerWithCheckbox = false
                ensureNewlines(1)
            }
            "details" -> {
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
            }
            "summary" -> {
                popStyle(HtmlStyleKind.BOLD)
                ensureNewlines(1)
            }
            "table" -> {
                if (tableDepth > 0) tableDepth--
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
            }
            "tr" -> {
                tableCellIndex = 0
                ensureNewlines(1)
            }
            "th" -> {
                popStyle(HtmlStyleKind.BOLD)
                if (tableCellDepth > 0) tableCellDepth--
                pendingSpace = false
            }
            "td" -> {
                if (tableCellDepth > 0) tableCellDepth--
                pendingSpace = false
            }
            "pre" -> {
                if (preDepth > 0) {
                    // 去除代码块末尾多余的单个换行，避免背景色多出一行空白。
                    if (sb.isNotEmpty() && sb[sb.length - 1] == '\n') {
                        sb.deleteCharAt(sb.length - 1)
                        trailingNewlines = countTrailingNewlines()
                        atLineStart = sb.isEmpty() || sb[sb.length - 1] == '\n'
                    }
                    popStyle(HtmlStyleKind.PRE_CODE)
                    preDepth--
                    ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
                }
            }
            "code", "kbd", "samp", "var" -> {
                if (preDepth == 0) {
                    popStyle(HtmlStyleKind.INLINE_CODE)
                }
            }
            "blockquote" -> {
                popStyle(HtmlStyleKind.BLOCKQUOTE)
                if (blockquoteDepth > 0) blockquoteDepth--
                needsBlockquotePrefix = blockquoteDepth > 0
                ensureNewlines(MAX_CONSECUTIVE_NEWLINES)
            }
            "strong", "b" -> popStyle(HtmlStyleKind.BOLD)
            "em", "i", "cite", "dfn" -> popStyle(HtmlStyleKind.ITALIC)
            "del", "s", "strike" -> popStyle(HtmlStyleKind.STRIKETHROUGH)
            "u", "ins" -> popStyle(HtmlStyleKind.UNDERLINE)
        }
    }

    private fun pushStyle(kind: HtmlStyleKind) {
        openStyles.add(OpenStyle(kind, -1))
        hasUnstartedSpan = true
    }

    private fun popStyle(kind: HtmlStyleKind) {
        for (idx in openStyles.lastIndex downTo 0) {
            val entry = openStyles[idx]
            if (entry.kind == kind) {
                openStyles.removeAt(idx)
                closeStyle(entry)
                return
            }
        }
    }

    private fun closeStyle(entry: OpenStyle) {
        if (entry.start >= 0 && entry.start < sb.length) {
            spans.add(StyledRange(entry.kind, entry.start, sb.length))
        }
    }

    private fun closeLink(entry: OpenLink) {
        if (entry.start >= 0 && entry.start < sb.length) {
            links.add(LinkRange(entry.url, entry.start, sb.length))
        }
    }

    private fun closeAllPending() {
        for (i in openStyles.lastIndex downTo 0) {
            closeStyle(openStyles[i])
        }
        openStyles.clear()
        for (i in openLinks.lastIndex downTo 0) {
            closeLink(openLinks[i])
        }
        openLinks.clear()
    }

    private fun activatePendingSpans() {
        if (!hasUnstartedSpan) return
        val pos = sb.length
        for (i in 0 until openStyles.size) {
            if (openStyles[i].start < 0) openStyles[i].start = pos
        }
        for (i in 0 until openLinks.size) {
            if (openLinks[i].start < 0) openLinks[i].start = pos
        }
        hasUnstartedSpan = false
    }

    private fun emitPendingPrefixes() {
        if (needsBlockquotePrefix && blockquoteDepth > 0 && atLineStart) {
            val bar = BLOCKQUOTE_PREFIX.repeat(blockquoteDepth)
            val start = sb.length
            sb.append(bar)
            spans.add(StyledRange(HtmlStyleKind.BLOCKQUOTE, start, sb.length))
            needsBlockquotePrefix = false
            atLineStart = false
            trailingNewlines = 0
        }
    }

    private fun appendText(text: String) {
        if (text.isEmpty() || skipAnchorDepth > 0 || skipPictureDepth > 0) return
        appendTextRange(text, 0, text.length)
    }

    private fun appendTextRange(src: CharSequence, start: Int, end: Int) {
        if (start >= end || skipAnchorDepth > 0 || skipPictureDepth > 0) return
        // 表格行内、单元格外（如 <tr> 与 <th> 之间）的 HTML 缩进空白直接丢弃。
        if (tableDepth > 0 && tableCellDepth == 0 && preDepth == 0) {
            var allBlank = true
            for (k in start until end) {
                if (!src[k].isHtmlWhitespace()) {
                    allBlank = false
                    break
                }
            }
            if (allBlank) return
        }

        if (preDepth > 0) {
            appendPreRange(src, start, end)
            return
        }

        var i = start
        while (i < end) {
            val c = src[i]
            if (c.isHtmlWhitespace()) {
                if (!atLineStart && sb.isNotEmpty()) {
                    pendingSpace = true
                }
            } else {
                if (pendingSpace && !atLineStart) {
                    if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') {
                        sb.append(' ')
                    }
                    pendingSpace = false
                }
                emitPendingPrefixes()
                activatePendingSpans()
                sb.append(c)
                atLineStart = false
                trailingNewlines = 0
                justEmittedListMarker = false
                canReplaceMarkerWithCheckbox = false
            }
            i++
        }
    }

    private fun appendPreRange(src: CharSequence, start: Int, end: Int) {
        var i = start
        while (i < end) {
            val c = src[i]
            if (c == '\r') {
                if (i + 1 < end && src[i + 1] == '\n') i++
                activatePendingSpans()
                sb.append('\n')
                atLineStart = true
                trailingNewlines++
            } else if (c == '\n') {
                activatePendingSpans()
                sb.append('\n')
                atLineStart = true
                trailingNewlines++
            } else {
                activatePendingSpans()
                sb.append(c)
                atLineStart = false
                trailingNewlines = 0
                justEmittedListMarker = false
                canReplaceMarkerWithCheckbox = false
            }
            i++
        }
    }

    private fun appendRaw(text: String) {
        if (text.isEmpty()) return
        emitPendingPrefixes()
        pendingSpace = false
        activatePendingSpans()
        sb.append(text)
        atLineStart = false
        trailingNewlines = 0
        justEmittedListMarker = false
        canReplaceMarkerWithCheckbox = false
    }

    private fun appendLiteralBlock(text: String, kind: HtmlStyleKind) {
        emitPendingPrefixes()
        pendingSpace = false
        val start = sb.length
        sb.append(text)
        spans.add(StyledRange(kind, start, sb.length))
        atLineStart = false
        trailingNewlines = 0
        justEmittedListMarker = false
        canReplaceMarkerWithCheckbox = false
    }

    private fun emitExplicitNewline() {
        if (sb.isEmpty()) return
        pendingSpace = false
        justEmittedListMarker = false
        canReplaceMarkerWithCheckbox = false
        if (trailingNewlines < MAX_CONSECUTIVE_NEWLINES) {
            sb.append('\n')
            trailingNewlines++
            atLineStart = true
            if (blockquoteDepth > 0) needsBlockquotePrefix = true
        }
    }

    private fun ensureNewlines(count: Int) {
        pendingSpace = false
        justEmittedListMarker = false
        canReplaceMarkerWithCheckbox = false
        if (sb.isEmpty()) return
        val target = count.coerceAtMost(MAX_CONSECUTIVE_NEWLINES)
        while (trailingNewlines < target) {
            sb.append('\n')
            trailingNewlines++
        }
        if (trailingNewlines > 0) {
            atLineStart = true
            if (blockquoteDepth > 0) needsBlockquotePrefix = true
        }
    }

    private fun countTrailingNewlines(): Int {
        var count = 0
        var idx = sb.length - 1
        while (idx >= 0 && sb[idx] == '\n') {
            count++
            idx--
        }
        return count
    }

    private fun skipRawElement(tagName: String, fromIndex: Int): Int {
        val len = input.length
        var depth = 1
        var i = fromIndex
        while (i < len) {
            val lt = input.indexOf('<', i)
            if (lt < 0) return len
            if (input.startsWith("<!--", lt)) {
                val endComment = input.indexOf("-->", lt + 4)
                i = if (endComment >= 0) endComment + 3 else len
                continue
            }
            var p = lt + 1
            if (p >= len) return len
            val closing = input[p] == '/'
            if (closing) p++
            val nameStart = p
            while (p < len && isAsciiAlphaNum(input[p])) p++
            val found = input.substring(nameStart, p)
            if (found.equals(tagName, ignoreCase = true)) {
                val gt = input.indexOf('>', p)
                if (gt < 0) return len
                val selfClosing = !closing && gt > p && input[gt - 1] == '/'
                if (closing) {
                    depth--
                    if (depth <= 0) return gt + 1
                } else if (!selfClosing && tagName == "svg") {
                    depth++
                }
                i = gt + 1
            } else {
                i = lt + 1
            }
        }
        return len
    }

    private fun decodeEntity(ampIndex: Int): Pair<String?, Int> {
        val maxEnd = (ampIndex + MAX_ENTITY_SCAN_LEN).coerceAtMost(input.length)
        var semi = -1
        for (i in ampIndex + 1 until maxEnd) {
            val c = input[i]
            if (c == ';') {
                semi = i
                break
            }
            if (c == '&' || c == '<' || c.isHtmlWhitespace()) {
                break
            }
        }
        if (semi <= ampIndex + 1) return null to (ampIndex + 1)
        val body = input.substring(ampIndex + 1, semi)
        val decoded = decodeEntityBody(body) ?: return null to (ampIndex + 1)
        return decoded to (semi + 1)
    }

    private fun decodeAllEntities(value: String): String {
        if (value.indexOf('&') < 0) return value
        val out = StringBuilder(value.length)
        var i = 0
        val len = value.length
        while (i < len) {
            if (value[i] == '&') {
                val maxEnd = (i + MAX_ENTITY_SCAN_LEN).coerceAtMost(len)
                var semi = -1
                for (j in i + 1 until maxEnd) {
                    val c = value[j]
                    if (c == ';') {
                        semi = j
                        break
                    }
                    if (c == '&' || c == '<' || c.isHtmlWhitespace()) break
                }
                if (semi > i + 1) {
                    val decoded = decodeEntityBody(value.substring(i + 1, semi))
                    if (decoded != null) {
                        out.append(decoded)
                        i = semi + 1
                        continue
                    }
                }
            }
            out.append(value[i])
            i++
        }
        return out.toString()
    }

    private fun decodeEntityBody(body: String): String? {
        if (body.isEmpty()) return null
        if (body[0] == '#') {
            if (body.length < 2) return null
            val codePoint = if (body[1] == 'x' || body[1] == 'X') {
                body.substring(2).toIntOrNull(16)
            } else {
                body.substring(1).toIntOrNull(10)
            } ?: return null
            if (!Character.isValidCodePoint(codePoint)) return null
            return String(Character.toChars(codePoint))
        }
        return NAMED_ENTITIES[body] ?: NAMED_ENTITIES[body.lowercase()]
    }
}

private fun extractAttr(rawAttrs: String, targetName: String): String? {
    val len = rawAttrs.length
    var i = 0
    while (i < len) {
        while (i < len && rawAttrs[i].isHtmlWhitespace()) i++
        if (i >= len) return null
        val nameStart = i
        while (i < len && rawAttrs[i] != '=' && !rawAttrs[i].isHtmlWhitespace()) i++
        val name = rawAttrs.substring(nameStart, i)
        while (i < len && rawAttrs[i].isHtmlWhitespace()) i++
        if (i >= len || rawAttrs[i] != '=') {
            if (name.equals(targetName, ignoreCase = true)) return ""
            continue
        }
        i++ // 跳过 '='
        while (i < len && rawAttrs[i].isHtmlWhitespace()) i++
        if (i >= len) return if (name.equals(targetName, ignoreCase = true)) "" else null
        val value: String
        val first = rawAttrs[i]
        if (first == '"' || first == '\'') {
            i++
            val valStart = i
            while (i < len && rawAttrs[i] != first) i++
            value = rawAttrs.substring(valStart, i)
            if (i < len) i++
        } else {
            val valStart = i
            while (i < len && !rawAttrs[i].isHtmlWhitespace()) i++
            value = rawAttrs.substring(valStart, i)
        }
        if (name.equals(targetName, ignoreCase = true)) return value
    }
    return null
}

private fun hasAttr(rawAttrs: String, targetName: String): Boolean {
    return extractAttr(rawAttrs, targetName) != null
}

private fun hasCssClass(classValue: String, target: String): Boolean {
    var start = 0
    val len = classValue.length
    while (start < len) {
        while (start < len && classValue[start].isHtmlWhitespace()) start++
        var end = start
        while (end < len && !classValue[end].isHtmlWhitespace()) end++
        if (end > start && classValue.regionMatches(start, target, 0, target.length, ignoreCase = true) && end - start == target.length) {
            return true
        }
        start = end
    }
    return false
}

private fun resolveUrl(rawHref: String?, baseUrl: String?): String? {
    if (rawHref.isNullOrBlank()) return null
    if (rawHref.startsWith('#')) return null
    if (rawHref.startsWith("http://", ignoreCase = true) ||
        rawHref.startsWith("https://", ignoreCase = true)
    ) {
        return rawHref
    }
    if (rawHref.startsWith("//")) {
        return "https:$rawHref"
    }
    // 跳过 mailto/javascript/data 等非网页协议。
    val colonIdx = rawHref.indexOf(':')
    val slashIdx = rawHref.indexOf('/')
    if (colonIdx > 0 && (slashIdx < 0 || colonIdx < slashIdx)) {
        return null
    }
    val base = baseUrl?.trim()?.takeIf {
        it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
    } ?: return null

    return if (rawHref.startsWith('/')) {
        val schemeEnd = base.indexOf("://") + 3
        val pathStart = base.indexOf('/', schemeEnd)
        val origin = if (pathStart >= 0) base.substring(0, pathStart) else base
        origin + rawHref
    } else {
        "${base.trimEnd('/')}/${rawHref.removePrefix("./")}"
    }
}

private fun Char.isHtmlWhitespace(): Boolean =
    this == ' ' || this == '\t' || this == '\n' || this == '\r' || this == '\u000C'

private fun isAsciiLetter(c: Char): Boolean = (c in 'a'..'z') || (c in 'A'..'Z')

private fun isAsciiAlphaNum(c: Char): Boolean = isAsciiLetter(c) || (c in '0'..'9')
