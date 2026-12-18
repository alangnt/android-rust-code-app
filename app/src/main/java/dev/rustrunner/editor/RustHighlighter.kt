package dev.rustrunner.editor

/** Splits Rust source into the spans the editor colours. Text between tokens stays plain. */
object RustHighlighter {

    enum class Kind { KEYWORD, TYPE, STRING, NUMBER, COMMENT, MACRO, ATTRIBUTE, LIFETIME, FUNCTION }

    data class Token(val kind: Kind, val start: Int, val end: Int)

    private val keywords = setOf(
        "as", "async", "await", "break", "const", "continue", "crate", "dyn", "else", "enum",
        "extern", "false", "fn", "for", "if", "impl", "in", "let", "loop", "match", "mod", "move",
        "mut", "pub", "ref", "return", "self", "Self", "static", "struct", "super", "trait",
        "true", "type", "unsafe", "use", "where", "while", "yield",
    )

    private val primitives = setOf(
        "i8", "i16", "i32", "i64", "i128", "isize", "u8", "u16", "u32", "u64", "u128", "usize",
        "f32", "f64", "bool", "char", "str",
    )

    fun tokenize(src: String): List<Token> {
        val tokens = ArrayList<Token>()
        val n = src.length
        var i = 0
        var previousWord = ""

        fun at(k: Int): Char = if (k in 0 until n) src[k] else '\u0000'

        while (i < n) {
            val c = src[i]
            val start = i
            when {
                c == '/' && at(i + 1) == '/' -> {
                    i = src.indexOf('\n', i).let { if (it < 0) n else it }
                    tokens += Token(Kind.COMMENT, start, i)
                }

                c == '/' && at(i + 1) == '*' -> {
                    i = skipBlockComment(src, i)
                    tokens += Token(Kind.COMMENT, start, i)
                }

                c == '"' -> {
                    i = skipString(src, i + 1)
                    tokens += Token(Kind.STRING, start, i)
                }

                (c == 'r' || (c == 'b' && at(i + 1) == 'r')) && rawStringEnd(src, i) != null -> {
                    i = rawStringEnd(src, i)!!
                    tokens += Token(Kind.STRING, start, i)
                }

                c == 'b' && at(i + 1) == '"' -> {
                    i = skipString(src, i + 2)
                    tokens += Token(Kind.STRING, start, i)
                }

                c == 'b' && at(i + 1) == '\'' -> {
                    i = skipCharLiteral(src, i + 1)
                    tokens += Token(Kind.STRING, start, i)
                }

                c == '\'' -> {
                    val isCharLiteral = at(i + 1) == '\\' || (at(i + 2) == '\'' && at(i + 1) != '\'')
                    if (isCharLiteral) {
                        i = skipCharLiteral(src, i)
                        tokens += Token(Kind.STRING, start, i)
                    } else if (isIdentStart(at(i + 1))) {
                        i += 1
                        while (i < n && isIdentPart(src[i])) i++
                        tokens += Token(Kind.LIFETIME, start, i)
                    } else {
                        i++
                    }
                }

                c == '#' && (at(i + 1) == '[' || (at(i + 1) == '!' && at(i + 2) == '[')) -> {
                    i = skipAttribute(src, i)
                    tokens += Token(Kind.ATTRIBUTE, start, i)
                }

                c.isDigit() -> {
                    i = skipNumber(src, i)
                    tokens += Token(Kind.NUMBER, start, i)
                }

                isIdentStart(c) -> {
                    while (i < n && isIdentPart(src[i])) i++
                    val word = src.substring(start, i)
                    when {
                        at(i) == '!' && at(i + 1) != '=' && word !in keywords -> {
                            i++ // include the `!`
                            tokens += Token(Kind.MACRO, start, i)
                        }
                        word in keywords -> tokens += Token(Kind.KEYWORD, start, i)
                        word in primitives || word[0].isUpperCase() -> tokens += Token(Kind.TYPE, start, i)
                        previousWord == "fn" || nextNonSpace(src, i) == '(' ->
                            tokens += Token(Kind.FUNCTION, start, i)
                    }
                    previousWord = word
                }

                else -> i++
            }
        }
        return tokens
    }

    private fun isIdentStart(c: Char) = c == '_' || c.isLetter()

    private fun isIdentPart(c: Char) = c == '_' || c.isLetterOrDigit()

    private fun nextNonSpace(src: String, from: Int): Char {
        var k = from
        while (k < src.length && (src[k] == ' ' || src[k] == '\t')) k++
        return if (k < src.length) src[k] else '\u0000'
    }

    /** Block comments nest in Rust: `/* a /* b */ c */` is one comment. */
    private fun skipBlockComment(src: String, from: Int): Int {
        var depth = 0
        var i = from
        while (i < src.length) {
            if (src.startsWith("/*", i)) {
                depth++
                i += 2
            } else if (src.startsWith("*/", i)) {
                depth--
                i += 2
                if (depth == 0) return i
            } else {
                i++
            }
        }
        return src.length
    }

    /** [from] is just past the opening quote. Returns the index just past the closing quote. */
    private fun skipString(src: String, from: Int): Int {
        var i = from
        while (i < src.length) {
            when (src[i]) {
                '\\' -> i += 2
                '"' -> return i + 1
                else -> i++
            }
        }
        return src.length
    }

    /** [from] is at the opening `'`. */
    private fun skipCharLiteral(src: String, from: Int): Int {
        var i = from + 1
        while (i < src.length && src[i] != '\n') {
            when (src[i]) {
                '\\' -> i += 2
                '\'' -> return i + 1
                else -> i++
            }
        }
        return i.coerceAtMost(src.length)
    }

    /** End of a raw string such as `r"…"`, `r#"…"#` or `br##"…"##` starting at [from], or null if there is none. */
    private fun rawStringEnd(src: String, from: Int): Int? {
        var i = from + if (src[from] == 'b') 2 else 1
        var hashes = 0
        while (i < src.length && src[i] == '#') {
            hashes++
            i++
        }
        if (i >= src.length || src[i] != '"') return null
        val closing = "\"" + "#".repeat(hashes)
        val end = src.indexOf(closing, i + 1)
        return if (end < 0) src.length else end + closing.length
    }

    private fun skipAttribute(src: String, from: Int): Int {
        var i = src.indexOf('[', from)
        var depth = 0
        while (i < src.length) {
            when (src[i]) {
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) return i + 1
                }
                '"' -> {
                    i = skipString(src, i + 1)
                    continue
                }
                '\n' -> return i
            }
            i++
        }
        return src.length
    }

    /** Handles `42`, `1_000u32`, `0xFF`, `3.14f64`, and stops before `..` in ranges such as `0..10`. */
    private fun skipNumber(src: String, from: Int): Int {
        var i = from
        var seenDot = false
        while (i < src.length) {
            val c = src[i]
            if (c.isLetterOrDigit() || c == '_') {
                i++
            } else if (c == '.' && !seenDot && i + 1 < src.length && src[i + 1].isDigit()) {
                seenDot = true
                i++
            } else {
                break
            }
        }
        return i
    }
}
