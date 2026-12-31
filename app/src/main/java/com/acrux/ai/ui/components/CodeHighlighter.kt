package com.acrux.ai.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.acrux.ai.ui.theme.AurenExtendedColors

enum class SyntaxTokenType {
  PLAIN,
  KEYWORD,
  PREPROCESSOR,
  TYPE,
  FUNCTION,
  STRING,
  HEADER_INCLUDE,
  NUMBER,
  COMMENT,
}

data class SyntaxToken(
  val text: String,
  val type: SyntaxTokenType,
)

private val HASH_COMMENT_LANGUAGES =
  setOf(
    "python", "py", "python3", "bash", "sh", "zsh", "shell", "fish",
    "yaml", "yml", "toml", "r", "ruby", "rb", "perl", "pl",
    "makefile", "make", "dockerfile", "cmake", "conf", "ini", "env",
    "properties", "gitignore", "nim", "elixir", "ex", "exs", "julia", "jl",
    "powershell", "ps1", "hcl", "tf", "awk", "sed", "tcl", "coffee",
  )

private val C_FAMILY_LANGUAGES =
  setOf(
    "c", "h", "cpp", "cc", "cxx", "hpp", "hh", "c++", "objc", "objective-c", "m", "mm",
    "java", "kotlin", "kt", "kts", "javascript", "js", "jsx", "mjs", "cjs",
    "typescript", "ts", "tsx", "csharp", "cs", "go", "golang", "rust", "rs",
    "swift", "dart", "php", "css", "scss", "sass", "less", "scala", "groovy",
    "gradle", "zig", "solidity", "sol", "proto", "json", "jsonc", "glsl", "hlsl",
    "cuda", "cu",
  )

private val C_PREPROCESSOR_REGEX =
  Regex("^#(include|define|ifdef|ifndef|if|else|elif|endif|undef|pragma|error|warning|line|region|endregion)\\b")

private val CODE_KEYWORDS =
  setOf(
    "fun", "val", "var", "class", "object", "interface", "return", "if", "else", "for", "while",
    "do", "when", "switch", "case", "default", "break", "continue", "goto", "sizeof", "typedef",
    "enum", "union", "struct", "const", "static", "extern", "volatile", "register", "inline",
    "restrict", "signed", "unsigned", "void", "auto", "override", "suspend", "data", "sealed",
    "companion", "open", "abstract", "final", "internal", "lateinit", "by", "init", "constructor",
    "def", "import", "from", "as", "try", "except", "catch", "finally", "throw", "throws",
    "raise", "with", "async", "await", "yield", "lambda", "pass", "elif", "and", "or", "not",
    "in", "is", "global", "nonlocal", "del", "assert", "let", "function", "export", "new",
    "this", "super", "extends", "implements", "package", "public", "private", "protected",
    "using", "namespace", "template", "typename", "virtual", "explicit", "constexpr", "noexcept",
    "fn", "mut", "pub", "impl", "trait", "match", "use", "mod", "where", "func", "chan", "defer",
    "range", "select", "type", "true", "false", "null", "nullptr", "NULL", "None", "True", "False",
    "undefined", "typeof", "instanceof", "delete",
  )

private val CODE_TYPES =
  setOf(
    "int", "char", "short", "long", "float", "double", "bool", "boolean", "byte",
    "size_t", "ssize_t", "ptrdiff_t", "wchar_t", "FILE", "clock_t", "time_t",
    "uint8_t", "uint16_t", "uint32_t", "uint64_t", "int8_t", "int16_t", "int32_t", "int64_t",
    "string", "String", "CharSequence", "Int", "Long", "Short", "Float", "Double", "Boolean",
    "Char", "Byte", "Unit", "Any", "Nothing", "List", "MutableList", "Map", "MutableMap",
    "Set", "MutableSet", "Array", "IntArray", "FloatArray", "DoubleArray", "Optional",
    "Promise", "ArrayList", "HashMap", "Vector", "Pair", "Triple",
    "str", "dict", "list", "tuple", "set", "bytes", "i8", "i16", "i32", "i64", "i128",
    "u8", "u16", "u32", "u64", "u128", "f32", "f64", "usize", "isize", "Option", "Result",
    "Vec", "Box", "Arc", "Rc", "StringBuilder", "Object", "Integer", "Number",
  )

private val SQL_LANGUAGES = setOf("sql", "sqlite", "postgres", "postgresql", "mysql")
private val HTML_LANGUAGES = setOf("html", "xml", "svg", "xhtml")

