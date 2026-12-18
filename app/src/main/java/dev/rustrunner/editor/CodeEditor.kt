package dev.rustrunner.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rustrunner.editor.RustHighlighter.Kind

data class SyntaxColors(
    val keyword: Color = Color(0xFFCC7832),
    val type: Color = Color(0xFF6FAFBD),
    val string: Color = Color(0xFF8FB573),
    val number: Color = Color(0xFF6897BB),
    val comment: Color = Color(0xFF7F848E),
    val macro: Color = Color(0xFFD6A65C),
    val attribute: Color = Color(0xFFBBB529),
    val lifetime: Color = Color(0xFFC678DD),
    val function: Color = Color(0xFFFFC66D),
) {
    fun styleFor(kind: Kind): SpanStyle = when (kind) {
        Kind.KEYWORD -> SpanStyle(color = keyword)
        Kind.TYPE -> SpanStyle(color = type)
        Kind.STRING -> SpanStyle(color = string)
        Kind.NUMBER -> SpanStyle(color = number)
        Kind.COMMENT -> SpanStyle(color = comment, fontStyle = FontStyle.Italic)
        Kind.MACRO -> SpanStyle(color = macro)
        Kind.ATTRIBUTE -> SpanStyle(color = attribute)
        Kind.LIFETIME -> SpanStyle(color = lifetime)
        Kind.FUNCTION -> SpanStyle(color = function)
    }
}

/** Colours the visible text. The stored text is never changed. */
private class RustHighlighting(private val colors: SyntaxColors) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        for (token in RustHighlighter.tokenize(asCharSequence().toString())) {
            addStyle(colors.styleFor(token.kind), token.start, token.end)
        }
    }
}

/** Auto-indent: see [EditorOps.afterEdit]. */
private object AutoIndent : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!selection.collapsed || !originalSelection.collapsed) return
        val before = EditState(originalText.toString(), originalSelection.start)
        val typed = EditState(asCharSequence().toString(), selection.start)
        val result = EditorOps.afterEdit(before, typed)
        if (result != typed) applyDiff(typed.text, result)
    }
}

/** Replaces only the part of the buffer that differs from [target], so the IME keeps its place. */
internal fun TextFieldBuffer.applyDiff(current: String, target: EditState) {
    val change = EditorOps.diff(current, target.text)
    if (change != null) replace(change.start, change.endInOld, change.replacement)
    selection = TextRange(target.cursor)
}

private val GutterWidth = 48.dp

val CodeTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 14.sp,
    lineHeight = 20.sp,
)

/**
 * A code editor: line numbers, Rust highlighting, auto-indent, no soft wrap (long lines
 * scroll sideways), and no autocorrect or capitalisation from the keyboard.
 */
@Composable
fun CodeEditor(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    colors: SyntaxColors = remember { SyntaxColors() },
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val gutterColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
    val style = CodeTextStyle.copy(color = textColor)
    val highlighting = remember(colors) { RustHighlighting(colors) }
    val lineCount = state.text.count { it == '\n' } + 1
    val lineNumbers = remember(lineCount) { (1..lineCount).joinToString("\n") }

    BoxWithConstraints(modifier.background(MaterialTheme.colorScheme.surface)) {
        // Fill at least the visible area, so a tap anywhere below or beside the code
        // places the caret instead of doing nothing.
        val minHeight = maxHeight
        val minWidth = maxWidth
        Row(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                text = lineNumbers,
                style = style.copy(color = gutterColor, textAlign = TextAlign.End),
                modifier = Modifier
                    .widthIn(min = 32.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                BasicTextField(
                    state = state,
                    textStyle = style,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    inputTransformation = AutoIndent,
                    outputTransformation = highlighting,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                    ),
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .widthIn(min = (minWidth - GutterWidth).coerceAtLeast(0.dp))
                        .heightIn(min = minHeight)
                        .padding(top = 8.dp, bottom = 120.dp, end = 32.dp),
                )
            }
        }
    }
}

/** Keys that are awkward to reach on a phone keyboard, shown above it. */
val SymbolKeys = listOf("⇥", "{", "}", "(", ")", "[", "]", ";", ":", "&", "'", "\"", "<", ">", "=", "!", "|", "#", "_", "*", "/", "-", "+", "?", ".")
