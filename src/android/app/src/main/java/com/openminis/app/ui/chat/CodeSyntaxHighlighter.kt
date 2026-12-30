package com.openminis.app.ui.chat

import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * 轻量级双色系代码词法高亮器，服务于对话流代码块（暖炭深色底）与 Minis Computer 编辑器（浅色纸感底）。
 * 内置 2048 行 LRU 缓存，避免流式输出或列表滚动时重复解析。
 */
object CodeSyntaxHighlighter {

    data class Palette(
        val plain: Color,
        val keyword: Color,
        val type: Color,
        val function: Color,
        val string: Color,
        val number: Color,
        val comment: Color,
        val annotation: Color,
        val punctuation: Color,
        val propertyKey: Color,
    )

    val DarkPalette = Palette(
        plain = Color(0xFFECE8DF),
        keyword = Color(0xFF7CC4FA),
        type = Color(0xFF5ED3B7),
        function = Color(0xFFF2D388),
        string = Color(0xFFF4A261),
        number = Color(0xFFB5CEA8),
        comment = Color(0xFF828B80),
        annotation = Color(0xFFC792EA),
        punctuation = Color(0xFF827E74),
        propertyKey = Color(0xFF82AAFF),
    )

    val LightPalette = Palette(
        plain = Color(0xFF1E1C18),
        keyword = Color(0xFF1D4ED8),
        type = Color(0xFF0F766E),
        function = Color(0xFF6D28D9),
        string = Color(0xFFC2410C),
        number = Color(0xFF15803D),
        comment = Color(0xFF6B7280),
        annotation = Color(0xFF9333EA),
        punctuation = Color(0xFF64748B),
        propertyKey = Color(0xFF92400E),
    )

    private val lineCache = LruCache<String, AnnotatedString>(2048)

    fun languageFromFileName(fileName: String?): String {
        val ext = fileName?.trim()?.lowercase()?.substringAfterLast('.', "").orEmpty()
        return when (ext) {
            "kt", "kts" -> "kotlin"
            "py", "pyw" -> "python"
            "js", "jsx", "mjs", "cjs" -> "javascript"
            "ts", "tsx", "mts", "cts" -> "typescript"
            "java" -> "java"
            "swift" -> "swift"
            "go" -> "go"
            "rs" -> "rust"
            "sh", "bash", "zsh" -> "bash"
            "json", "jsonc", "jsonl" -> "json"
            "yml", "yaml" -> "yaml"
            "sql" -> "sql"
            "html", "htm", "xml", "svg" -> "html"
            "css", "scss", "less" -> "css"
            "md", "markdown" -> "markdown"
            else -> ext
        }
    }

    fun highlightLine(line: String, language: String, darkTheme: Boolean): AnnotatedString {
        if (line.isEmpty()) return AnnotatedString("")
        val normLang = normalizeLang(language)
        val key = "${if (darkTheme) 'D' else 'L'}:$normLang:$line"
        lineCache.get(key)?.let { return it }
        val palette = if (darkTheme) DarkPalette else LightPalette
        val result = tokenizeLine(line, normLang, palette)
        lineCache.put(key, result)
        return result
    }

    private fun normalizeLang(language: String): String = when (language.trim().lowercase()) {
        "kt", "kts", "kotlin" -> "kotlin"
        "py", "python" -> "python"
        "js", "jsx", "mjs", "cjs", "javascript" -> "javascript"
        "ts", "tsx", "mts", "cts", "typescript" -> "typescript"
        "sh", "bash", "zsh", "shell", "ash" -> "bash"
        "yml", "yaml" -> "yaml"
        "htm", "html", "xml", "svg" -> "html"
        "md", "markdown" -> "markdown"
        else -> language.trim().lowercase()
    }

