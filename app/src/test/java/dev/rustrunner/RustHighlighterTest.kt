package dev.rustrunner

import dev.rustrunner.editor.RustHighlighter
import dev.rustrunner.editor.RustHighlighter.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class RustHighlighterTest {

    private fun spans(src: String): List<Pair<Kind, String>> =
        RustHighlighter.tokenize(src).map { it.kind to src.substring(it.start, it.end) }

    @Test
    fun keywordsTypesFunctionsAndMacros() {
        val src = "fn main() { let x: Vec<u8> = vec![1]; println!(\"{}\", foo(x)); }"
        assertEquals(
            listOf(
                Kind.KEYWORD to "fn",
                Kind.FUNCTION to "main",
                Kind.KEYWORD to "let",
                Kind.TYPE to "Vec",
                Kind.TYPE to "u8",
                Kind.MACRO to "vec!",
                Kind.NUMBER to "1",
                Kind.MACRO to "println!",
                Kind.STRING to "\"{}\"",
                Kind.FUNCTION to "foo",
            ),
            spans(src),
        )
    }

    @Test
    fun lifetimesAreNotCharLiterals() {
        assertEquals(
            listOf(
                Kind.KEYWORD to "fn",
                Kind.FUNCTION to "f",
                Kind.LIFETIME to "'a",
                Kind.LIFETIME to "'a",
                Kind.TYPE to "str",
                Kind.STRING to "'x'",
                Kind.STRING to "'\\n'",
            ),
            spans("fn f<'a>(s: &'a str) { 'x'; '\\n'; }"),
        )
    }

    @Test
    fun nestedBlockCommentsAndLineComments() {
        assertEquals(
            listOf(Kind.COMMENT to "/* a /* b */ c */", Kind.COMMENT to "// end"),
            spans("/* a /* b */ c */ x // end"),
        )
    }

    @Test
    fun rawAndByteStrings() {
        assertEquals(
            listOf(
                Kind.STRING to "r#\"say \"hi\"\"#",
                Kind.STRING to "b\"bytes\"",
                Kind.STRING to "b'x'",
            ),
            spans("r#\"say \"hi\"\"# b\"bytes\" b'x'"),
        )
    }

    @Test
    fun escapedQuoteDoesNotEndString() {
        assertEquals(listOf(Kind.STRING to "\"a\\\"b\""), spans("\"a\\\"b\" c"))
    }

    @Test
    fun numbersAndRanges() {
        assertEquals(
            listOf(
                Kind.KEYWORD to "for",
                Kind.KEYWORD to "in",
                Kind.NUMBER to "0",
                Kind.NUMBER to "10",
                Kind.NUMBER to "3.14f64",
                Kind.NUMBER to "0xFF",
                Kind.NUMBER to "1_000u32",
            ),
            spans("for i in 0..10 { 3.14f64; 0xFF; 1_000u32 }"),
        )
    }

    @Test
    fun attributesAndNotEqualIsNotAMacro() {
        assertEquals(
            listOf(Kind.ATTRIBUTE to "#[derive(Debug, Clone)]", Kind.KEYWORD to "struct", Kind.TYPE to "P"),
            spans("#[derive(Debug, Clone)]\nstruct P;"),
        )
        assertEquals(emptyList<Pair<Kind, String>>(), spans("a != b"))
    }

    @Test
    fun unterminatedInputDoesNotCrash() {
        for (src in listOf("\"abc", "/* abc", "r#\"abc", "'", "#[", "b'", "0.")) {
            RustHighlighter.tokenize(src)
        }
    }
}
