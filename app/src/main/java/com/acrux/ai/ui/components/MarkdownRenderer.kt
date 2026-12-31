package com.acrux.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.R
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.MonoCodeStyle

sealed class MarkdownBlock {
  data class Heading(val level: Int, val text: String) : MarkdownBlock()
  data class Paragraph(val text: String) : MarkdownBlock()
  data class BulletList(val items: List<String>) : MarkdownBlock()
  data class NumberedList(val items: List<Pair<String, String>>) : MarkdownBlock()
  data class Quote(val text: String) : MarkdownBlock()
  data class CodeBlock(
    val language: String,
    val code: String,
    val isUnclosed: Boolean = false,
  ) : MarkdownBlock()
  data class MathBlock(val latex: String) : MarkdownBlock()
  data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock()
  data object Divider : MarkdownBlock()
}

/**
 * Parses Markdown into structured blocks, explicitly handling **unclosed fenced code blocks**
 * mid-stream so code renders inside a crisp monospace card while tokens are still arriving.
 */
fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
  if (raw.isEmpty()) return emptyList()
  val lines = raw.replace("\r\n", "\n").split("\n")
  val blocks = mutableListOf<MarkdownBlock>()
  var i = 0

  while (i < lines.size) {
    val line = lines[i]
    val trimmed = line.trim()

    if (trimmed.isEmpty()) {
      i++
      continue
    }

    // Fenced code block (complete OR still streaming / unclosed)
    if (trimmed.startsWith("```")) {
      val lang = trimmed.removePrefix("```").trim()
      val codeLines = mutableListOf<String>()
      i++
      var closed = false
      while (i < lines.size) {
        if (lines[i].trim().startsWith("```")) {
          closed = true
          i++
          break
        }
        codeLines.add(lines[i])
        i++
      }
      blocks.add(
        MarkdownBlock.CodeBlock(
          language = lang,
          code = codeLines.joinToString("\n"),
          isUnclosed = !closed,
        )
      )
      continue
    }

    // Display math block: \[ ... \] or $$ ... $$ (single-line, multi-line, or streaming/unclosed)
    if (trimmed.startsWith("$$")) {
      val afterOpen = trimmed.removePrefix("$$")
      if (afterOpen.contains("$$")) {
        val expr = afterOpen.substringBefore("$$").trim()
        if (expr.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(expr))
        i++
      } else {
        val mathLines = mutableListOf<String>()
        if (afterOpen.isNotBlank()) mathLines.add(afterOpen.trim())
        i++
        while (i < lines.size) {
          val cur = lines[i].trim()
          if (cur.contains("$$")) {
            val beforeClose = cur.substringBefore("$$").trim()
            if (beforeClose.isNotEmpty()) mathLines.add(beforeClose)
            i++
            break
          }
          mathLines.add(cur)
          i++
        }
        val expr = mathLines.joinToString(" ").trim()
        if (expr.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(expr))
      }
      continue
    }
    if (trimmed.startsWith("\\[")) {
      val afterOpen = trimmed.removePrefix("\\[")
      if (afterOpen.contains("\\]")) {
        val expr = afterOpen.substringBefore("\\]").trim()
        if (expr.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(expr))
        i++
      } else {
        val mathLines = mutableListOf<String>()
        if (afterOpen.isNotBlank()) mathLines.add(afterOpen.trim())
        i++
        while (i < lines.size) {
          val cur = lines[i].trim()
          if (cur.contains("\\]")) {
            val beforeClose = cur.substringBefore("\\]").trim()
            if (beforeClose.isNotEmpty()) mathLines.add(beforeClose)
            i++
            break
          }
          mathLines.add(cur)
          i++
        }
        val expr = mathLines.joinToString(" ").trim()
        if (expr.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(expr))
      }
      continue
    }

    // Horizontal rule
    if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
      blocks.add(MarkdownBlock.Divider)
      i++
      continue
    }

    // Heading
    val headingMatch = HEADING_REGEX.find(trimmed)
    if (headingMatch != null) {
      val level = headingMatch.groupValues[1].length
      blocks.add(MarkdownBlock.Heading(level, headingMatch.groupValues[2].trim()))
      i++
      continue
    }

    // Blockquote
    if (trimmed.startsWith(">")) {
      val quoteLines = mutableListOf<String>()
      while (i < lines.size && lines[i].trim().startsWith(">")) {
        quoteLines.add(lines[i].trim().removePrefix(">").trim())
        i++
      }
      blocks.add(MarkdownBlock.Quote(quoteLines.joinToString("\n")))
      continue
    }

    // Markdown table
    if (trimmed.startsWith("|") && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1].trim())) {
      val headers = splitTableRow(trimmed)
      i += 2
      val rows = mutableListOf<List<String>>()
      while (i < lines.size && lines[i].trim().startsWith("|")) {
        rows.add(splitTableRow(lines[i].trim()))
        i++
      }
      blocks.add(MarkdownBlock.Table(headers, rows))
      continue
    }

    // Bullet list
    if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")) {
      val items = mutableListOf<String>()
      while (i < lines.size) {
        val t = lines[i].trim()
        if (t.startsWith("- ") || t.startsWith("* ") || t.startsWith("• ")) {
          items.add(t.drop(2).trim())
          i++
        } else {
          break
        }
      }
      blocks.add(MarkdownBlock.BulletList(items))
      continue
    }

    // Numbered list
    if (NUMBERED_LIST_REGEX.matches(trimmed)) {
      val items = mutableListOf<Pair<String, String>>()
      while (i < lines.size) {
        val m = NUMBERED_LIST_REGEX.find(lines[i].trim()) ?: break
        items.add(m.groupValues[1] to m.groupValues[2].trim())
        i++
      }
      blocks.add(MarkdownBlock.NumberedList(items))
      continue
    }

    // Paragraph
    val paraLines = mutableListOf<String>()
    while (i < lines.size) {
      val t = lines[i].trim()
      if (t.isEmpty() || t.startsWith("```") || t.startsWith("$$") || t.startsWith("\\[") ||
        t.startsWith("#") || t.startsWith(">") || t.startsWith("- ") || t.startsWith("* ") ||
        NUMBERED_LIST_REGEX.matches(t)
      ) {
        break
      }
      paraLines.add(lines[i])
      i++
    }
    if (paraLines.isNotEmpty()) {
      blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString("\n").trim()))
    } else {
      i++
    }
  }
  return blocks
}

