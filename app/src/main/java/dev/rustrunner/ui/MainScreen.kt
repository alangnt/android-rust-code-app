package dev.rustrunner.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rustrunner.data.Examples
import dev.rustrunner.editor.CodeEditor
import dev.rustrunner.editor.CodeTextStyle
import dev.rustrunner.editor.SymbolKeys
import dev.rustrunner.runner.Channel
import dev.rustrunner.runner.Edition
import dev.rustrunner.runner.Mode
import dev.rustrunner.runner.RunResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: MainViewModel) {
    val snackbar = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showSave by rememberSaveable { mutableStateOf(false) }
    var showOpen by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }
    LaunchedEffect(vm.focusEditorRequest) {
        if (vm.focusEditorRequest > 0) focusRequester.requestFocus()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                title = {
                    Column {
                        Text("Rust Runner", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = (vm.fileName?.let { "$it.rs" } ?: "unsaved") +
                                " · ${vm.config.channel.label} · ${vm.config.edition.api}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    if (vm.isBusy) {
                        IconButton(onClick = vm::cancel) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel")
                        }
                    } else {
                        IconButton(onClick = vm::run) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Run",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    IconButton(onClick = { showOpen = true }) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Open")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("New file") },
                                onClick = { menuOpen = false; vm.newFile() },
                            )
                            DropdownMenuItem(
                                text = { Text("Save as…") },
                                onClick = { menuOpen = false; showSave = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Format (rustfmt)") },
                                enabled = !vm.isBusy,
                                onClick = { menuOpen = false; vm.format() },
                            )
                            DropdownMenuItem(
                                text = { Text("Build settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { menuOpen = false; showSettings = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding(),
        ) {
            CodeEditor(
                state = vm.code,
                focusRequester = focusRequester,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            SymbolBar(
                onKey = vm::insert,
                canUndo = vm.code.undoState.canUndo,
                canRedo = vm.code.undoState.canRedo,
                onUndo = vm::undo,
                onRedo = vm::redo,
            )
            AnimatedVisibility(visible = vm.output != null) {
                vm.output?.let { state ->
                    OutputPanel(
                        state = state,
                        onClose = vm::dismissOutput,
                        onJump = vm::jumpTo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                    )
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(vm, onDismiss = { showSettings = false })
    }
    if (showSave) {
        SaveDialog(
            initial = vm.fileName ?: "",
            onSave = { vm.saveSnippet(it); showSave = false },
            onDismiss = { showSave = false },
        )
    }
    if (showOpen) {
        OpenDialog(
            vm = vm,
            onDismiss = { showOpen = false },
        )
    }
}

@Composable
private fun SymbolBar(
    onKey: (String) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
        ) {
            TextButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.width(44.dp)) {
                Text("↶", fontSize = 20.sp, modifier = Modifier.semantics { contentDescription = "Undo" })
            }
            TextButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.width(44.dp)) {
                Text("↷", fontSize = 20.sp, modifier = Modifier.semantics { contentDescription = "Redo" })
            }
            for (key in SymbolKeys) {
                TextButton(
                    onClick = { onKey(key) },
                    modifier = Modifier.width(if (key == "⇥") 52.dp else 40.dp),
                ) {
                    Text(key, fontFamily = FontFamily.Monospace, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun OutputPanel(
    state: OutputState,
    onClose: () -> Unit,
    onJump: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 2.dp) {
        Column {
            HorizontalDivider()
            when (state) {
                is OutputState.Busy -> Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(state.label)
                }

                is OutputState.Failed -> Column(Modifier.padding(16.dp)) {
                    PanelHeader("Could not run", MaterialTheme.colorScheme.error, onClose)
                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                }

                is OutputState.Finished -> FinishedOutput(state.result, onClose, onJump)
            }
        }
    }
}

@Composable
private fun PanelHeader(title: String, color: Color, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Close output") }
    }
}

@Composable
private fun FinishedOutput(result: RunResult, onClose: () -> Unit, onJump: (Int, Int) -> Unit) {
    // Open on the compiler tab when the build failed, so the error is the first thing shown.
    var tab by remember(result) {
        mutableIntStateOf(if (!result.success && result.stdout.isBlank()) 1 else 0)
    }
    val statusColor = if (result.success) Color(0xFF8FB573) else MaterialTheme.colorScheme.error
    val status = buildString {
        append(if (result.success) "✓ Success" else "✗ ${result.exitDetail.ifBlank { "Failed" }}")
        if (result.durationMs > 0) append(" · ${"%.1f".format(result.durationMs / 1000.0)} s")
    }

    Column {
        Row(
            Modifier.padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(status, color = statusColor, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Close output") }
        }
        PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Output") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Compiler") })
        }
        val text = if (tab == 0) {
            AnnotatedString(result.stdout.ifEmpty { "(no output)" })
        } else {
            styleCompilerOutput(result.stderr, onJump)
        }
        SelectionContainer(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(text, style = CodeTextStyle.copy(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface))
        }
    }
}

private val locationRegex = Regex("""src/(?:main|lib)\.rs:(\d+):(\d+)""")

/** Colours errors and warnings, and turns `src/main.rs:LINE:COL` into links into the editor. */
@Composable
private fun styleCompilerOutput(stderr: String, onJump: (Int, Int) -> Unit): AnnotatedString {
    val errorColor = MaterialTheme.colorScheme.error
    val warnColor = Color(0xFFD6A65C)
    val noteColor = Color(0xFF6FAFBD)
    val linkColor = MaterialTheme.colorScheme.primary
    if (stderr.isBlank()) return AnnotatedString("(no compiler output)")

    return buildAnnotatedString {
        stderr.lines().forEachIndexed { index, line ->
            if (index > 0) append('\n')
            val trimmed = line.trimStart()
            val color = when {
                trimmed.startsWith("error") -> errorColor
                trimmed.startsWith("warning") -> warnColor
                trimmed.startsWith("note") || trimmed.startsWith("help") || trimmed.startsWith("= ") -> noteColor
                else -> null
            }
            var cursor = 0
            for (match in locationRegex.findAll(line)) {
                appendColored(line.substring(cursor, match.range.first), color)
                val (l, c) = match.destructured
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "loc",
                        styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                    ) { onJump(l.toInt(), c.toInt()) },
                ) { append(match.value) }
                cursor = match.range.last + 1
            }
            appendColored(line.substring(cursor), color)
        }
    }
}

