package dev.rustrunner.editor

/** Text and caret position, independent of Compose so the logic can be unit-tested. */
data class EditState(val text: String, val cursor: Int)

/** Small conveniences that make typing code on a phone keyboard bearable. */
object EditorOps {
    const val INDENT = "    "

    private val closers = mapOf('{' to '}', '(' to ')', '[' to ']')

    /**
     * Looks at a single-character edit from [old] to [new] and adds indentation:
     * - after a newline, the new line keeps the indentation of the previous one, plus one
     *   level after `{`, `(` or `[`. If the caret sat between a pair like `{}`, the closing
     *   bracket moves to its own line.
     * - a `}` typed at the start of an indented line moves back one level.
     *
     * Any other edit is returned unchanged.
     */
    fun afterEdit(old: EditState, new: EditState): EditState {
        if (new.text.length != old.text.length + 1) return new
        val pos = new.cursor - 1
        if (pos < 0 || pos >= new.text.length) return new
        // Make sure this really is one character inserted at the old caret.
        if (old.cursor != pos || new.text.removeRange(pos, pos + 1) != old.text) return new

        return when (new.text[pos]) {
            '\n' -> indentNewLine(new, pos)
            '}', ')', ']' -> dedentCloser(new, pos)
            else -> new
        }
    }

    private fun indentNewLine(state: EditState, newlineAt: Int): EditState {
        val text = state.text
        val lineStart = text.lastIndexOf('\n', newlineAt - 1) + 1
        val previousLine = text.substring(lineStart, newlineAt)
        val baseIndent = previousLine.takeWhile { it == ' ' || it == '\t' }
        val opener = previousLine.trimEnd().lastOrNull()
        val opensBlock = opener != null && opener in closers

        if (!opensBlock) {
            return insert(state, baseIndent)
        }
        val innerIndent = baseIndent + INDENT
        val after = text.getOrNull(newlineAt + 1)
        return if (after == closers[opener]) {
            // `{|}` -> `{\n    |\n}`
            val inserted = innerIndent + "\n" + baseIndent
            EditState(
                text.substring(0, state.cursor) + inserted + text.substring(state.cursor),
                state.cursor + innerIndent.length,
            )
        } else {
            insert(state, innerIndent)
        }
    }

    private fun dedentCloser(state: EditState, closerAt: Int): EditState {
        val text = state.text
        val lineStart = text.lastIndexOf('\n', closerAt - 1) + 1
        val before = text.substring(lineStart, closerAt)
        if (before.isEmpty() || before.any { it != ' ' }) return state
        val remove = minOf(INDENT.length, before.length)
        return EditState(
            text.removeRange(closerAt - remove, closerAt),
            state.cursor - remove,
        )
    }

    /** Inserts [snippet] at the caret, replacing the selection [selStart]..[selEnd] if there is one. */
    fun insertAt(text: String, selStart: Int, selEnd: Int, snippet: String): EditState {
        val a = minOf(selStart, selEnd).coerceIn(0, text.length)
        val b = maxOf(selStart, selEnd).coerceIn(0, text.length)
        return EditState(text.substring(0, a) + snippet + text.substring(b), a + snippet.length)
    }

    /** Caret offset for a 1-based [line] and [column], clamped to the text. */
    fun offsetOf(text: String, line: Int, column: Int): Int {
        var offset = 0
        repeat(line - 1) {
            val next = text.indexOf('\n', offset)
            if (next < 0) return text.length
            offset = next + 1
        }
        val lineEnd = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
        return (offset + column - 1).coerceIn(offset, lineEnd)
    }

    /** One contiguous replacement: `old[start, endInOld)` becomes [replacement]. */
    data class Change(val start: Int, val endInOld: Int, val replacement: String)

    /** The smallest single replacement that turns [old] into [new], or null if they are equal. */
    fun diff(old: String, new: String): Change? {
        if (old == new) return null
        var prefix = 0
        val maxPrefix = minOf(old.length, new.length)
        while (prefix < maxPrefix && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        val maxSuffix = minOf(old.length, new.length) - prefix
        while (suffix < maxSuffix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
        return Change(prefix, old.length - suffix, new.substring(prefix, new.length - suffix))
    }

    private fun insert(state: EditState, s: String) = EditState(
        state.text.substring(0, state.cursor) + s + state.text.substring(state.cursor),
        state.cursor + s.length,
    )
}