internal fun isHashCommentLanguage(language: String, code: String = ""): Boolean {
  val norm = language.trim().lowercase()
  if (norm in HASH_COMMENT_LANGUAGES) return true
  if (norm in C_FAMILY_LANGUAGES || norm in SQL_LANGUAGES || norm in HTML_LANGUAGES) return false
  // For unlabeled snippets, avoid misclassifying C/C++ preprocessor directives as comments.
  val trimmedLines = code.lineSequence().map { it.trimStart() }
  if (trimmedLines.any { C_PREPROCESSOR_REGEX.containsMatchIn(it) }) return false
  return false
}

internal fun tokenizeCode(code: String, language: String): List<SyntaxToken> {
  if (code.isEmpty()) return emptyList()
  val norm = language.trim().lowercase()
  val usesHashComments = isHashCommentLanguage(norm, code)
  val usesSqlComments = norm in SQL_LANGUAGES
  val usesSlashComments = !usesHashComments && !usesSqlComments
  val usesPreprocessor = !usesHashComments && !usesSqlComments && norm !in HTML_LANGUAGES
  val isPython = norm == "python" || norm == "py" || norm == "python3"

  val tokens = mutableListOf<SyntaxToken>()
  var i = 0
  val n = code.length
  var lineStart = true
  var expectIncludeHeader = false

  fun emit(text: String, type: SyntaxTokenType) {
    if (text.isEmpty()) return
    val prev = tokens.lastOrNull()
    if (prev != null && prev.type == type) {
      tokens[tokens.lastIndex] = prev.copy(text = prev.text + text)
    } else {
      tokens.add(SyntaxToken(text, type))
    }
  }

  while (i < n) {
    val ch = code[i]

    if (ch == '\n') {
      emit("\n", SyntaxTokenType.PLAIN)
      i++
      lineStart = true
      expectIncludeHeader = false
      continue
    }

    if (ch == ' ' || ch == '\t' || ch == '\r') {
      emit(ch.toString(), SyntaxTokenType.PLAIN)
      i++
      continue
    }

    // Block comments /* ... */
    if (usesSlashComments && ch == '/' && i + 1 < n && code[i + 1] == '*') {
      val start = i
      i += 2
      while (i < n && !(code[i] == '*' && i + 1 < n && code[i + 1] == '/')) i++
      if (i < n) i += 2
      emit(code.substring(start, i), SyntaxTokenType.COMMENT)
      lineStart = false
      continue
    }

    // Line comments // ... (including trailing inline comments)
    if (usesSlashComments && ch == '/' && i + 1 < n && code[i + 1] == '/') {
      val start = i
      while (i < n && code[i] != '\n') i++
      emit(code.substring(start, i), SyntaxTokenType.COMMENT)
      lineStart = false
      continue
    }

    // SQL comments -- ...
    if (usesSqlComments && ch == '-' && i + 1 < n && code[i + 1] == '-') {
      val start = i
      while (i < n && code[i] != '\n') i++
      emit(code.substring(start, i), SyntaxTokenType.COMMENT)
      lineStart = false
      continue
    }

    // Hash comments (strictly only in hash-comment languages like Python, Bash, YAML, etc.)
    if (usesHashComments && ch == '#') {
      val start = i
      while (i < n && code[i] != '\n') i++
      emit(code.substring(start, i), SyntaxTokenType.COMMENT)
      lineStart = false
      continue
    }

    // C/C++/C# preprocessor directives (#include, #define, #ifdef, #pragma, etc.)
    if (usesPreprocessor && lineStart && ch == '#') {
      val slice = code.substring(i)
      val match = C_PREPROCESSOR_REGEX.find(slice)
      if (match != null) {
        emit(match.value, SyntaxTokenType.PREPROCESSOR)
        expectIncludeHeader = match.groupValues[1] == "include"
        i += match.value.length
        lineStart = false
        continue
      }
      // Fallback for other directives like #line or custom macro lines
      val start = i
      i++
      while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
      emit(code.substring(start, i), SyntaxTokenType.PREPROCESSOR)
      lineStart = false
      continue
    }

    // Angle-bracket header includes on #include lines, e.g. <stdio.h>
    if (expectIncludeHeader && ch == '<') {
      val start = i
      i++
      while (i < n && code[i] != '>' && code[i] != '\n') i++
      if (i < n && code[i] == '>') i++
      emit(code.substring(start, i), SyntaxTokenType.HEADER_INCLUDE)
      expectIncludeHeader = false
      lineStart = false
      continue
    }

    // Decorators / annotations like @Override, @Composable, @staticmethod
    if (ch == '@' && i + 1 < n && (code[i + 1].isLetter() || code[i + 1] == '_')) {
      val start = i
      i++
      while (i < n && (code[i].isLetterOrDigit() || code[i] == '_' || code[i] == '.')) i++
      emit(code.substring(start, i), SyntaxTokenType.PREPROCESSOR)
      lineStart = false
      continue
    }

    // Python triple-quoted strings """...""" or '''...'''
    if (isPython && (ch == '"' || ch == '\'') && i + 2 < n && code[i + 1] == ch && code[i + 2] == ch) {
      val quote = ch
      val start = i
      i += 3
      while (i < n) {
        if (code[i] == '\\' && i + 1 < n) {
          i += 2
          continue
        }
        if (i + 2 < n && code[i] == quote && code[i + 1] == quote && code[i + 2] == quote) {
          i += 3
          break
        }
        i++
      }
      emit(code.substring(start, i), SyntaxTokenType.STRING)
      lineStart = false
      continue
    }

    // Double-quoted or single-quoted strings / chars (handles escapes like \" and \n)
    if (ch == '"' || ch == '\'' || ch == '`') {
      val quote = ch
      val start = i
      i++
      while (i < n) {
        val c = code[i]
        if (c == '\\' && i + 1 < n) {
          i += 2
          continue
        }
        if (c == quote) {
          i++
          break
        }
        if (c == '\n' && quote != '`') break
        i++
      }
      val type = if (expectIncludeHeader && quote == '"') SyntaxTokenType.HEADER_INCLUDE else SyntaxTokenType.STRING
      emit(code.substring(start, i), type)
      expectIncludeHeader = false
      lineStart = false
      continue
    }

    // Numeric literals (hex 0xFF, floats 3.14f, ints 42L, underscores 1_000)
    if (ch.isDigit()) {
      val start = i
      i++
      while (i < n && (code[i].isLetterOrDigit() || code[i] == '_' || (code[i] == '.' && i + 1 < n && code[i + 1].isDigit()))) {
        i++
      }
      emit(code.substring(start, i), SyntaxTokenType.NUMBER)
      lineStart = false
      continue
    }

    // Identifiers: keywords, types, function calls, or plain identifiers
    if (ch.isLetter() || ch == '_') {
      val start = i
      i++
      while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
      val word = code.substring(start, i)
      var look = i
      while (look < n && code[look] == ' ') look++
      val isCall = look < n && code[look] == '('
      val type =
        when {
          word in CODE_KEYWORDS -> SyntaxTokenType.KEYWORD
          word in CODE_TYPES -> SyntaxTokenType.TYPE
          isCall -> SyntaxTokenType.FUNCTION
          else -> SyntaxTokenType.PLAIN
        }
      emit(word, type)
      lineStart = false
      continue
    }

    // Punctuation / operators
    emit(ch.toString(), SyntaxTokenType.PLAIN)
    i++
    lineStart = false
  }

  return tokens
}