private val HEADING_REGEX = Regex("^(#{1,4})\\s+(.*)")
private val TABLE_SEP_REGEX = Regex("^\\|?[\\s:|-]+\\|?$")
private val NUMBERED_LIST_REGEX = Regex("^(\\d+\\.)\\s+(.*)")
private val INLINE_TOKEN_REGEX = Regex("(`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*]+\\*)")

private fun splitTableRow(line: String): List<String> =
  line.trim().trim('|').split('|').map { it.trim() }

@Composable
fun MarkdownMessageContent(
  text: String,
  onCopyCode: (String) -> Unit,
  modifier: Modifier = Modifier,
  isStreaming: Boolean = false,
) {
  val blocks = remember(text) { parseMarkdownBlocks(text) }
  val tokens = AurenThemeTokens.colors
  val codeBg = tokens.codeBackground
  val textColor = MaterialTheme.colorScheme.onSurface
  val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    blocks.forEach { block ->
      when (block) {
        is MarkdownBlock.Heading -> {
          val style =
            when (block.level) {
              1 -> MaterialTheme.typography.titleLarge
              2 -> MaterialTheme.typography.titleMedium
              else -> MaterialTheme.typography.titleSmall
            }
          Text(
            text = formatInlineMarkdown(block.text, codeBg, textColor),
            style = style.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
          )
        }
        is MarkdownBlock.Paragraph -> {
          RichMathText(
            text = block.text,
            codeBg = codeBg,
            baseColor = textColor,
            textStyle = MaterialTheme.typography.bodyLarge,
            formatPlainSegment = ::formatInlineMarkdown,
          )
        }
        is MarkdownBlock.BulletList -> {
          Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            block.items.forEach { item ->
              Row(modifier = Modifier.fillMaxWidth()) {
                Text("•", style = MaterialTheme.typography.bodyLarge, color = tokens.mutedText, modifier = Modifier.width(16.dp))
                RichMathText(
                  text = item,
                  codeBg = codeBg,
                  baseColor = textColor,
                  textStyle = MaterialTheme.typography.bodyLarge,
                  modifier = Modifier.weight(1f),
                  formatPlainSegment = ::formatInlineMarkdown,
                )
              }
            }
          }
        }
        is MarkdownBlock.NumberedList -> {
          Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            block.items.forEach { (num, item) ->
              Row(modifier = Modifier.fillMaxWidth()) {
                Text(num, style = MaterialTheme.typography.bodyMedium, color = tokens.mutedText, modifier = Modifier.width(24.dp))
                RichMathText(
                  text = item,
                  codeBg = codeBg,
                  baseColor = textColor,
                  textStyle = MaterialTheme.typography.bodyLarge,
                  modifier = Modifier.weight(1f),
                  formatPlainSegment = ::formatInlineMarkdown,
                )
              }
            }
          }
        }
        is MarkdownBlock.Quote -> {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(tokens.cardSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Box(
              modifier = Modifier.width(2.dp).height(18.dp).background(tokens.border)
            )
            Spacer(Modifier.width(10.dp))
            RichMathText(
              text = block.text,
              codeBg = codeBg,
              baseColor = secondaryColor,
              textStyle = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
              formatPlainSegment = ::formatInlineMarkdown,
            )
          }
        }
        is MarkdownBlock.CodeBlock -> {
          CodeBlockCard(
            language = block.language,
            code = block.code,
            isStreamingFence = isStreaming && block.isUnclosed,
            onCopy = { onCopyCode(block.code) },
          )
        }
        is MarkdownBlock.MathBlock -> {
          DisplayMathBlock(
            latex = block.latex,
            baseColor = textColor,
            textStyle = MaterialTheme.typography.bodyLarge,
          )
        }
        is MarkdownBlock.Table -> {
          MarkdownTableCard(headers = block.headers, rows = block.rows)
        }
        is MarkdownBlock.Divider -> {
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
        }
      }
    }
  }
}

