package com.acrux.ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.ui.theme.AurenThemeTokens

/**
 * Pure-Kotlin LaTeX → visual math parser & Compose renderers.
 *
 * Supports:
 * - Inline math: \( ... \) and $ ... $
 * - Display math: \[ ... \] and $$ ... $$
 * - Stacked visual fractions: \frac{num}{den} (including nested braces)
 * - Greek letters, operators, relations, arrows, sqrt, text, superscripts, and subscripts
 * - Safe handling of partial/unclosed streaming tokens
 */
sealed class MathAtom {
  data class TextRun(val text: String, val isMath: Boolean = false) : MathAtom()
  data class Fraction(val numerator: List<MathAtom>, val denominator: List<MathAtom>) : MathAtom()
  data class Script(val text: String, val isSuperscript: Boolean) : MathAtom()
}

private val LATEX_SYMBOLS =
  mapOf(
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
    "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
    "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
    "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
    "pi" to "π", "rho" to "ρ", "sigma" to "σ", "tau" to "τ",
    "upsilon" to "υ", "phi" to "φ", "varphi" to "ϕ", "chi" to "χ",
    "psi" to "ψ", "omega" to "ω",
    "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
    "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
    "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
    "cdot" to "·", "times" to "×", "div" to "÷", "pm" to "±", "mp" to "∓",
    "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
    "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡", "sim" to "∼",
    "propto" to "∝", "infty" to "∞", "partial" to "∂", "nabla" to "∇",
    "sum" to "∑", "prod" to "∏", "int" to "∫", "iint" to "∬", "oint" to "∮",
    "in" to "∈", "notin" to "∉", "subset" to "⊂", "subseteq" to "⊆",
    "supset" to "⊃", "supseteq" to "⊇", "cup" to "∪", "cap" to "∩",
    "emptyset" to "∅", "varnothing" to "∅", "forall" to "∀", "exists" to "∃",
    "neg" to "¬", "land" to "∧", "lor" to "∨",
    "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "leftrightarrow" to "↔",
    "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔",
    "implies" to "⟹", "iff" to "⟺", "mapsto" to "↦",
    "cdots" to "⋯", "ldots" to "…", "dots" to "…", "vdots" to "⋮",
    "degree" to "°", "angle" to "∠", "perp" to "⊥", "parallel" to "∥",
    "lfloor" to "⌊", "rfloor" to "⌋", "lceil" to "⌈", "rceil" to "⌉",
    "quad" to "  ", "qquad" to "    ", "," to " ", ";" to " ", "!" to "",
    "{" to "{", "}" to "}", "%" to "%", "_" to "_",
    "sin" to "sin", "cos" to "cos", "tan" to "tan", "cot" to "cot",
    "sec" to "sec", "csc" to "csc", "log" to "log", "ln" to "ln",
    "exp" to "exp", "lim" to "lim", "min" to "min", "max" to "max",
    "mod" to "mod", "det" to "det",
  )

private val SUPERSCRIPT_MAP =
  mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
    '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
    'n' to 'ⁿ', 'i' to 'ⁱ',
  )

private val SUBSCRIPT_MAP =
  mapOf(
    '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
    '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
    '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
    'a' to 'ₐ', 'e' to 'ₑ', 'i' to 'ᵢ', 'j' to 'ⱼ', 'k' to 'ₖ',
    'n' to 'ₙ', 'o' to 'ₒ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ', 'x' to 'ₓ',
  )

internal fun containsMathSyntax(text: String): Boolean =
  text.contains("\\(") ||
    text.contains("\\[") ||
    text.contains("$$") ||
    text.contains("\\frac") ||
    text.contains("\\sqrt") ||
    INLINE_DOLLAR_MATH_REGEX.containsMatchIn(text) ||
    BARE_LATEX_CMD_REGEX.containsMatchIn(text)

internal fun containsFractionSyntax(text: String): Boolean = text.contains("\\frac")

