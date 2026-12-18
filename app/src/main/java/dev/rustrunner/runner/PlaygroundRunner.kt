package dev.rustrunner.runner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Compiles and runs code on the Rust Playground (https://play.rust-lang.org).
 *
 * The program runs in the Playground's sandbox, so it needs a network connection,
 * has no stdin, and only the Playground's preinstalled crates are available.
 */
class PlaygroundRunner(
    private val baseUrl: String = DEFAULT_BASE_URL,
) : RustRunner {

    override val displayName = "Rust Playground"

    override suspend fun run(code: String, config: RunConfig): RunResult {
        val started = System.nanoTime()
        val body = post("/execute", buildExecuteRequest(code, config))
        val elapsed = (System.nanoTime() - started) / 1_000_000
        return parseExecuteResponse(body, elapsed)
    }

    override suspend fun format(code: String, config: RunConfig): FormatResult {
        val body = post("/format", buildFormatRequest(code, config))
        return parseFormatResponse(body)
    }

    private suspend fun post(path: String, payload: JSONObject): String =
        withContext(Dispatchers.IO) {
            val connection = try {
                URL(baseUrl + path).openConnection() as HttpURLConnection
            } catch (e: IOException) {
                throw RunnerException("Could not open a connection: ${e.message}", e)
            }
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", USER_AGENT)

                connection.outputStream.use { it.write(payload.toString().toByteArray()) }

                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw RunnerException(errorMessage(status, text))
                }
                text
            } catch (e: IOException) {
                throw RunnerException("Network error: ${e.message ?: e.javaClass.simpleName}", e)
            } finally {
                connection.disconnect()
            }
        }

    companion object {
        const val DEFAULT_BASE_URL = "https://play.rust-lang.org"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 90_000
        private const val USER_AGENT = "RustRunner-Android/1.0"

        fun buildExecuteRequest(code: String, config: RunConfig): JSONObject =
            JSONObject()
                .put("channel", config.channel.api)
                .put("mode", config.mode.api)
                .put("edition", config.edition.api)
                .put("crateType", if (looksLikeLibrary(code)) "lib" else "bin")
                .put("tests", false)
                .put("backtrace", false)
                .put("code", code)

        fun buildFormatRequest(code: String, config: RunConfig): JSONObject =
            JSONObject()
                .put("channel", config.channel.api)
                .put("edition", config.edition.api)
                .put("code", code)

        fun parseExecuteResponse(body: String, durationMs: Long): RunResult {
            val json = parseObject(body)
            return RunResult(
                success = json.optBoolean("success", false),
                stdout = json.optString("stdout"),
                stderr = json.optString("stderr"),
                exitDetail = json.optString("exitDetail"),
                durationMs = durationMs,
            )
        }

        fun parseFormatResponse(body: String): FormatResult {
            val json = parseObject(body)
            val success = json.optBoolean("success", false)
            return FormatResult(
                success = success,
                code = if (success && json.has("code")) json.getString("code") else null,
                stderr = json.optString("stderr"),
            )
        }

        /** Code without a `main` function is compiled as a library, so it still type-checks. */
        fun looksLikeLibrary(code: String): Boolean = !Regex("""\bfn\s+main\s*\(""").containsMatchIn(code)

        private fun parseObject(body: String): JSONObject =
            try {
                JSONObject(body)
            } catch (e: JSONException) {
                throw RunnerException("The Playground sent a response the app could not read.", e)
            }

        private fun errorMessage(status: Int, body: String): String {
            val serverMessage = try {
                JSONObject(body).optString("error").takeIf { it.isNotBlank() }
            } catch (_: JSONException) {
                null
            }
            return "The Playground answered HTTP $status" + (serverMessage?.let { ": $it" } ?: ".")
        }
    }
}
