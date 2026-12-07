![God Emperor of Emacs](data/GodEmperorOfEmacs.png)

# GodOfEmacs

God of Emacs is a Kotlin plugin that brings a focused subset of Emacs editing commands, numeric
arguments, incremental search, query-replace, and keyboard macros to JetBrains IDE editors.

## Requirements

- IntelliJ IDEA 2026.2 or another compatible IntelliJ Platform IDE (build 262 or newer).
- JDK 25 for building the plugin. The Gradle wrapper downloads the required Gradle version; no
  system Gradle installation is needed.

## Build and test

From the project root, run:

```bash
./gradlew test verifyPlugin buildPlugin
```

The plugin ZIP is created in `build/distributions/`, for example
`build/distributions/GodOfEmacs-0.1.0.zip`. `test` runs the unit and IntelliJ platform tests,
`verifyPlugin` checks compatibility and plugin structure, and `buildPlugin` packages the installable
plugin.

To launch a disposable IDE sandbox with the plugin loaded, run:

```bash
./gradlew runIde
```

Use this sandbox to test key handling without changing the plugins installed in your normal IDE.
The sandbox is configured independently by Gradle and can be discarded after testing.

To launch a local split-mode frontend/backend pair for remote-development testing, run:

```bash
./gradlew runIde -PsplitMode=true
```

## Install into an IntelliJ IDE for testing

1. Build the ZIP with `./gradlew buildPlugin`.
2. In the target IDE, open **Settings/Preferences | Plugins**.
3. Open the gear menu and choose **Install Plugin from Disk…**.
4. Select the ZIP from `build/distributions/` (do not unzip it), then restart the IDE when prompted.
5. Open **Settings/Preferences | Editor | God of Emacs** to enable or disable handling, change or
   reset META, choose the fallback keymap, and enable/disable the extended bindings.

To remove the test build, use **Settings/Preferences | Plugins**, uninstall **God of Emacs**, and
restart the IDE. Installing a newer ZIP over the same plugin replaces the previous installed build.

## Remote Development

God of Emacs is packaged as one ZIP containing a frontend module. In a regular IDE, the platform
loads the module in-process; with JetBrains Gateway, key handling, editor commands, macro state, and
settings run in the JetBrains Client where keyboard input and editor interactions happen. There is
no backend module to install or synchronize.

For a Gateway session, install or enable God of Emacs in the JetBrains Client, then restart the
Client if prompted. When installing from disk, use the same ZIP from `build/distributions/`; the
frontend module descriptor ensures it is loaded on the frontend. A Marketplace installation uses
the plugin's module dependencies to determine where the plugin can run.

The active mark is stored per editor in the frontend and the region are re-applied when the caret or
selection changes, so it remains visible after remote caret updates. Editing, clicking in the editor,
`Ctrl+G`, copying or cutting the region, and starting query-replace deactivate the mark.
Navigation uses selection-aware IDE actions while the mark is active, so arrow and Emacs motion keys
extend the region rather than restoring its previous endpoint.

## Default commands

`Escape` is META by default: press and release `Escape`, then press the command key. In the plugin
settings, **Change…** captures a user-selected META key; **Reset to Default (Escape)** restores the
default. Ordinary keys used as META work as prefixes; Alt/Option, Command, and AltGr can act as
held modifiers.

| Command | Default binding |
| --- | --- |
| Incremental search | `Ctrl+S` |
| Set mark | `Ctrl+Space` |
| Copy region | `META+W` |
| Cut region | `Ctrl+W` |
| Forward/backward word | `META+F` / `META+B` |
| Delete next word | `META+D` |
| Kill line | `Ctrl+K` |
| Undo | `Ctrl+Shift+-` (also `Ctrl+_` and `Ctrl+X U`) |
| Capitalize / lowercase / uppercase word | `META+C` / `META+L` / `META+U` |
| Query-replace | `META+Shift+%` |
| Transpose characters / words | `Ctrl+T` / `META+T` |
| Zap through a character | `META+Z`, then the target character |
| Fill paragraph | `META+Q` |
| List recent buffers | `Ctrl+X Ctrl+B` |
| Find file / buffer in another editor window | `Ctrl+X 4 F` / `Ctrl+X 4 Ctrl+F` / `Ctrl+X 4 B` |
| Start/end macro recording | `Ctrl+X (` / `Ctrl+X )` |
| Move to beginning/end of line (extended bindings) | `Ctrl+A` / `Ctrl+E` |
| Execute last macro | `Ctrl+X E` |

Numeric repeats are entered as `META`, the digits, then the command. For example, `Escape`, `1`,
`0`, `Escape`, `F` moves forward ten words. `META-10 Ctrl+X E` executes the most recently recorded
macro ten times. Only one macro is kept, in memory, and it is replaced by the next non-empty
recording.

`Ctrl+X` is a prefix key: press and release `Ctrl+X`, then press the next key. The plugin's
three-key `Ctrl+X 4 …` commands are also supported. The status bar shows the pending prefix;
`Ctrl+G` cancels it. Plugin bindings take priority, then unbound keys are offered to the selected
fallback keymap while a prefix or numeric argument is pending. With no pending sequence, unbound
keys and shortcuts already bound in the active IDE keymap pass to the IDE unchanged; for example,
`Alt+Enter` continues to open the intention actions even when Alt is configured as META.

The fallback defaults to the IDE's built-in **Emacs** keymap. Change it in the plugin settings to
the **active IDE keymap** or **None**. The fallback runs matching IDE actions (for example,
`Ctrl+X Ctrl+F` opens the IDE's file chooser, `Ctrl+X H` selects all, and `Ctrl+X O` switches
editor splitters); it does not reimplement those actions. If no fallback action matches, a pending
prefix reports that the sequence is undefined. IDE keymaps support at most two strokes, so the
plugin handles its own three-stroke `Ctrl+X 4 …` bindings.

The plugin intercepts its own bindings in main file editors; other unbound keys continue to the IDE.
Some defaults intentionally shadow IDE shortcuts in Windows/Linux keymaps while editing: `Ctrl+S`
(Save All), `Ctrl+W` (Extend Selection), `Ctrl+K` (Commit), `Ctrl+X` (now a prefix), and
`Ctrl+Space` (Basic Completion); use `Ctrl+W` to cut the region. The
extended bindings also use `Ctrl+F/B/N/P/A/E/D`; `Ctrl+E` moves to the end of the line when those
bindings are enabled. Use the IDE menus or Find
Action for those IDE commands, or disable God of Emacs in its settings. Dialogs, consoles, and diff
viewers are not handled by the plugin.

## Release

Before publishing, run the verification and packaging tasks:

```bash
./gradlew test verifyPlugin buildPlugin
```

For a signed Marketplace release, provide signing secrets and a Marketplace publishing token as
environment variables, then run:

```bash
export CERTIFICATE_CHAIN='…full certificate-chain PEM content…'
export PRIVATE_KEY='…private-key PEM content…'
export PRIVATE_KEY_PASSWORD='…'
export PUBLISH_TOKEN='…'
./gradlew signPlugin publishPlugin
```

The Gradle configuration reads these values directly from the environment. Keep them in a secure
CI secret store or local secret manager; never commit them to the repository. `publishPlugin`
uploads the signed plugin to JetBrains Marketplace using the configured token. For a manual release,
publish the ZIP from `build/distributions/` through the Marketplace website instead.