private val INLINE_DOLLAR_MATH_REGEX =
  Regex("""(?<!\$)\$(?!\s|\$)([^$\n]+?)(?<!\s|\$)\$(?!\$)""")

private val BARE_LATEX_CMD_REGEX =
  Regex("""\\(epsilon|alpha|beta|gamma|delta|theta|lambda|sigma|omega|pi|mu|cdot|times|geq|leq|neq|approx|infty|pm|sqrt|to|rightarrow|Rightarrow|sum|int)\b""")

private fun readBracedGroup(src: String, startIndex: Int): Pair<String, Int>? {
  var i = startIndex
  while (i < src.length && src[i] == ' ') i++
  if (i >= src.length) return null
  if (src[i] != '{') {
    return src[i].toString() to (i + 1)
  }
  var depth = 0
  val contentStart = i + 1
  while (i < src.length) {
    val c = src[i]
    if (c == '\\' && i + 1 < src.length) {
      i += 2
      continue
    }
    if (c == '{') depth++
    else if (c == '}') {
      depth--
      if (depth == 0) {
        return src.substring(contentStart, i) to (i + 1)
      }
    }
    i++
  }
  // Unclosed brace while streaming: return what we have so far
  return src.substring(contentStart) to src.length
}

/**
 * Parses a LaTeX math expression (without outer delimiters) into structured [MathAtom]s.
 */
internal fun parseLatexToAtoms(rawMath: String): List<MathAtom> {
  val src = rawMath.trim()
  if (src.isEmpty()) return emptyList()
  val atoms = mutableListOf<MathAtom>()
  val buffer = StringBuilder()
  var i = 0

  fun flushBuffer() {
    if (buffer.isNotEmpty()) {
      atoms.add(MathAtom.TextRun(buffer.toString(), isMath = true))
      buffer.setLength(0)
    }
  }

  while (i < src.length) {
    val ch = src[i]
    if (ch == '\\') {
      if (i + 1 >= src.length) {
        // Trailing partial backslash during streaming — omit cleanly
        break
      }
      val next = src[i + 1]
      if (next.isLetter()) {
        val cmdStart = i + 1
        var cmdEnd = cmdStart
        while (cmdEnd < src.length && src[cmdEnd].isLetter()) cmdEnd++
        val cmd = src.substring(cmdStart, cmdEnd)
        i = cmdEnd

        when (cmd) {
          "frac", "dfrac", "tfrac" -> {
            val num = readBracedGroup(src, i)
            if (num != null) {
              val den = readBracedGroup(src, num.second)
              if (den != null) {
                flushBuffer()
                atoms.add(
                  MathAtom.Fraction(
                    numerator = parseLatexToAtoms(num.first),
                    denominator = parseLatexToAtoms(den.first),
                  )
                )
                i = den.second
              } else {
                buffer.append(renderLatexInlineToPlainText(num.first)).append(" / …")
                i = num.second
              }
            }
          }
          "sqrt" -> {
            val arg = readBracedGroup(src, i)
            if (arg != null) {
              val inner = renderLatexInlineToPlainText(arg.first)
              if (inner.length == 1) buffer.append("√").append(inner)
              else buffer.append("√(").append(inner).append(")")
              i = arg.second
            } else {
              buffer.append("√")
            }
          }
          "text", "textrm", "mathrm", "mathbf", "mathit", "operatorname" -> {
            val arg = readBracedGroup(src, i)
            if (arg != null) {
              buffer.append(arg.first)
              i = arg.second
            }
          }
          "left", "right", "big", "Big", "bigg", "Bigg" -> {
            // Strip sizing modifiers; keep the delimiter character right after.
          }
          "overline", "bar" -> {
            val arg = readBracedGroup(src, i)
            if (arg != null) {
              buffer.append(renderLatexInlineToPlainText(arg.first)).append('\u0304')
              i = arg.second
            }
          }
          "hat" -> {
            val arg = readBracedGroup(src, i)
            if (arg != null) {
              buffer.append(renderLatexInlineToPlainText(arg.first)).append('\u0302')
              i = arg.second
            }
          }
          else -> {
            val symbol = LATEX_SYMBOLS[cmd]
            if (symbol != null) {
              buffer.append(symbol)
            } else {
              buffer.append(cmd)
            }
          }
        }
      } else {
        val sym = LATEX_SYMBOLS[next.toString()] ?: next.toString()
        buffer.append(sym)
        i += 2
      }
      continue
    }

    if (ch == '^' || ch == '_') {
      val isSup = ch == '^'
      val group = readBracedGroup(src, i + 1)
      if (group != null) {
        val scriptText = renderLatexInlineToPlainText(group.first)
        flushBuffer()
        atoms.add(MathAtom.Script(scriptText, isSuperscript = isSup))
        i = group.second
        continue
      }
    }

    if (ch == '{' || ch == '}') {
      i++
      continue
    }

    if (ch == '-' && buffer.lastOrNull() == ' ') {
      buffer.append('−')
      i++
      continue
    }

    buffer.append(ch)
    i++
  }

  flushBuffer()
  return atoms
}