private fun AnnotatedString.Builder.appendColored(text: String, color: Color?) {
    if (color == null) append(text) else withStyle(SpanStyle(color = color)) { append(text) }
}

@Composable
private fun SettingsDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val config = vm.config
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("Build settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ChipRow("Channel", Channel.entries, config.channel, { it.label }) {
                    vm.updateConfig(config.copy(channel = it))
                }
                ChipRow("Mode", Mode.entries, config.mode, { it.label }) {
                    vm.updateConfig(config.copy(mode = it))
                }
                ChipRow("Edition", Edition.entries, config.edition, { it.api }) {
                    vm.updateConfig(config.copy(edition = it))
                }
                Text(
                    "Code is compiled and run on the ${vm.runnerName} (play.rust-lang.org), " +
                        "so an internet connection is needed. Programs cannot read stdin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun <T> ChipRow(label: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (option in options) {
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(name(option)) },
                )
            }
        }
    }
}

@Composable
private fun SaveDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save as") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("File name") },
                suffix = { Text(".rs") },
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun OpenDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Open") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionLabel("Saved files")
                if (vm.snippets.isEmpty()) {
                    Text(
                        "Nothing saved yet. Use Save as… from the menu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                for (name in vm.snippets) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { vm.openSnippet(name); onDismiss() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("$name.rs", fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth())
                        }
                        IconButton(onClick = { vm.deleteSnippet(name) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete $name")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SectionLabel("Examples")
                for (example in Examples.all) {
                    TextButton(
                        onClick = { vm.loadExample(example); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(example.title, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(top = 4.dp, bottom = 4.dp),
    )
}