@Composable
private fun CodeBlockCard(
  language: String,
  code: String,
  isStreamingFence: Boolean,
  onCopy: () -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  var wordWrap by remember { mutableStateOf(false) }
  var showLineNumbers by remember { mutableStateOf(false) }
  val codeLines = remember(code) { code.split("\n") }
  val lineNumWidth = remember(codeLines.size) { (codeLines.size.toString().length * 9 + 10).coerceAtLeast(24).dp }
  val highlighted =
    remember(code, language, tokens.isDark) {
      highlightCode(
        code = code,
        language = language,
        colors = tokens,
      )
    }
  val highlightedLines =
    remember(codeLines, language, tokens.isDark) {
      codeLines.map { line -> highlightCode(line, language, tokens) }
    }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(10.dp),
    color = tokens.codeBackground,
    border = BorderStroke(1.dp, tokens.border),
  ) {
    Column {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(tokens.codeHeader)
            .padding(start = 12.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = language.ifBlank { "code" }.lowercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (isStreamingFence) {
            Text(
              text = "writing…",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
              color = tokens.codeAccent,
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { showLineNumbers = !showLineNumbers },
            modifier = Modifier.testTag("code_toggle_lines"),
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_format_list_numbered),
              contentDescription = if (showLineNumbers) "Hide line numbers" else "Show line numbers",
              modifier = Modifier.size(16.dp),
              tint = if (showLineNumbers) MaterialTheme.colorScheme.primary else tokens.mutedText,
            )
          }
          IconButton(
            onClick = { wordWrap = !wordWrap },
            modifier = Modifier.testTag("code_toggle_wrap"),
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_wrap_text),
              contentDescription = if (wordWrap) "Disable word wrap" else "Enable word wrap",
              modifier = Modifier.size(16.dp),
              tint = if (wordWrap) MaterialTheme.colorScheme.primary else tokens.mutedText,
            )
          }
          IconButton(
            onClick = onCopy,
            modifier = Modifier.testTag("code_copy_button"),
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_content_copy),
              contentDescription = "Copy code",
              modifier = Modifier.size(15.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      if (showLineNumbers && wordWrap) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 11.dp),
        ) {
          highlightedLines.forEachIndexed { idx, lineText ->
            Row(modifier = Modifier.fillMaxWidth()) {
              Text(
                text = "${idx + 1}",
                style = MonoCodeStyle.copy(textAlign = TextAlign.End),
                color = tokens.mutedText,
                modifier = Modifier.width(lineNumWidth).padding(end = 10.dp),
              )
              Text(
                text = lineText,
                style = MonoCodeStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      } else if (showLineNumbers) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
        ) {
          Column(modifier = Modifier.padding(start = 10.dp, end = 8.dp)) {
            codeLines.indices.forEach { idx ->
              Text(
                text = "${idx + 1}",
                style = MonoCodeStyle.copy(textAlign = TextAlign.End),
                color = tokens.mutedText,
                modifier = Modifier.width(lineNumWidth),
              )
            }
          }
          Box(
            modifier =
              Modifier.weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(end = 12.dp)
          ) {
            Text(
              text = highlighted,
              style = MonoCodeStyle,
              color = MaterialTheme.colorScheme.onSurface,
              softWrap = false,
            )
          }
        }
      } else if (wordWrap) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
          Text(
            text = highlighted,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = true,
          )
        }
      } else {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
          Text(
            text = highlighted,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = false,
          )
        }
      }
    }
  }
}