    private fun tokenizeLine(line: String, lang: String, p: Palette): AnnotatedString {
        val keywords = keywordsFor(lang)
        val hashComment = lang in HASH_COMMENT_LANGS
        val dashComment = lang == "sql"
        val isJsonOrYaml = lang == "json" || lang == "yaml"
        val n = line.length

        return buildAnnotatedString {
            var i = 0
            while (i < n) {
                val c = line[i]

                // Line comments
                if (c == '/' && i + 1 < n && line[i + 1] == '/') {
                    pushStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic))
                    append(line.substring(i))
                    pop()
                    break
                }
                if (hashComment && c == '#') {
                    pushStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic))
                    append(line.substring(i))
                    pop()
                    break
                }
                if (dashComment && c == '-' && i + 1 < n && line[i + 1] == '-') {
                    pushStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic))
                    append(line.substring(i))
                    pop()
                    break
                }

                // Inline block comments /* ... */ or <!-- ... -->
                if (c == '/' && i + 1 < n && line[i + 1] == '*') {
                    val end = line.indexOf("*/", i + 2)
                    val stop = if (end >= 0) end + 2 else n
                    pushStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic))
                    append(line.substring(i, stop))
                    pop()
                    i = stop
                    continue
                }
                if (lang == "html" && line.startsWith("<!--", i)) {
                    val end = line.indexOf("-->", i + 4)
                    val stop = if (end >= 0) end + 3 else n
                    pushStyle(SpanStyle(color = p.comment, fontStyle = FontStyle.Italic))
                    append(line.substring(i, stop))
                    pop()
                    i = stop
                    continue
                }

                // Strings: "...", '...', `...`
                if (c == '"' || c == '\'' || c == '`') {
                    val quote = c
                    var j = i + 1
                    while (j < n) {
                        if (line[j] == '\\' && j + 1 < n) {
                            j += 2
                        } else if (line[j] == quote) {
                            j++
                            break
                        } else {
                            j++
                        }
                    }
                    val token = line.substring(i, j)
                    var k = j
                    while (k < n && line[k] == ' ') k++
                    val isKey = isJsonOrYaml && quote == '"' && k < n && line[k] == ':'
                    pushStyle(SpanStyle(color = if (isKey) p.propertyKey else p.string))
                    append(token)
                    pop()
                    i = j
                    continue
                }

                // Annotations / decorators (@Composable, @Decorator)
                if (c == '@' && i + 1 < n && (line[i + 1].isLetter() || line[i + 1] == '_')) {
                    var j = i + 1
                    while (j < n && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                    pushStyle(SpanStyle(color = p.annotation))
                    append(line.substring(i, j))
                    pop()
                    i = j
                    continue
                }

                // HTML tags (<meta, </style>, <div>)
                if (lang == "html" && c == '<' && i + 1 < n && (line[i + 1].isLetter() || line[i + 1] == '/' || line[i + 1] == '!')) {
                    var j = i + 1
                    if (j < n && line[j] == '/') j++
                    while (j < n && (line[j].isLetterOrDigit() || line[j] == '-' || line[j] == '_')) j++
                    pushStyle(SpanStyle(color = p.punctuation))
                    append(line[i])
                    pop()
                    if (j > i + 1) {
                        pushStyle(SpanStyle(color = p.keyword, fontWeight = if (p == LightPalette) FontWeight.SemiBold else FontWeight.Normal))
                        append(line.substring(i + 1, j))
                        pop()
                    }
                    i = j
                    continue
                }

                // CSS hex color (#0d1117, #3fb950)
                if ((lang == "html" || lang == "css") && c == '#' && i + 1 < n && line[i + 1].isLetterOrDigit()) {
                    var j = i + 1
                    while (j < n && line[j].isLetterOrDigit()) j++
                    pushStyle(SpanStyle(color = p.number))
                    append(line.substring(i, j))
                    pop()
                    i = j
                    continue
                }

                // Numbers
                if (c.isDigit() && (i == 0 || !line[i - 1].isLetterOrDigit())) {
                    var j = i + 1
                    while (j < n && (line[j].isLetterOrDigit() || line[j] == '.' || line[j] == '_')) j++
                    pushStyle(SpanStyle(color = p.number))
                    append(line.substring(i, j))
                    pop()
                    i = j
                    continue
                }

                // Identifiers / keywords / types / functions / object keys
                if (c.isLetter() || c == '_') {
                    var j = i + 1
                    while (j < n && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                    val word = line.substring(i, j)
                    val wordCheck = if (lang == "sql") word.uppercase() else word
                    var k = j
                    while (k < n && line[k] == ' ') k++

                    val style = when {
                        wordCheck in keywords -> SpanStyle(
                            color = p.keyword,
                            fontWeight = if (p == LightPalette) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        k < n && line[k] == '(' -> SpanStyle(color = p.function)
                        k < n && line[k] == ':' && (lang == "javascript" || lang == "typescript" || lang == "yaml" || lang == "html" || lang == "css") ->
                            SpanStyle(color = p.propertyKey)
                        k < n && line[k] == '=' && lang == "html" ->
                            SpanStyle(color = p.propertyKey)
                        word.length >= 2 && word.all { it.isUpperCase() || it.isDigit() || it == '_' } ->
                            SpanStyle(color = p.type)
                        word[0].isUpperCase() -> SpanStyle(color = p.type)
                        else -> SpanStyle(color = p.plain)
                    }
                    pushStyle(style)
                    append(word)
                    pop()
                    i = j
                    continue
                }

                // Punctuation & operators
                if (c in PUNCTUATION_CHARS) {
                    pushStyle(SpanStyle(color = p.punctuation))
                    append(c)
                    pop()
                    i++
                    continue
                }

                // Whitespace & other characters
                pushStyle(SpanStyle(color = p.plain))
                append(c)
                pop()
                i++
            }
        }
    }

    private val HASH_COMMENT_LANGS = setOf("python", "bash", "yaml", "toml", "ini", "env", "ruby", "r")
    private val PUNCTUATION_CHARS = setOf('{', '}', '(', ')', '[', ']', ',', ';', ':', '.', '=', '+', '-', '*', '/', '<', '>', '!', '&', '|', '?', '%', '^', '~')

    private val COMMON_KEYWORDS = setOf(
        "if", "else", "for", "while", "do", "switch", "case", "break", "continue",
        "return", "try", "catch", "finally", "throw", "new", "true", "false", "null",
        "import", "export", "from", "as", "in", "is", "not", "and", "or",
    )

    private val KOTLIN_JAVA_KEYWORDS = COMMON_KEYWORDS + setOf(
        "fun", "val", "var", "class", "interface", "object", "enum", "data", "sealed",
        "when", "package", "public", "private", "protected", "internal", "override",
        "suspend", "inline", "const", "final", "static", "abstract", "void", "this",
        "super", "companion", "lateinit", "by", "init", "it",
    )

    private val JS_TS_KEYWORDS = COMMON_KEYWORDS + setOf(
        "function", "const", "let", "var", "async", "await", "class", "extends",
        "implements", "interface", "type", "enum", "default", "typeof", "instanceof",
        "undefined", "void", "this", "super", "yield", "of",
    )

    private val PYTHON_KEYWORDS = COMMON_KEYWORDS + setOf(
        "def", "class", "lambda", "with", "yield", "pass", "raise", "assert",
        "global", "nonlocal", "del", "async", "await", "None", "True", "False",
        "elif", "except", "self",
    )

    private val SQL_KEYWORDS = setOf(
        "SELECT", "FROM", "WHERE", "AND", "OR", "NOT", "IN", "IS", "NULL",
        "ORDER", "BY", "GROUP", "HAVING", "LIMIT", "OFFSET", "JOIN", "LEFT",
        "RIGHT", "INNER", "ON", "AS", "INSERT", "INTO", "VALUES", "UPDATE",
        "SET", "DELETE", "CREATE", "TABLE", "ALTER", "DROP", "DISTINCT",
        "COUNT", "SUM", "AVG", "MAX", "MIN", "ASC", "DESC", "CASE", "WHEN", "THEN", "ELSE", "END",
    )

    private val BASH_KEYWORDS = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "do", "done", "case",
        "esac", "in", "function", "export", "local", "readonly", "return", "exit",
        "true", "false", "cd", "echo", "printf", "exit", "source",
    )

    private fun keywordsFor(lang: String): Set<String> = when (lang) {
        "kotlin", "java", "swift", "dart", "go", "rust" -> KOTLIN_JAVA_KEYWORDS + setOf("fn", "let", "mut", "pub", "impl", "struct", "func", "defer", "guard")
        "javascript", "typescript" -> JS_TS_KEYWORDS
        "python" -> PYTHON_KEYWORDS
        "sql" -> SQL_KEYWORDS
        "bash" -> BASH_KEYWORDS
        else -> COMMON_KEYWORDS
    }
}
