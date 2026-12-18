package dev.rustrunner.data

import java.io.File

/** Saves `.rs` files in the app's private storage. */
class SnippetStore(root: File) {
    private val dir = File(root, "snippets").apply { mkdirs() }
    private val scratch = File(root, "scratch.rs")

    fun list(): List<String> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(EXT) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .map { it.name.removeSuffix(EXT) }

    fun load(name: String): String? = fileFor(name).takeIf { it.exists() }?.readText()

    fun save(name: String, code: String) {
        fileFor(name).writeText(code)
    }

    fun delete(name: String) {
        fileFor(name).delete()
    }

    /** The unsaved buffer, kept so work survives the app being closed. */
    fun loadScratch(): String? = scratch.takeIf { it.exists() }?.readText()

    fun saveScratch(code: String) {
        scratch.writeText(code)
    }

    private fun fileFor(name: String) = File(dir, sanitize(name) + EXT)

    companion object {
        private const val EXT = ".rs"

        /** Keeps names safe to use as file names: letters, digits, `-`, `_` and spaces. */
        fun sanitize(name: String): String =
            name.trim()
                .removeSuffix(EXT)
                .replace(Regex("[^A-Za-z0-9 _-]"), "_")
                .take(64)
                .ifBlank { "untitled" }
    }
}