@Composable
private fun MarkdownTableCard(headers: List<String>, rows: List<List<String>>) {
  val tokens = AurenThemeTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(10.dp),
    color = tokens.cardSurface,
    border = BorderStroke(1.dp, tokens.border),
  ) {
    Column(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp)) {
      Row(modifier = Modifier.padding(bottom = 6.dp)) {
        headers.forEach { cell ->
          Text(
            text = cell,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(120.dp).padding(horizontal = 6.dp),
          )
        }
      }
      HorizontalDivider(color = tokens.border, thickness = 1.dp)
      rows.forEach { row ->
        Row(modifier = Modifier.padding(vertical = 6.dp)) {
          row.forEach { cell ->
            Text(
              text = cell,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.width(120.dp).padding(horizontal = 6.dp),
            )
          }
        }
      }
    }
  }
}

internal fun formatInlineMarkdown(text: String, codeBg: Color, baseColor: Color): AnnotatedString =
  buildAnnotatedString {
    var last = 0
    for (match in INLINE_TOKEN_REGEX.findAll(text)) {
      if (match.range.first > last) {
        appendInlineTextWithMath(text.substring(last, match.range.first), baseColor)
      }
      val value = match.value
      when {
        value.startsWith("`") -> {
          withStyle(
            SpanStyle(
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 13.sp,
              background = codeBg,
              color = baseColor,
            )
          ) {
            append(value.removeSurrounding("`"))
          }
        }
        value.startsWith("**") -> {
          withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
            appendInlineTextWithMath(value.removeSurrounding("**"), baseColor)
          }
        }
        value.startsWith("*") -> {
          withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
            appendInlineTextWithMath(value.removeSurrounding("*"), baseColor)
          }
        }
      }
      last = match.range.last + 1
    }
    if (last < text.length) appendInlineTextWithMath(text.substring(last), baseColor)
  }

private fun AnnotatedString.Builder.appendInlineTextWithMath(segment: String, baseColor: Color) {
  if (!containsMathSyntax(segment)) {
    append(segment)
    return
  }
  val parts = splitInlineMathSegments(segment)
  parts.forEach { part ->
    when (part) {
      is ProseMathSegment.Plain -> append(part.text)
      is ProseMathSegment.Math -> appendMathAtoms(parseLatexToAtoms(part.rawLatex), baseColor)
    }
  }
}
