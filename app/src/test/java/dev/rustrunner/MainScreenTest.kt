package dev.rustrunner

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.rustrunner.data.Examples
import dev.rustrunner.editor.EditorOps
import dev.rustrunner.runner.FormatResult
import dev.rustrunner.runner.RunConfig
import dev.rustrunner.runner.RunResult
import dev.rustrunner.runner.Runners
import dev.rustrunner.runner.RustRunner
import dev.rustrunner.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Drives the real activity on the JVM, with a fake backend instead of the Playground. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class MainScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val vm get() = ViewModelProvider(rule.activity)[MainViewModel::class.java]

    @Test
    fun runShowsProgramOutput() {
        rule.onNodeWithText("Rust Runner").assertExists()
        rule.onNodeWithContentDescription("Run").performClick()
        rule.waitUntil { rule.onAllNodes(hasText("✓ Success", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Hello from the fake runner", substring = true).assertExists()
        screenshot("01-run-success")
    }

    @Test
    fun compileErrorLinksJumpToTheLine() {
        rule.onNodeWithContentDescription("Open").performClick()
        rule.onNodeWithText("A compile error").performClick()
        rule.onNodeWithContentDescription("Run").performClick()
        rule.waitUntil { rule.onAllNodes(hasText("status 101", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        screenshot("02-compile-error")

        // The Compiler tab opens by itself; tapping the location moves the caret there.
        rule.onNodeWithText("error[E0382]", substring = true).performFirstLinkClick()
        rule.waitForIdle()
        val code = vm.code.text.toString()
        assertEquals(EditorOps.offsetOf(code, 6, 23), vm.code.selection.start)
    }

    @Test
    fun typingAutoIndentsAndUndoWorks() {
        rule.onNodeWithContentDescription("More").performClick()
        rule.onNodeWithText("New file").performClick()
        val editor = rule.onNode(hasSetTextAction())
        editor.performTextInput("if true {")
        editor.performTextInput("\n")
        editor.performTextInput("println!(\"hi\");")
        rule.onNodeWithText("}").performClick() // symbol bar
        rule.waitForIdle()
        assertEquals(
            "fn main() {\n    if true {\n        println!(\"hi\");}\n}\n",
            vm.code.text.toString(),
        )
        screenshot("03-editing")

        rule.onNodeWithContentDescription("Undo").performClick()
        rule.waitForIdle()
        assertEquals("fn main() {\n    if true {\n        println!(\"hi\");\n}\n", vm.code.text.toString())
    }

    private fun screenshot(name: String) {
        rule.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun useFakeRunner() {
            Runners.current = FakeRunner
        }
    }
}

private object FakeRunner : RustRunner {
    override val displayName = "Fake"

    private val compileError = Examples.all.first { it.title == "A compile error" }.code

    override suspend fun run(code: String, config: RunConfig): RunResult =
        if (code == compileError) {
            RunResult(
                success = false,
                stdout = "",
                stderr = """
                       Compiling playground v0.0.1 (/playground)
                    error[E0382]: borrow of moved value: `s`
                     --> src/main.rs:6:23
                      |
                    2 |     let s = String::from("hello");
                      |         - move occurs because `s` has type `String`
                    3 |     let t = s;
                      |             - value moved here
                    error: could not compile `playground` (bin "playground") due to 1 previous error
                """.trimIndent(),
                exitDetail = "Exited with status 101",
                durationMs = 1200,
            )
        } else {
            RunResult(true, "Hello from the fake runner\n", "   Compiling playground v0.0.1\n", "Exited with status 0", 900)
        }

    override suspend fun format(code: String, config: RunConfig) = FormatResult(true, code, "")
}
