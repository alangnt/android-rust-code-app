# Rust Runner

A small Android app to write, compile and run Rust code from your phone.

- **Editor**: Rust syntax highlighting, line numbers, auto-indent (also splits `{}` onto
  separate lines when you press Enter between them), undo/redo, and a row of symbol keys
  (`{ } ( ) ; : & ' " < > …` plus Tab) above the keyboard.
- **Run**: compiles and runs the code, then shows the program's output and the compiler's
  messages in separate tabs. Errors and warnings are coloured. Tap a location such as
  `src/main.rs:6:23` to jump to that line in the editor.
- **Format**: runs `rustfmt` on the buffer.
- **Build settings**: channel (stable / beta / nightly), mode (debug / release) and
  edition (2015 – 2024).
- **Files**: save snippets as `.rs` files in the app's private storage and open them again.
  The current buffer is saved automatically. Seven examples are included, among them
  traits, iterators, threads and a deliberate compile error.

## How code is compiled

The app sends your code to the official [Rust Playground](https://play.rust-lang.org)
(`POST /execute` and `POST /format`). The Playground compiles and runs it in its sandbox and
returns stdout, stderr and the exit status. As a result:

- an internet connection is needed;
- programs cannot read stdin;
- only the crates the Playground preinstalls (its top ~100 crates) are available;
- code without `fn main` is compiled as a library, so you can still type-check it.

Compiling is behind the `RustRunner` interface (`runner/RustRunner.kt`). A backend that
compiles on the device, for example through a toolchain installed in Termux, only has to
implement `run` and `format`, then be set in `Runners.current`.

## Project layout

```
app/src/main/java/dev/rustrunner/
├── MainActivity.kt
├── runner/      RustRunner interface, PlaygroundRunner (HTTP + JSON)
├── editor/      CodeEditor (Compose), RustHighlighter (tokenizer), EditorOps (auto-indent)
├── data/        SnippetStore (saved .rs files), Examples
└── ui/          MainScreen, MainViewModel, theme
```

Kotlin, Jetpack Compose (Material 3), AGP 9.5, Gradle 9.9, compileSdk 37.2, minSdk 26
(Android 8.0). There are no dependencies beyond AndroidX/Compose. HTTP uses
`HttpURLConnection` and JSON uses the platform's `org.json`.

## Build

Requires JDK 17+ and the Android SDK (set `sdk.dir` in `local.properties` or `ANDROID_HOME`).

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # minified, ~1.4 MB, signed with the debug key
./gradlew testDebugUnitTest    # unit tests + Robolectric UI tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The release build is signed with the debug key so it installs directly. Set up your own
signing config before publishing it anywhere.

## Tests

- `RustHighlighterTest`: tokenizer cases (lifetimes vs char literals, nested comments, raw
  strings, ranges such as `0..10`, unterminated input).
- `EditorOpsTest`: auto-indent, dedent on `}`, line/column to offset.
- `PlaygroundRunnerTest`: request and response JSON, matching the live Playground API.
- `MainScreenTest`: Robolectric drives the real activity with a fake backend: run,
  compile error, tap-to-jump, typing with auto-indent, undo. Screenshots go to
  `app/build/screenshots/`.