fun highlightCode(
  code: String,
  language: String,
  colors: AurenExtendedColors,
): AnnotatedString =
  buildAnnotatedString {
    val tokens = tokenizeCode(code, language)
    tokens.forEach { token ->
      when (token.type) {
        SyntaxTokenType.PLAIN -> append(token.text)
        SyntaxTokenType.KEYWORD ->
          withStyle(SpanStyle(color = colors.codeKeyword, fontWeight = FontWeight.Medium)) { append(token.text) }
        SyntaxTokenType.PREPROCESSOR ->
          withStyle(SpanStyle(color = colors.codePreprocessor, fontWeight = FontWeight.Medium)) { append(token.text) }
        SyntaxTokenType.TYPE ->
          withStyle(SpanStyle(color = colors.codeType)) { append(token.text) }
        SyntaxTokenType.FUNCTION ->
          withStyle(SpanStyle(color = colors.codeFunction)) { append(token.text) }
        SyntaxTokenType.STRING ->
          withStyle(SpanStyle(color = colors.codeString)) { append(token.text) }
        SyntaxTokenType.HEADER_INCLUDE ->
          withStyle(SpanStyle(color = colors.codeHeaderInclude)) { append(token.text) }
        SyntaxTokenType.NUMBER ->
          withStyle(SpanStyle(color = colors.codeNumber)) { append(token.text) }
        SyntaxTokenType.COMMENT ->
          withStyle(SpanStyle(color = colors.codeComment, fontStyle = FontStyle.Italic)) { append(token.text) }
      }
    }
  }
