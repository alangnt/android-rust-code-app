package dev.rustrunner.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.rustrunner.data.Example
import dev.rustrunner.data.Examples
import dev.rustrunner.data.SnippetStore
import dev.rustrunner.editor.EditState
import dev.rustrunner.editor.EditorOps
import dev.rustrunner.editor.applyDiff
import dev.rustrunner.runner.Channel
import dev.rustrunner.runner.Edition
import dev.rustrunner.runner.Mode
import dev.rustrunner.runner.Runners
import dev.rustrunner.runner.RunConfig
import dev.rustrunner.runner.RunResult
import dev.rustrunner.runner.RunnerException
import dev.rustrunner.runner.RustRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface OutputState {
    data class Busy(val label: String) : OutputState
    data class Finished(val result: RunResult) : OutputState
    data class Failed(val message: String) : OutputState
}

@OptIn(FlowPreview::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val store = SnippetStore(app.filesDir)
    private val runner: RustRunner = Runners.current

    val runnerName get() = runner.displayName

    /** The editor buffer. The editor writes to it directly; it also keeps undo history. */
    val code = TextFieldState(store.loadScratch() ?: Examples.all.first().code)

    var config by mutableStateOf(loadConfig())
        private set

    var output by mutableStateOf<OutputState?>(null)
        private set

    var snippets by mutableStateOf(store.list())
        private set

    /** Name of the snippet the buffer was last saved as or opened from. */
    var fileName by mutableStateOf(prefs.getString(KEY_FILE, null))
        private set

    /** Set by the editor-facing actions; the screen consumes it to focus the editor. */
    var focusEditorRequest by mutableStateOf(0)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    private var job: Job? = null

    val isBusy get() = output is OutputState.Busy

    init {
        // Save the buffer shortly after the user stops typing.
        viewModelScope.launch {
            snapshotFlow { code.text.toString() }
                .drop(1)
                .debounce(800)
                .collect { text -> withContext(Dispatchers.IO) { store.saveScratch(text) } }
        }
    }

    /** Inserts text from the symbol bar at the caret, with the same auto-indent as typing. */
    fun insert(symbol: String) {
        val s = if (symbol == "⇥") EditorOps.INDENT else symbol
        code.edit {
            val before = asCharSequence().toString()
            val sel = selection
            var result = EditorOps.insertAt(before, sel.min, sel.max, s)
            if (s.length == 1 && sel.collapsed) {
                result = EditorOps.afterEdit(EditState(before, sel.min), result)
            }
            applyDiff(before, result)
        }
    }

    fun undo() = code.undoState.undo()

    fun redo() = code.undoState.redo()

    fun run() = launchJob("Compiling and running…") {
        val result = runner.run(code.text.toString(), config)
        output = OutputState.Finished(result)
    }

    fun format() = launchJob("Formatting…") {
        val result = runner.format(code.text.toString(), config)
        if (result.success && result.code != null) {
            val formatted = result.code
            code.edit {
                val caret = selection.start.coerceAtMost(formatted.length)
                applyDiff(asCharSequence().toString(), EditState(formatted, caret))
            }
            output = null
            message = "Formatted with rustfmt"
        } else {
            output = OutputState.Finished(
                RunResult(false, "", result.stderr.ifBlank { "rustfmt failed." }, "rustfmt failed", 0),
            )
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        output = OutputState.Failed("Cancelled.")
    }

    fun dismissOutput() {
        if (!isBusy) output = null
    }

    fun consumeMessage() {
        message = null
    }

    fun jumpTo(line: Int, column: Int) {
        val offset = EditorOps.offsetOf(code.text.toString(), line, column)
        code.edit { selection = TextRange(offset) }
        focusEditorRequest++
    }

    fun updateConfig(new: RunConfig) {
        config = new
        prefs.edit()
            .putString(KEY_CHANNEL, new.channel.name)
            .putString(KEY_MODE, new.mode.name)
            .putString(KEY_EDITION, new.edition.name)
            .apply()
    }

    fun newFile() {
        setBuffer("fn main() {\n    \n}\n", name = null, caret = 16)
    }

    fun loadExample(example: Example) {
        setBuffer(example.code, name = null)
    }

    fun openSnippet(name: String) {
        val text = store.load(name) ?: return
        setBuffer(text, name)
    }

    fun saveSnippet(name: String) {
        val clean = SnippetStore.sanitize(name)
        viewModelScope.launch(Dispatchers.IO) {
            store.save(clean, code.text.toString())
            val list = store.list()
            withContext(Dispatchers.Main) {
                snippets = list
                rememberFileName(clean)
                message = "Saved as $clean.rs"
            }
        }
    }

    fun deleteSnippet(name: String) {
        store.delete(name)
        snippets = store.list()
        if (fileName == name) rememberFileName(null)
    }

    override fun onCleared() {
        store.saveScratch(code.text.toString())
    }

    private fun setBuffer(text: String, name: String?, caret: Int = 0) {
        // Goes through edit() so that switching files can be undone.
        code.edit {
            replace(0, length, text)
            selection = TextRange(caret.coerceAtMost(text.length))
        }
        rememberFileName(name)
        output = null
    }

    private fun rememberFileName(name: String?) {
        fileName = name
        prefs.edit().putString(KEY_FILE, name).apply()
    }

    private fun launchJob(label: String, block: suspend () -> Unit) {
        if (isBusy) return
        output = OutputState.Busy(label)
        val started = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: RunnerException) {
                output = OutputState.Failed(e.message ?: "Something went wrong.")
            } catch (e: Exception) {
                output = OutputState.Failed("Unexpected error: ${e.message ?: e.javaClass.simpleName}")
            }
        }
        job = started
    }

    private fun loadConfig() = RunConfig(
        channel = enumOr(prefs.getString(KEY_CHANNEL, null), Channel.STABLE),
        mode = enumOr(prefs.getString(KEY_MODE, null), Mode.DEBUG),
        edition = enumOr(prefs.getString(KEY_EDITION, null), Edition.E2024),
    )

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val KEY_CHANNEL = "channel"
        const val KEY_MODE = "mode"
        const val KEY_EDITION = "edition"
        const val KEY_FILE = "file"
    }
}