internal fun renderLatexInlineToPlainText(rawMath: String): String {
  val atoms = parseLatexToAtoms(rawMath)
  return buildString {
    atoms.forEach { atom ->
      when (atom) {
        is MathAtom.TextRun -> append(atom.text)
        is MathAtom.Fraction -> {
          append(renderAtomsPlain(atom.numerator))
          append("/")
          append(renderAtomsPlain(atom.denominator))
        }
        is MathAtom.Script -> {
          val map = if (atom.isSuperscript) SUPERSCRIPT_MAP else SUBSCRIPT_MAP
          val mapped = atom.text.map { map[it] ?: it }.joinToString("")
          append(mapped)
        }
      }
    }
  }
}

private fun renderAtomsPlain(atoms: List<MathAtom>): String =
  buildString {
    atoms.forEach { atom ->
      when (atom) {
        is MathAtom.TextRun -> append(atom.text)
        is MathAtom.Fraction -> append("${renderAtomsPlain(atom.numerator)}/${renderAtomsPlain(atom.denominator)}")
        is MathAtom.Script -> {
          val map = if (atom.isSuperscript) SUPERSCRIPT_MAP else SUBSCRIPT_MAP
          append(atom.text.map { map[it] ?: it }.joinToString(""))
        }
      }
    }
  }

/**
 * Splits prose containing inline math delimiters `\(...\)` or `$...$` into text/math segments.
 * Also handles unclosed `\(` safely during token streaming.
 */
internal sealed class ProseMathSegment {
  data class Plain(val text: String) : ProseMathSegment()
  data class Math(val rawLatex: String) : ProseMathSegment()
}

internal fun splitInlineMathSegments(text: String): List<ProseMathSegment> {
  if (text.isEmpty()) return emptyList()
  val result = mutableListOf<ProseMathSegment>()
  var i = 0
  val n = text.length
  val plain = StringBuilder()

  fun flushPlain() {
    if (plain.isNotEmpty()) {
      result.add(ProseMathSegment.Plain(plain.toString()))
      plain.setLength(0)
    }
  }

  while (i < n) {
    // Inline LaTeX: \( ... \)
    if (text[i] == '\\' && i + 1 < n && text[i + 1] == '(') {
      flushPlain()
      val close = text.indexOf("\\)", startIndex = i + 2)
      if (close != -1) {
        result.add(ProseMathSegment.Math(text.substring(i + 2, close)))
        i = close + 2
      } else {
        // Streaming partial inline math — render cleanly without raw "\("
        result.add(ProseMathSegment.Math(text.substring(i + 2)))
        i = n
      }
      continue
    }

    // Inline display LaTeX inside a sentence: \[ ... \]
    if (text[i] == '\\' && i + 1 < n && text[i + 1] == '[') {
      flushPlain()
      val close = text.indexOf("\\]", startIndex = i + 2)
      if (close != -1) {
        result.add(ProseMathSegment.Math(text.substring(i + 2, close)))
        i = close + 2
      } else {
        result.add(ProseMathSegment.Math(text.substring(i + 2)))
        i = n
      }
      continue
    }

    // Inline $...$ (single dollar, not currency like "$5")
    if (text[i] == '$' && (i + 1 < n && text[i + 1] != '$' && !text[i + 1].isWhitespace())) {
      val match = INLINE_DOLLAR_MATH_REGEX.matchAt(text, i)
      if (match != null) {
        val candidate = match.groupValues[1]
        val looksLikeMath =
          candidate.any { it in "\\^_=<>+-*/()[]{}" } ||
            candidate.length <= 3 && candidate.all { it.isLetter() }
        if (looksLikeMath) {
          flushPlain()
          result.add(ProseMathSegment.Math(candidate))
          i = match.range.last + 1
          continue
        }
      }
    }

    plain.append(text[i])
    i++
  }

  flushPlain()
  return result
}

