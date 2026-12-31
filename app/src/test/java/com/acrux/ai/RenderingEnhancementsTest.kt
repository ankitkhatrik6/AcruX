package com.acrux.ai

import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.DefaultCodingLanguage
import com.acrux.ai.data.model.PerformanceProfile
import com.acrux.ai.ui.components.MarkdownBlock
import com.acrux.ai.ui.components.MathAtom
import com.acrux.ai.ui.components.ProseMathSegment
import com.acrux.ai.ui.components.SyntaxTokenType
import com.acrux.ai.ui.components.parseLatexToAtoms
import com.acrux.ai.ui.components.parseMarkdownBlocks
import com.acrux.ai.ui.components.renderLatexInlineToPlainText
import com.acrux.ai.ui.components.splitInlineMathSegments
import com.acrux.ai.ui.components.tokenizeCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderingEnhancementsTest {

  @Test
  fun cCode_highlightsPreprocessorAndHeaderInsteadOfComment() {
    val tokens = tokenizeCode("#include <stdio.h>", "c")
    assertTrue(tokens.any { it.type == SyntaxTokenType.PREPROCESSOR && it.text == "#include" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.HEADER_INCLUDE && it.text == "<stdio.h>" })
    assertFalse(tokens.any { it.type == SyntaxTokenType.COMMENT })
  }

  @Test
  fun cCode_splitsTrailingInlineCommentAndHighlightsFunctionAndType() {
    val code =
      """
      void bubbleSort(int arr[], int n) {
          for (i = 0; i < n-1; i++) { // Traverse
              printf("%d ", arr[i]);
          }
      }
      """.trimIndent()
    val tokens = tokenizeCode(code, "c")
    assertTrue(tokens.any { it.type == SyntaxTokenType.KEYWORD && it.text == "void" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.FUNCTION && it.text == "bubbleSort" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.TYPE && it.text == "int" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.KEYWORD && it.text == "for" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.COMMENT && it.text == "// Traverse" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.FUNCTION && it.text == "printf" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.STRING && it.text == "\"%d \"" })
  }

  @Test
  fun cCode_handlesMultiLineBlockComment() {
    val code = "/* line 1\nline 2 */\nint x = 5;"
    val tokens = tokenizeCode(code, "c")
    assertTrue(tokens.any { it.type == SyntaxTokenType.COMMENT && it.text.contains("line 2") })
    assertTrue(tokens.any { it.type == SyntaxTokenType.TYPE && it.text == "int" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.NUMBER && it.text == "5" })
  }

  @Test
  fun pythonCode_highlightsHashAsCommentIncludingInlineTrailing() {
    val code = "# Top comment\ndef fact(n):  # inline note\n    return 1"
    val tokens = tokenizeCode(code, "python")
    assertTrue(tokens.any { it.type == SyntaxTokenType.COMMENT && it.text == "# Top comment" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.COMMENT && it.text == "# inline note" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.KEYWORD && it.text == "def" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.FUNCTION && it.text == "fact" })
    assertTrue(tokens.any { it.type == SyntaxTokenType.KEYWORD && it.text == "return" })
  }

  @Test
  fun latexInline_convertsSymbolsSuperscriptsAndOperators() {
    assertEquals("f(a) · f(b) ≥ 0", renderLatexInlineToPlainText("f(a) \\cdot f(b) \\geq 0"))
    assertEquals("ε", renderLatexInlineToPlainText("\\epsilon"))
    assertEquals("f(x) = x² − 4", renderLatexInlineToPlainText("f(x) = x^2 - 4"))
  }

  @Test
  fun latexFraction_parsesToStackedFractionAtom() {
    val atoms = parseLatexToAtoms("c = \\frac{1 + 3}{2} = 2")
    val frac = atoms.filterIsInstance<MathAtom.Fraction>().single()
    assertEquals("1 + 3", (frac.numerator.single() as MathAtom.TextRun).text)
    assertEquals("2", (frac.denominator.single() as MathAtom.TextRun).text)
  }

  @Test
  fun streamingUnclosedMath_doesNotCrashOrLeakDelimiters() {
    val segments = splitInlineMathSegments("Midpoint: \\( c = \\frac{a + b")
    assertEquals(2, segments.size)
    val mathSeg = segments[1] as ProseMathSegment.Math
    val rendered = renderLatexInlineToPlainText(mathSeg.rawLatex)
    assertFalse(rendered.contains("\\("))
    assertTrue(rendered.contains("a + b"))
  }

  @Test
  fun markdownBlocks_parseDisplayMathBlocks() {
    val md = "Intro\n\n\\[\nc = \\frac{a + b}{2}\n\\]\n\n$$\nx^2 - 4 = 0\n$$"
    val blocks = parseMarkdownBlocks(md)
    val mathBlocks = blocks.filterIsInstance<MarkdownBlock.MathBlock>()
    assertEquals(2, mathBlocks.size)
    assertEquals("c = \\frac{a + b}{2}", mathBlocks[0].latex)
    assertEquals("x^2 - 4 = 0", mathBlocks[1].latex)
  }

  @Test
  fun defaultCodingLanguage_isAutoAndInjectsPromptOnlyWhenChosen() {
    val autoSettings = AppSettings()
    assertEquals(DefaultCodingLanguage.AUTO, autoSettings.resolvedDefaultCodingLanguage())
    assertFalse(autoSettings.effectiveSystemInstruction().contains("default to Python"))

    val pythonSettings = autoSettings.copy(defaultCodingLanguage = DefaultCodingLanguage.PYTHON.name)
    assertTrue(pythonSettings.effectiveSystemInstruction().contains("default to Python"))
  }

  @Test
  fun performanceProfiles_haveSpeedTunedDefaults() {
    assertEquals(4, PerformanceProfile.BALANCED.maxThreads)
    assertEquals(384, PerformanceProfile.BALANCED.batchSize)
    assertEquals(512, PerformanceProfile.FAST.batchSize)
    assertEquals(0.4f, AppSettings.DEFAULT_TEMPERATURE, 0.001f)
  }
}
