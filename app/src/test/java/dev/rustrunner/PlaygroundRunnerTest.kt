package dev.rustrunner

import dev.rustrunner.data.SnippetStore
import dev.rustrunner.runner.Channel
import dev.rustrunner.runner.Edition
import dev.rustrunner.runner.Mode
import dev.rustrunner.runner.PlaygroundRunner
import dev.rustrunner.runner.RunConfig
import dev.rustrunner.runner.RunnerException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaygroundRunnerTest {

    @Test
    fun executeRequestCarriesConfig() {
        val json = PlaygroundRunner.buildExecuteRequest(
            "fn main() {}",
            RunConfig(Channel.NIGHTLY, Mode.RELEASE, Edition.E2021),
        )
        assertEquals("nightly", json.getString("channel"))
        assertEquals("release", json.getString("mode"))
        assertEquals("2021", json.getString("edition"))
        assertEquals("bin", json.getString("crateType"))
        assertEquals(false, json.getBoolean("tests"))
        assertEquals("fn main() {}", json.getString("code"))
    }

    @Test
    fun codeWithoutMainIsALibrary() {
        assertTrue(PlaygroundRunner.looksLikeLibrary("pub fn add(a: i32) -> i32 { a }"))
        assertFalse(PlaygroundRunner.looksLikeLibrary("fn main () {}"))
    }

    @Test
    fun parsesExecuteResponse() {
        val result = PlaygroundRunner.parseExecuteResponse(
            """{"success":false,"exitDetail":"Exited with status 101","stdout":"hi\n","stderr":"panicked"}""",
            1234,
        )
        assertFalse(result.success)
        assertEquals("hi\n", result.stdout)
        assertEquals("panicked", result.stderr)
        assertEquals("Exited with status 101", result.exitDetail)
        assertEquals(1234, result.durationMs)
    }

    @Test
    fun parsesFormatResponse() {
        val ok = PlaygroundRunner.parseFormatResponse("""{"success":true,"code":"fn main() {}\n","stderr":""}""")
        assertEquals("fn main() {}\n", ok.code)
        val bad = PlaygroundRunner.parseFormatResponse("""{"success":false,"stderr":"error: expected item"}""")
        assertNull(bad.code)
        assertEquals("error: expected item", bad.stderr)
    }

    @Test(expected = RunnerException::class)
    fun garbageResponseIsAReadableError() {
        PlaygroundRunner.parseExecuteResponse("<html>502</html>", 0)
    }

    @Test
    fun snippetNamesAreSafe() {
        assertEquals("my_file", SnippetStore.sanitize("my/file.rs"))
        assertEquals("untitled", SnippetStore.sanitize("   "))
        assertEquals("hello world-1", SnippetStore.sanitize("hello world-1"))
    }
}