internal fun AnnotatedString.Builder.appendMathAtoms(
  atoms: List<MathAtom>,
  baseColor: Color,
  fontSizeSp: Float = 15f,
) {
  atoms.forEach { atom ->
    when (atom) {
      is MathAtom.TextRun -> {
        val text = atom.text
        // Italicize single ASCII variable letters while keeping operators/digits upright
        text.forEach { c ->
          if (c in 'a'..'z' || c in 'A'..'Z') {
            withStyle(SpanStyle(color = baseColor, fontStyle = FontStyle.Italic)) {
              append(c)
            }
          } else {
            withStyle(SpanStyle(color = baseColor)) {
              append(c)
            }
          }
        }
      }
      is MathAtom.Script -> {
        withStyle(
          SpanStyle(
            color = baseColor,
            fontSize = (fontSizeSp * 0.72f).sp,
            baselineShift = if (atom.isSuperscript) BaselineShift.Superscript else BaselineShift.Subscript,
          )
        ) {
          append(atom.text)
        }
      }
      is MathAtom.Fraction -> {
        append(renderAtomsPlain(atom.numerator))
        append("/")
        append(renderAtomsPlain(atom.denominator))
      }
    }
  }
}

/**
 * Renders a standalone display equation (\[...\] or $$...$$) on a calm, hairline-free tinted band
 * with centered visual stacked fractions and horizontal scroll for very wide equations.
 */
@Composable
fun DisplayMathBlock(
  latex: String,
  baseColor: Color,
  textStyle: TextStyle,
  modifier: Modifier = Modifier,
) {
  val tokens = AurenThemeTokens.colors
  val atoms = parseLatexToAtoms(latex)
  Box(
    modifier =
      modifier.fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(tokens.cardSurface)
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    MathAtomRow(
      atoms = atoms,
      baseColor = baseColor,
      textStyle = textStyle.copy(fontSize = (textStyle.fontSize.value + 1f).sp),
    )
  }
}

