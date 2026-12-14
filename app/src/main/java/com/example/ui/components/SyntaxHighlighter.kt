package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.SyntaxAnnotationDark
import com.example.ui.theme.SyntaxAnnotationLight
import com.example.ui.theme.SyntaxCommentDark
import com.example.ui.theme.SyntaxCommentLight
import com.example.ui.theme.SyntaxKeywordDark
import com.example.ui.theme.SyntaxKeywordLight
import com.example.ui.theme.SyntaxNumberDark
import com.example.ui.theme.SyntaxNumberLight
import com.example.ui.theme.SyntaxStringDark
import com.example.ui.theme.SyntaxStringLight

object SyntaxHighlighter {

    private val commonKeywords = setOf(
        "fun", "val", "var", "class", "interface", "object", "data", "sealed", "enum",
        "if", "else", "when", "for", "while", "do", "return", "break", "continue",
        "try", "catch", "finally", "throw", "import", "package", "private", "public",
        "protected", "internal", "override", "open", "abstract", "suspend", "inline",
        "def", "lambda", "async", "await", "from", "as", "with", "yield", "pass",
        "function", "const", "let", "export", "default", "extends", "implements",
        "new", "this", "super", "static", "void", "final", "switch", "case",
        "struct", "impl", "trait", "fn", "mut", "pub", "use", "mod", "match",
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET",
        "DELETE", "CREATE", "TABLE", "JOIN", "ON", "ORDER", "BY", "GROUP", "LIMIT",
        "select", "from", "where", "insert", "into", "values", "update", "set",
        "delete", "create", "table", "join", "on", "order", "by", "group", "limit",
        "true", "false", "null", "nil", "None", "True", "False", "undefined"
    )

    private val tokenRegex = Regex(
        """(//[^\n]*|/\*[\s\S]*?\*/|#[^\n]*)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|(@[A-Za-z_][A-Za-z0-9_]*|</?[A-Za-z][A-Za-z0-9:-]*\b|/?>)|(\b\d+(?:\.\d+)?\b)|(\b[A-Za-z_][A-Za-z0-9_]*\b)"""
    )

    fun highlight(
        code: String,
        formatShort: String,
        isDark: Boolean
    ): AnnotatedString {
        if (formatShort.equals("text", ignoreCase = true) || code.length > 40_000) {
            return AnnotatedString(code)
        }

        val keywordColor: Color = if (isDark) SyntaxKeywordDark else SyntaxKeywordLight
        val stringColor: Color = if (isDark) SyntaxStringDark else SyntaxStringLight
        val commentColor: Color = if (isDark) SyntaxCommentDark else SyntaxCommentLight
        val numberColor: Color = if (isDark) SyntaxNumberDark else SyntaxNumberLight
        val annotationColor: Color = if (isDark) SyntaxAnnotationDark else SyntaxAnnotationLight

        return buildAnnotatedString {
            append(code)
            val isXmlOrHtml = formatShort.equals("xml", ignoreCase = true) ||
                formatShort.equals("html5", ignoreCase = true)
            val isHashCommentLang = formatShort.equals("python", ignoreCase = true) ||
                formatShort.equals("bash", ignoreCase = true) ||
                formatShort.equals("yaml", ignoreCase = true) ||
                formatShort.equals("ruby", ignoreCase = true) ||
                formatShort.equals("ini", ignoreCase = true)

            tokenRegex.findAll(code).forEach { match ->
                val range = match.range
                val commentGroup = match.groups[1]
                val stringGroup = match.groups[2]
                val tagOrAnnotationGroup = match.groups[3]
                val numberGroup = match.groups[4]
                val wordGroup = match.groups[5]

                when {
                    commentGroup != null -> {
                        val txt = commentGroup.value
                        if (!txt.startsWith("#") || isHashCommentLang || formatShort == "php") {
                            addStyle(
                                SpanStyle(color = commentColor, fontStyle = FontStyle.Italic),
                                range.first,
                                range.last + 1
                            )
                        }
                    }
                    stringGroup != null -> {
                        addStyle(
                            SpanStyle(color = stringColor),
                            range.first,
                            range.last + 1
                        )
                    }
                    tagOrAnnotationGroup != null -> {
                        val txt = tagOrAnnotationGroup.value
                        if (txt.startsWith("@") || isXmlOrHtml) {
                            addStyle(
                                SpanStyle(color = annotationColor, fontWeight = FontWeight.Medium),
                                range.first,
                                range.last + 1
                            )
                        }
                    }
                    numberGroup != null -> {
                        addStyle(
                            SpanStyle(color = numberColor),
                            range.first,
                            range.last + 1
                        )
                    }
                    wordGroup != null -> {
                        if (wordGroup.value in commonKeywords) {
                            addStyle(
                                SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold),
                                range.first,
                                range.last + 1
                            )
                        }
                    }
                }
            }
        }
    }
}
