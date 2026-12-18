package dev.rustrunner.runner

enum class Channel(val api: String, val label: String) {
    STABLE("stable", "Stable"),
    BETA("beta", "Beta"),
    NIGHTLY("nightly", "Nightly"),
}

enum class Mode(val api: String, val label: String) {
    DEBUG("debug", "Debug"),
    RELEASE("release", "Release"),
}

enum class Edition(val api: String) {
    E2015("2015"),
    E2018("2018"),
    E2021("2021"),
    E2024("2024"),
}

data class RunConfig(
    val channel: Channel = Channel.STABLE,
    val mode: Mode = Mode.DEBUG,
    val edition: Edition = Edition.E2024,
)

/** What came back from compiling and running a program. */
data class RunResult(
    /** True when the program compiled and exited with status 0. */
    val success: Boolean,
    /** What the program printed to stdout. */
    val stdout: String,
    /** Compiler messages followed by whatever the program printed to stderr. */
    val stderr: String,
    /** A short summary such as "Exited with status 101", when the backend gives one. */
    val exitDetail: String,
    val durationMs: Long,
)

data class FormatResult(
    val success: Boolean,
    /** The formatted source, when formatting succeeded. */
    val code: String?,
    val stderr: String,
)

/** Thrown when a backend cannot be reached or returns something it cannot use. */
class RunnerException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * A place that can compile and run Rust code.
 *
 * The app ships with [PlaygroundRunner]. Another backend, such as a toolchain on the
 * device, only has to implement this interface.
 */
interface RustRunner {
    val displayName: String

    suspend fun run(code: String, config: RunConfig): RunResult

    suspend fun format(code: String, config: RunConfig): FormatResult
}

/** The backend new screens use. Tests replace it with a fake. */
object Runners {
    @Volatile
    var current: RustRunner = PlaygroundRunner()
}
