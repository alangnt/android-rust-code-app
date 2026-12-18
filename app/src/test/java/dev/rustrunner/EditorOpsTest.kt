package dev.rustrunner

import dev.rustrunner.editor.EditState
import dev.rustrunner.editor.EditorOps
import org.junit.Assert.assertEquals
import org.junit.Test

class EditorOpsTest {

    /** Types [c] at the `|` in [before] and returns the result with `|` marking the caret. */
    private fun type(before: String, c: Char): String {
        val cursor = before.indexOf('|')
        val text = before.removeRange(cursor, cursor + 1)
        val old = EditState(text, cursor)
        val new = EditState(text.substring(0, cursor) + c + text.substring(cursor), cursor + 1)
        val out = EditorOps.afterEdit(old, new)
        return out.text.substring(0, out.cursor) + "|" + out.text.substring(out.cursor)
    }

    @Test
    fun newlineKeepsIndentation() {
        assertEquals("    let x = 1;\n    |", type("    let x = 1;|", '\n'))
    }

    @Test
    fun newlineAfterBraceIndents() {
        assertEquals("fn main() {\n    |", type("fn main() {|", '\n'))
    }

    @Test
    fun newlineBetweenBracesSplitsThem() {
        assertEquals("fn main() {\n    |\n}", type("fn main() {|}", '\n'))
        assertEquals("    if x {\n        |\n    }", type("    if x {|}", '\n'))
    }

    @Test
    fun closingBraceDedents() {
        assertEquals("    x;\n}|", type("    x;\n    |", '}'))
        assertEquals("a }|", type("a |", '}'))
    }

    @Test
    fun otherEditsAreUntouched() {
        assertEquals("ab|", type("a|", 'b'))
        val old = EditState("hello", 5)
        val pasted = EditState("hello\n\n", 7)
        assertEquals(pasted, EditorOps.afterEdit(old, pasted))
    }

    @Test
    fun insertReplacesSelection() {
        assertEquals(EditState("a{}c", 3), EditorOps.insertAt("abc", 1, 2, "{}"))
        assertEquals(EditState("ab;c", 3), EditorOps.insertAt("abc", 2, 2, ";"))
    }

    @Test
    fun diffFindsTheSmallestReplacement() {
        assertEquals(null, EditorOps.diff("abc", "abc"))
        assertEquals(EditorOps.Change(2, 2, "    "), EditorOps.diff("{\n}", "{\n    }"))
        assertEquals(EditorOps.Change(1, 5, ""), EditorOps.diff("a    }", "a}"))
        assertEquals(EditorOps.Change(0, 3, "xyz"), EditorOps.diff("abc", "xyz"))
    }

    @Test
    fun offsetOfLineAndColumn() {
        val text = "fn main() {\n    let s = 1;\n}\n"
        assertEquals(0, EditorOps.offsetOf(text, 1, 1))
        assertEquals(16, EditorOps.offsetOf(text, 2, 5))
        assertEquals(26, EditorOps.offsetOf(text, 2, 99)) // clamped to end of line
        assertEquals(text.length, EditorOps.offsetOf(text, 50, 1))
    }
}