/**
 * Renders a single line of prose that contains inline `\frac{}{}` visual stacked fractions,
 * mixing wrapped inline Markdown runs and crisp stacked fraction widgets naturally.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichMathText(
  text: String,
  codeBg: Color,
  baseColor: Color,
  textStyle: TextStyle,
  modifier: Modifier = Modifier,
  formatPlainSegment: (String, Color, Color) -> AnnotatedString,
) {
  val segments = splitInlineMathSegments(text)
  val hasFraction = segments.any { it is ProseMathSegment.Math && containsFractionSyntax(it.rawLatex) }
  if (!hasFraction) {
    Text(
      text = formatPlainSegment(text, codeBg, baseColor),
      style = textStyle,
      color = baseColor,
      modifier = modifier,
    )
    return
  }

  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.Start,
    verticalArrangement = Arrangement.Center,
    itemVerticalAlignment = Alignment.CenterVertically,
  ) {
    segments.forEach { seg ->
      when (seg) {
        is ProseMathSegment.Plain -> {
          val trimmedText = seg.text
          if (trimmedText.isNotEmpty()) {
            // Split plain prose into word-ish chunks when surrounded by inline fractions so lines wrap cleanly
            val words = splitKeepSpaces(trimmedText)
            words.forEach { chunk ->
              Text(
                text = formatPlainSegment(chunk, codeBg, baseColor),
                style = textStyle,
                color = baseColor,
              )
            }
          }
        }
        is ProseMathSegment.Math -> {
          MathAtomRow(
            atoms = parseLatexToAtoms(seg.rawLatex),
            baseColor = baseColor,
            textStyle = textStyle,
          )
        }
      }
    }
  }
}

private val INDIVISIBLE_MD_REGEX = Regex("""(`[^`]+`|\*\*[^*]+\*\*|\*[^*]+\*)""")

private fun splitKeepSpaces(input: String): List<String> {
  val parts = mutableListOf<String>()
  var last = 0
  for (match in INDIVISIBLE_MD_REGEX.findAll(input)) {
    if (match.range.first > last) {
      splitWhitespaceTokens(input.substring(last, match.range.first), parts)
    }
    parts.add(match.value)
    last = match.range.last + 1
  }
  if (last < input.length) {
    splitWhitespaceTokens(input.substring(last), parts)
  }
  return parts
}

private fun splitWhitespaceTokens(segment: String, out: MutableList<String>) {
  var i = 0
  while (i < segment.length) {
    if (segment[i].isWhitespace()) {
      val s = i
      while (i < segment.length && segment[i].isWhitespace()) i++
      if (out.isNotEmpty()) out[out.lastIndex] = out.last() + segment.substring(s, i)
      else out.add(segment.substring(s, i))
    } else {
      val s = i
      while (i < segment.length && !segment[i].isWhitespace()) i++
      out.add(segment.substring(s, i))
    }
  }
}

@Composable
internal fun MathAtomRow(
  atoms: List<MathAtom>,
  baseColor: Color,
  textStyle: TextStyle,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    // Group consecutive non-fraction atoms into a single styled Text for crisp spacing
    var i = 0
    while (i < atoms.size) {
      val atom = atoms[i]
      if (atom is MathAtom.Fraction) {
        StackedFraction(
          numerator = atom.numerator,
          denominator = atom.denominator,
          baseColor = baseColor,
          textStyle = textStyle,
        )
        i++
      } else {
        val run = mutableListOf<MathAtom>()
        while (i < atoms.size && atoms[i] !is MathAtom.Fraction) {
          run.add(atoms[i])
          i++
        }
        val fontSizeSp = if (textStyle.fontSize.value.isFinite()) textStyle.fontSize.value else 15f
        Text(
          text = buildAnnotatedString { appendMathAtoms(run, baseColor, fontSizeSp) },
          style = textStyle,
          color = baseColor,
        )
      }
    }
  }
}

@Composable
private fun StackedFraction(
  numerator: List<MathAtom>,
  denominator: List<MathAtom>,
  baseColor: Color,
  textStyle: TextStyle,
) {
  val smallSize = ((if (textStyle.fontSize.value.isFinite()) textStyle.fontSize.value else 15f) * 0.82f).sp
  val smallStyle = textStyle.copy(fontSize = smallSize, lineHeight = smallSize * 1.15f, fontWeight = FontWeight.Normal)

  Column(
    modifier =
      Modifier.width(IntrinsicSize.Max)
        .padding(horizontal = 3.dp, vertical = 2.dp)
        .widthIn(min = 18.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    MathAtomRow(
      atoms = numerator,
      baseColor = baseColor,
      textStyle = smallStyle,
    )
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(vertical = 2.dp)
          .height(1.dp)
          .background(baseColor.copy(alpha = 0.82f))
    )
    MathAtomRow(
      atoms = denominator,
      baseColor = baseColor,
      textStyle = smallStyle,
    )
  }
}
