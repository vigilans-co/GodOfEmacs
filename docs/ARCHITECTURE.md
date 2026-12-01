# God of Emacs — Architecture & Implementation Guide

**Audience:** the engineer/agent (Claude Opus 5.5) implementing the plugin in Kotlin.
**Input:** [`PROMPT_SPECIFICATION.md`](PROMPT_SPECIFICATION.md) (the *spec*). If this document and the spec
disagree, **the spec wins** — and the disagreement is a bug in this document.

**How to read this document**

* **MUST / MUST NOT** — required for correctness or to satisfy the spec.
* **SHOULD** — the recommended design; deviate only with a concrete reason.
* Code blocks are *reference sketches*: the behaviour they describe is normative, the exact code is not.
  Nothing in them has been compiled.
* Platform facts marked **[verified]** were read in the `intellij-community` sources (branch `262`,
  the target, and `master`), the official plugin template and the SDK docs on 2026-12-01. Everything
  else is from general platform knowledge and MUST be confirmed by compiling against the target SDK
  (see [§15](#15-verify-at-implementation-time)).

---

## Table of contents

1. [Requirements and scope](#1-requirements-and-scope)
2. [Technology baseline and project layout](#2-technology-baseline-and-project-layout)
3. [Architecture overview](#3-architecture-overview)
4. [Key design decisions](#4-key-design-decisions)
5. [Input pipeline](#5-input-pipeline)
6. [Keymap](#6-keymap)
7. [Commands](#7-commands)
8. [Modal sessions: incremental search and query-replace](#8-modal-sessions-incremental-search-and-query-replace)
9. [Keyboard macros](#9-keyboard-macros)
10. [Settings, persistence and the META key UI](#10-settings-persistence-and-the-meta-key-ui)
11. [Echo area (user feedback)](#11-echo-area-user-feedback)
12. [Threading, undo, lifecycle, error handling](#12-threading-undo-lifecycle-error-handling)
13. [Testing strategy](#13-testing-strategy)
14. [Implementation order](#14-implementation-order)
15. [Verify at implementation time](#15-verify-at-implementation-time)
16. [Pitfalls checklist](#16-pitfalls-checklist)
17. [Assumptions to confirm with the product owner](#17-assumptions-to-confirm-with-the-product-owner)

---

## 1. Requirements and scope

### 1.1 Traceability to the spec

| # | Spec requirement | Where it is designed |
|---|------------------|----------------------|
| R1 | Kotlin JetBrains plugin emulating a small Emacs subset | §2, §3 |
| R2 | `Escape` is the default META key | §5.4, §5.5 |
| R3 | Settings UI lets the user *press a key* to choose META; reset to default | §10.3 |
| R4 | Default bindings: `C-s`, `C-SPC`, `M-w`, `C-w`, `M-f`, `M-b`, `M-d`, `C-k`, `C-_`, `M-c`, `M-l`, `M-u`, `M-%` | §6.2, §7.4 |
| R5 | Query-replace defaults to the word under the cursor; user enters the replacement | §8.3 |
| R6 | Macro: `C-x (` starts, `C-x )` ends, `C-x e` executes; one macro, in memory only, new overwrites old | §9 |
| R7 | Command repeat: `META-<number> <command>` (e.g. `ESC 1 0 ESC f` → forward 10 words) | §5.5, §7.2 |
| R8 | `META-<number> C-x e` executes the macro that many times | §9.4 |

### 1.2 Notation

`C-x` = hold **Control** and press `x`. `M-x` = **META** + `x`, which with the default META key means
*press and release `Escape`, then press `x`*. `S-` = Shift. `SPC`, `RET`, `DEL` (Backspace) as in Emacs.
The spec's "control-shift-_" is `C-_` (on a US layout `_` already requires Shift), and
"META-SHIFT-%" is `M-%`.

### 1.3 Deliberate deviations from GNU Emacs (mandated by the spec)

| Key | GNU Emacs | This plugin (per spec) |
|-----|-----------|------------------------|
| `C-x` | prefix for many commands | plugin bindings take priority; otherwise the configured IDE keymap handles matching sequences |
| numeric argument | `C-u N`, `M-N`, `C-N` | `M-N` only |

### 1.4 Non-goals for v1

* Full GNU Emacs emulation. The IDE fallback delegates supported shortcuts to IDE actions; it does not reproduce Emacs minibuffer, buffer/window, rectangle, or register semantics.
* General `C-c …` sequences, or arbitrary three-stroke sequences from IDE keymaps (the platform keymap API supports at most two strokes). The plugin's own `C-x 4 …` commands are three strokes.
* Kill-ring browsing (`M-y`); the "kill ring" is the IDE clipboard (which already keeps history).
* Negative arguments (`M--`), `C-u`.
* Named/persisted macros, macro editing.
* Regex search/replace.
* Editors other than main file editors (dialogs, consoles, diff viewers, commit message field).
* Remote Development / split-mode specifics.

---

## 2. Technology baseline and project layout

### 2.1 Versions

| Item | Value | Notes |
|------|-------|-------|
| Target platform | IntelliJ Platform **2026.2** (branch `262`) | **[verified]** current template builds against `intellijIdea("2026.2.5")` |
| `since-build` | `262` | may be lowered to `253`, see below |
| JDK / JVM target | **25** | **[verified]** the SDK docs list Java 25 for branch `262` (21 up to `261`); the repo's `.idea/misc.xml` is already on JDK 25 |
| Kotlin Gradle plugin | `2.4.21` | **[verified]** template value; 2026.2 bundles stdlib 2.4.0 |
| IntelliJ Platform Gradle Plugin | `2.20.x` | **[verified]** `2.20.1` in template |
| Gradle wrapper | `9.9.x` | **[verified]** template value |
| Test framework | JUnit 4 + `TestFrameworkType.Platform` | `BasePlatformTestCase` |

The only API in this design that is sensitive to the platform version is
`IdeEventQueue.NonLockedEventDispatcher`, which exists since **2025.3 (253)** **[verified]**.
Compatibility can therefore be widened to `253+` later by compiling against 2025.3 with a JVM 21
toolchain; do not attempt this in v1.

The plugin MUST depend only on `com.intellij.modules.platform` and `com.intellij.modules.lang`
so it loads in every IntelliJ-based IDE. It MUST NOT bundle the Kotlin stdlib or coroutines.

**Start from the official template** (<https://github.com/JetBrains/intellij-platform-plugin-template>)
and copy its Gradle files verbatim rather than typing them from memory; then reduce to:

```kotlin
// settings.gradle.kts
rootProject.name = "GodOfEmacs"

pluginManagement {
    plugins {
        id("org.jetbrains.kotlin.jvm") version "2.4.21"
        id("org.jetbrains.intellij.platform") version "2.20.1"
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
```

Repositories are declared in `build.gradle.kts`, not in `dependencyResolutionManagement`:
the settings-level `repositories {}` is still `@Incubating` in Gradle 9.9, while the
project-level block is stable.

```kotlin
// build.gradle.kts
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform")
}

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

kotlin { jvmToolchain(25) }

dependencies {
    testImplementation("junit:junit:4.13.2")
    intellijPlatform {
        intellijIdea("2026.2.5")
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "262"
            untilBuild = provider { null }   // open-ended
        }
    }
    pluginVerification { ides { recommended() } }
}
```

```properties
# gradle.properties
group = co.vigilans.godofemacs
version = 0.1.0
kotlin.stdlib.default.dependency = false
org.gradle.configuration-cache = true
org.gradle.caching = true
```

### 2.2 Source layout

Base package: `co.vigilans.godofemacs` (assumption A1, §17).

```
src/main/kotlin/co/vigilans/godofemacs/
  input/      EmacsEventDispatcher, KeyProcessor, KeyTranslator, KeyChord, MetaKey,
              EditorTagger, PassThroughGuards
  keymap/     EmacsKeymap, DefaultBindings, ChordNotation, FallbackKeymap
  command/    EmacsCommand, CommandContext, CommandResult, CommandRegistry, CommandRunner,
              MotionCommands, KillCommands, CaseCommands, MarkCommands, UndoCommand,
              MacroCommands, SearchCommands, EditCommands, DelegatingCommand, IdeActionInvoker
  text/       WordScanner, CaseConverter, TextSearch, KillLine, Transpose, ZapToChar          (pure Kotlin, no platform types
                                                                          except Document in KillLine)
  modal/      ModalSession, ISearchSession, QueryReplaceSession, QueryReplaceDialog, ZapToCharSession
  macro/      MacroStep, MacroRecorder, MacroPlayer, MacroRecordingListener
  state/      EmacsSession                                               (app service: all runtime state)
  settings/   EmacsSettings, EmacsConfigurable, MetaKeyCaptureDialog, MetaKeyValidator
  ui/         EchoArea, EchoAreaWidget, EchoAreaWidgetFactory
  EmacsStartupActivity.kt, GodOfEmacsBundle.kt, ToggleEmacsAction.kt
src/main/resources/
  META-INF/plugin.xml
  messages/GodOfEmacsBundle.properties
src/test/kotlin/co/vigilans/godofemacs/…   (mirrors main)
```

### 2.3 `plugin.xml`

```xml
<idea-plugin>
  <id>co.vigilans.godofemacs</id>
  <name>God of Emacs</name>
  <vendor>Vigilans</vendor>
  <description><![CDATA[Emacs key bindings, keyboard macros and command repeats for JetBrains IDEs.]]></description>

  <depends>com.intellij.modules.platform</depends>
  <depends>com.intellij.modules.lang</depends>

  <resource-bundle>messages.GodOfEmacsBundle</resource-bundle>

  <extensions defaultExtensionNs="com.intellij">
    <postStartupActivity implementation="co.vigilans.godofemacs.EmacsStartupActivity"/>
    <editorFactoryListener implementation="co.vigilans.godofemacs.input.EditorTagger"/>
    <applicationConfigurable parentId="editor"
                             id="co.vigilans.godofemacs.settings"
                             instance="co.vigilans.godofemacs.settings.EmacsConfigurable"
                             bundle="messages.GodOfEmacsBundle" key="settings.display.name"/>
    <statusBarWidgetFactory id="GodOfEmacs.EchoArea"
                            implementation="co.vigilans.godofemacs.ui.EchoAreaWidgetFactory"/>
  </extensions>

  <applicationListeners>
    <listener class="co.vigilans.godofemacs.macro.MacroRecordingListener"
              topic="com.intellij.openapi.actionSystem.ex.AnActionListener"/>
  </applicationListeners>

  <actions>
    <!-- No default shortcut: discoverable through Find Action, assignable in Settings | Keymap. -->
    <action id="GodOfEmacs.Toggle" class="co.vigilans.godofemacs.ToggleEmacsAction"/>
  </actions>
</idea-plugin>
```

Services (`EmacsSettings`, `EmacsSession`, `EchoArea`, `DispatcherInstaller`) use the `@Service`
annotation and need no XML. The plugin MUST stay *dynamic* (installable without restart): no
static mutable state, every listener bound to a `Disposable` or declared in XML.

---

## 3. Architecture overview

```
 AWT KeyEvent / MouseEvent
        │
        ▼
 IdeEventQueue ──► IdePopupManager          (an active popup gets the event first)
        │
        ▼
 EmacsEventDispatcher : IdeEventQueue.NonLockedEventDispatcher        installed once per application
        │   plugin enabled?   focus owner is a tagged main editor?
        ▼
 KeyProcessor  — the input state machine (§5.5) ───────────────────────────────────────────────┐
        │ 1. active ModalSession (I-search / query-replace) sees the key first                 │
        │ 2. META prefix + numeric argument  (PrefixState)                                     │
        │ 3. KeyTranslator → plugin keymap → IDE fallback keymap → IDE action                  │
        ▼                                                                                      │
 CommandRunner ──► EmacsCommand.execute(CommandContext)                                        │
        │              │                                                                       │
        │              └──► Editor / Document / KillRingUtil / UndoManager / IDE actions       │
        ▼                                                                                      │
 MacroRecorder ◄── MacroRecordingListener (AnActionListener: typing and pass-through IDE actions)
        ▲                                                                                      │
        └── MacroPlayer (replays MacroSteps through CommandRunner / TypedAction / ActionManager)
                                                                                               │
 dispatch() returned false ──► event continues to the normal IDE keymap (IdeKeyEventDispatcher)◄┘
```

| Component | Responsibility | State it owns |
|-----------|----------------|---------------|
| `EmacsEventDispatcher` | AWT adapter. Finds the focused eligible editor, delegates to `KeyProcessor`, never throws. | none |
| `KeyProcessor` | Decides for every key event: consume or pass through. Implements META, numeric argument, typed-event swallowing. | `swallowTyped`, `metaHeld` |
| `KeyTranslator` | Pure function: `KeyEvent` → ordered `KeyChord` candidates; digit detection. | none |
| `EmacsKeymap` | Immutable map from plugin key sequences to commands, built from defaults + overrides. | none |
| `FallbackKeymap` | Resolves unbound shortcuts against the configured `Emacs`, active, or no fallback map. | none |
| `EmacsCommand` + `CommandRegistry` | One object per Emacs command; registry maps id → command. | none |
| `CommandRunner` | Executes a command, reports failures to the echo area, records it into the macro. | none |
| `ModalSession` | Temporary key-capturing modes (I-search, query-replace). | per session |
| `MacroRecorder` / `MacroPlayer` | Record semantic steps; replay them. | steps being recorded |
| `EmacsSession` (app service) | **All transient runtime state** in one place. | prefix state, modal session, last macro, last search string |
| `EmacsSettings` (app service) | Persisted configuration. | enabled, META key, fallback map, binding overrides |
| `EchoArea` | Status-bar feedback ("ESC-", "Arg: 10", "I-search: foo", errors). | current message |

Layering rule: `text/` depends on nothing; `command/`, `modal/`, `macro/` depend on the platform
editor API; only `input/` knows about AWT events; only `settings/` and `ui/` build Swing UI.

---

## 4. Key design decisions

### D1 — Intercept keys in an `IdeEventQueue` dispatcher, not through the IDE keymap

*Chosen:* one `IdeEventQueue.NonLockedEventDispatcher` that sees key events before the IDE keymap,
plus a plugin-owned keymap and command table.

*Why not register `AnAction`s with `<keyboard-shortcut>`?*

1. META is a **logical, user-selectable** key that is either a prefix key (`Escape`) or a held
   modifier (Option/Alt). The IDE keymap cannot express that.
2. `ESC 1 0 ESC f` needs an input state machine that runs *before* command dispatch.
3. The spec's defaults must hold regardless of the active IDE keymap and OS. `Ctrl+S`, `Ctrl+W`,
   `Ctrl+K`, `Ctrl+E`, `Ctrl+Space` are all taken in the default Windows/Linux keymap; shortcut
   conflicts are resolved unpredictably.
4. Macro recording becomes uniform: every command passes through one choke point.

*Cost, accepted:* bindings are not visible under *Settings | Keymap* (the plugin has its own
table), and inside main editors the plugin's bindings shadow IDE shortcuts on the same keys.
Mitigations: strict editor scoping (§5.2), a global enable switch, the `GodOfEmacs.Toggle`
action, and pass-through for idle unbound keys and native shortcuts on a held META modifier.

### D2 — The mark is the platform's *sticky selection*

`EditorEx.setStickySelection(true)` anchors a selection at the caret; from then on **every** caret
movement (ours or the IDE's: arrows, Page Down, mouse-free navigation) extends it. **[verified]**:
`EditorImpl` re-applies the selection in a caret listener, `CaretImpl.removeSelection()` is a
no-op while sticky, any document change switches sticky mode off, and switching it off removes
the selection. This is exactly Emacs' transient mark and costs zero code. `MarkCommands` wraps it
so the mechanism can be swapped later.

### D3 — The kill ring is the platform's `KillRingUtil` + clipboard

`com.intellij.openapi.editor.actions.KillRingUtil` **[verified]** provides
`cut(editor, start, end)` and `copyToKillRing(editor, start, end, cut)`. It puts a
`KillRingTransferable` on the clipboard, which the platform merges with an adjacent previous kill
(so `C-k C-k C-k` yanks back as one block) and it deactivates the sticky selection. `C-y` is the
IDE paste action. No custom kill ring.

### D4 — Macros record *semantic steps*, not raw key events

Replaying raw `KeyEvent`s through the event queue is asynchronous and focus-dependent. Instead the
macro is a `List<MacroStep>` (run command X with arg N / insert text / invoke IDE action / search /
replace), replayed synchronously (§9).

### D5 — I-search and query-replace are plugin-owned *modal sessions*

They keep focus in the editor and are driven by the same dispatcher, giving real Emacs behaviour
(`C-s` again = next match, `C-g` = back to origin, `y`/`n`/`!`/`q`) and making them recordable.
The IDE's Find bar is not used.

### D6 — Everything decided on `KEY_PRESSED`

`KEY_TYPED` events are never interpreted; they are only swallowed when their `KEY_PRESSED` was
consumed (§5.7). This avoids split logic and makes the state machine testable with single events.

---

## 5. Input pipeline

### 5.1 Installing the dispatcher

**[verified]** Since 2025.3 `IdeEventQueue` has two overloads: `addDispatcher(EventDispatcher, Disposable?)`,
which is deprecated ("Use version for NonLockedEventDispatcher"), and
`addDispatcher(NonLockedEventDispatcher, Disposable?)`. Use the second. Such dispatchers are called
on the EDT **without the write-intent lock** (see §12.1) and **after** `IdePopupManager` — an
active popup gets the event first.

The two interfaces are declared differently per branch, which constrains how the dispatcher is written:

| Branch | Declaration | Consequence |
|--------|-------------|-------------|
| `253` – `263` (incl. target `262`) | `fun interface EventDispatcher`; `interface NonLockedEventDispatcher : EventDispatcher` (a plain marker interface) | no SAM constructor for `NonLockedEventDispatcher` — a lambda would bind to the deprecated, locked overload |
| `master` | `fun interface NonLockedEventDispatcher`; `@Deprecated fun interface EventDispatcher : NonLockedEventDispatcher` | hierarchy inverted, `EventDispatcher` itself deprecated |

Code that is correct on both: declare a **class or `object :` expression** whose only supertype is
`IdeEventQueue.NonLockedEventDispatcher`, and pass it with that static type (never through a
variable typed `EventDispatcher`, never as a lambda).

```kotlin
@Service(Service.Level.APP)
class DispatcherInstaller : Disposable {
    private val installed = AtomicBoolean()

    fun ensureInstalled() {
        if (!installed.compareAndSet(false, true)) return
        EditorTagger.tagExistingEditors()
        IdeEventQueue.getInstance().addDispatcher(EmacsEventDispatcher(service<EmacsSession>().processor), this)
    }

    override fun dispose() {}          // the queue removes the dispatcher when this service is disposed
}

class EmacsStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) = service<DispatcherInstaller>().ensureInstalled()
}
```

```kotlin
private val LOG = logger<EmacsEventDispatcher>()

internal class EmacsEventDispatcher(private val processor: KeyProcessor) : IdeEventQueue.NonLockedEventDispatcher {
    override fun dispatch(e: AWTEvent): Boolean {
        try {
            if (e is MouseEvent) {
                if (e.id == MouseEvent.MOUSE_PRESSED) processor.onMousePressed()
                return false
            }
            if (e !is KeyEvent) return false
            if (!EmacsSettings.getInstance().state.enabled) return false
            return processor.process(e, EditorTagger.focusedEditor())
        }
        catch (t: ProcessCanceledException) { throw t }
        catch (t: Throwable) {
            LOG.error(t)                 // never let an exception escape into the event queue
            processor.resetAll()
            return false
        }
    }
}
```

Returning `true` means "consumed": the IDE and the focused component never see the event.

### 5.2 Which editors are handled (`EditorTagger`)

The dispatcher runs for every keystroke in the whole IDE, so the "is this ours?" test MUST be
O(1), lock-free and use no implementation classes. Tag eligible editors when they are created:

```kotlin
internal class EditorTagger : EditorFactoryListener {
    override fun editorCreated(event: EditorFactoryEvent) = tag(event.editor)

    override fun editorReleased(event: EditorFactoryEvent) {
        event.editor.contentComponent.putClientProperty(KEY, null)
        serviceIfCreated<EmacsSession>()?.editorReleased(event.editor)
    }

    companion object {
        private const val KEY = "GodOfEmacs.editor"

        fun isEligible(editor: Editor): Boolean =
            editor.editorKind == EditorKind.MAIN_EDITOR && !editor.isOneLineMode

        private fun tag(editor: Editor) {
            if (isEligible(editor)) editor.contentComponent.putClientProperty(KEY, editor)
        }

        fun tagExistingEditors() = EditorFactory.getInstance().allEditors.forEach(::tag)

        fun focusedEditor(): Editor? {
            val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner as? JComponent
            return (owner?.getClientProperty(KEY) as? Editor)?.takeUnless { it.isDisposed }
        }
    }
}
```

`isEligible` is the single place that defines scope. Dialog text fields, consoles and diff
viewers are excluded on purpose: `Escape` must keep closing dialogs.

### 5.3 `KeyChord` and `KeyTranslator`

```kotlin
sealed interface Key {
    /** A physical key identified by its `KeyEvent.VK_*` code: letters, digits, named keys. */
    data class Code(val vk: Int) : Key
    /** A produced character: punctuation such as `(` `)` `_` `%`. Layout independent, Shift already applied. */
    data class Symbol(val ch: Char) : Key
}

data class KeyChord(val key: Key, val ctrl: Boolean = false, val meta: Boolean = false, val shift: Boolean = false)
```

`meta` is the **logical** META (Escape prefix or held modifier), never `KeyEvent.META_DOWN_MASK`.
Chords involving a physical Alt or Cmd that is *not* the META key are never ours.

Why two key kinds: letters must be matched by key code (`Ctrl+K` produces the control character
`0x0B`, Option+F on macOS produces `ƒ`), while punctuation is best matched by the produced
character (`(` is Shift+9 on US, Shift+8 on German, unshifted on AZERTY). Because some platforms
do not report `keyChar` while Control is held, punctuation defaults also carry a US-layout
key-code fallback (§6.2).

```kotlin
internal object KeyTranslator {
    /** Ordered candidates to look up; first hit wins. Empty list = "not ours". */
    fun candidates(e: KeyEvent, metaActive: Boolean, meta: MetaKey): List<KeyChord> {
        val mods = e.modifiersEx and meta.modifierMask.inv()          // remove the bit of a modifier-kind META
        // AltGr = text input, never a chord; unbound Alt/Cmd chords belong to the IDE.
        if (mods and (InputEvent.ALT_GRAPH_DOWN_MASK or InputEvent.ALT_DOWN_MASK or InputEvent.META_DOWN_MASK) != 0) return emptyList()
        val ctrl = mods and InputEvent.CTRL_DOWN_MASK != 0
        val shift = mods and InputEvent.SHIFT_DOWN_MASK != 0

        val out = ArrayList<KeyChord>(3)
        val ch = e.keyChar
        if (ch != KeyEvent.CHAR_UNDEFINED && ch > ' ' && ch != '\u007f' && !ch.isLetterOrDigit()) {
            out += KeyChord(Key.Symbol(ch), ctrl, metaActive)                           // 1. by character
        }
        if (e.keyCode != KeyEvent.VK_UNDEFINED) {
            out += KeyChord(Key.Code(e.keyCode), ctrl, metaActive, shift)               // 2. by key code
            if (shift && e.keyCode in KeyEvent.VK_A..KeyEvent.VK_Z) {
                out += KeyChord(Key.Code(e.keyCode), ctrl, metaActive, shift = false)   // 3. M-F ≡ M-f
            }
        }
        return out
    }

    /** A key that just types a character: no Ctrl/Alt/Cmd (AltGr counts as typing). */
    fun isPlainPrintable(e: KeyEvent, meta: MetaKey): Boolean { /* keyChar >= ' ', != DEL, != CHAR_UNDEFINED, no command modifiers */ }

    /** Digit for the numeric argument, or null. */
    fun digitOf(e: KeyEvent, metaHeld: Boolean, meta: MetaKey): Int? {
        if (e.isControlDown || hasForeignModifiers(e, meta)) return null
        if (!metaHeld) return if (e.keyChar in '0'..'9') e.keyChar - '0' else null    // works on AZERTY (shifted digits)
        if (e.isShiftDown) return null                                                // Option+digit: keyChar is useless
        return when (e.keyCode) {
            in KeyEvent.VK_0..KeyEvent.VK_9 -> e.keyCode - KeyEvent.VK_0
            in KeyEvent.VK_NUMPAD0..KeyEvent.VK_NUMPAD9 -> e.keyCode - KeyEvent.VK_NUMPAD0
            else -> null
        }
    }

    fun isBareModifier(e: KeyEvent): Boolean =
        e.keyCode in setOf(KeyEvent.VK_SHIFT, KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_META,
                           KeyEvent.VK_ALT_GRAPH, KeyEvent.VK_WINDOWS, KeyEvent.VK_CAPS_LOCK)
}
```

Rule 3 (Shift translation for letters only) makes the spec's example `META-10 META-F` work whether
or not Shift is held, without letting `C-S-9` degrade to `C-9`.

### 5.4 The META key model

```kotlin
data class MetaKey(val keyCode: Int, val location: Int) {
    /** Held like Ctrl (Alt/Option, Cmd, AltGr) vs. pressed-and-released before the next key (Escape, F13, …). */
    val isModifier: Boolean get() = keyCode in MODIFIER_CODES

    val modifierMask: Int get() = when (keyCode) {
        KeyEvent.VK_ALT -> InputEvent.ALT_DOWN_MASK
        KeyEvent.VK_META -> InputEvent.META_DOWN_MASK
        KeyEvent.VK_ALT_GRAPH -> InputEvent.ALT_GRAPH_DOWN_MASK
        else -> 0
    }

    fun matches(e: KeyEvent): Boolean =
        e.keyCode == keyCode && (location == KeyEvent.KEY_LOCATION_UNKNOWN || e.keyLocation == location)

    companion object {
        val DEFAULT = MetaKey(KeyEvent.VK_ESCAPE, KeyEvent.KEY_LOCATION_UNKNOWN)
        private val MODIFIER_CODES = setOf(KeyEvent.VK_ALT, KeyEvent.VK_META, KeyEvent.VK_ALT_GRAPH)

        fun from(state: EmacsSettings.State): MetaKey = MetaKey(state.metaKeyCode, state.metaKeyLocation)
    }
}
```

| Kind | Examples | How `M-f` is typed | Unbound `M-<key>` |
|------|----------|--------------------|-------------------|
| **Prefix** (default) | `Escape`, `F13`, `Insert`, `Pause` | tap META, then `f` (holding META also works) | swallowed, "M-z is undefined" |
| **Modifier** | Left Option, Right Alt, Cmd | hold META, press `f` | native IDE shortcuts are passed through; otherwise the selected fallback map may handle it |

For modifier-kind keys the *location* (left/right) is always stored, so macOS users can make Left
Option = META and keep Right Option for special characters. Because `modifiersEx` cannot tell
left from right, `KeyProcessor` tracks `metaHeld` from the META key's own press/release events and
clears it when a later event no longer carries the modifier bit (missed release after focus loss).
The META key's own press/release events are never consumed in modifier mode.

**`Escape` double duty.** In prefix mode the first `Escape` is consumed, so it no longer reaches
the IDE. Rules that keep the IDE usable:

* `ESC ESC` — the second `Escape` is **passed through**, giving the normal IDE Escape (clear
  selection, remove extra carets, hide hints).
* `PassThroughGuards.mustPassThrough(editor, e)` returns `true` — and the `Escape` goes straight
  to the IDE — when nothing is pending and either a completion lookup
  (`LookupManager.getActiveLookup(editor) != null`) or a live template
  (`TemplateManager.getInstance(project).getActiveTemplate(editor) != null`) is active.
* There is **no timeout**; the echo area shows `ESC-` while the prefix is pending.

### 5.5 The state machine (`KeyProcessor`)

Runtime prefix state, stored in `EmacsSession`:

```kotlin
data class PrefixState(val metaPending: Boolean = false, val arg: Int? = null) {
    val isIdle: Boolean get() = !metaPending && arg == null
}
const val MAX_PREFIX_ARG = 9999
```

Decision table for `KEY_PRESSED` with focus in an eligible editor, evaluated top to bottom:

| # | Condition | Action | Consumed |
|---|-----------|--------|----------|
| 1 | modifier-kind META key itself | `metaHeld = true` | no |
| 2 | bare modifier key (Shift, Ctrl, …) | nothing | no |
| 3 | a `ModalSession` is active | `modal.handleKey()`; if it answers `CONSUMED` stop, if `EXIT_AND_REPROCESS` continue with row 4 | — |
| 4 | prefix-kind META key, `metaPending` already set (`ESC ESC`) | reset prefix | **no** (IDE gets Escape) |
| 5 | prefix-kind META key, idle, guard says pass through | nothing | no |
| 6 | prefix-kind META key otherwise | `metaPending = true` (keep `arg`) | yes |
| 7 | digit, and (`metaPending` or `metaHeld` or `arg != null`) | `arg = min((arg ?: 0) * 10 + d, MAX)`, `metaPending = false` | yes |
| 8 | idle, META not held, plain printable key | **fast path** — ordinary typing | no |
| 9 | chord resolves to a plugin command whose `isApplicable(ctx)` is true | reset prefix **first**, then run with `arg` | yes |
| 10 | no plugin command; a prefix/argument is pending, or META is held and the active IDE keymap does not bind this real stroke; configured fallback has a match | reset prefix; run the first available IDE action `arg` times and record it as one macro step | yes |
| 11 | no fallback action; an unbound prefix is pending | reset; echo "`M-x` is undefined" or "`C-x <key>` is undefined" | yes |
| 12 | unbound, `arg != null`, plain printable key | reset; self-insert the character `arg` times | yes |
| 13 | unbound otherwise, including an idle key or a native shortcut bound in the active IDE keymap | reset prefix (echo "argument discarded" if there was one) | no |

Walk-through of the spec example `META-10 META-F` with default settings — keys `ESC 1 0 ESC f`:
row 6 (`metaPending`), row 7 (`arg=1`), row 7 (`arg=10`), row 6 (`metaPending`, `arg=10`),
row 9 (`M-f` → `forward-word` with `arg=10`). `ESC 1 0 C-x e` keeps `arg=10` while `C-x` is
pending (§6.1) and ends with `kmacro-call-macro`, `arg=10`.

Reference implementation:

```kotlin
internal class KeyProcessor(
    private val session: EmacsSession,
    private val settings: () -> EmacsSettings.State,
    private val keymap: () -> EmacsKeymap,
    private val runner: CommandRunner,
    private val guards: PassThroughGuards,
    private val echo: EchoArea,
) {
    private var swallowTyped = false
    private var metaHeld = false

    fun process(e: KeyEvent, editor: Editor?): Boolean = when (e.id) {
        KeyEvent.KEY_TYPED -> swallowTyped                      // independent of focus and editor, see §5.7
        KeyEvent.KEY_RELEASED -> { if (MetaKey.from(settings()).matches(e)) metaHeld = false; false }
        KeyEvent.KEY_PRESSED -> onPressed(e, editor).also { swallowTyped = it }
        else -> false
    }

    private fun onPressed(e: KeyEvent, editor: Editor?): Boolean {
        val meta = MetaKey.from(settings())
        if (meta.isModifier) {
            if (meta.matches(e)) { metaHeld = true; return false }                         // row 1
            if (metaHeld && e.modifiersEx and meta.modifierMask == 0) metaHeld = false
        }
        if (KeyTranslator.isBareModifier(e)) return false                                  // row 2
        if (editor == null) { session.abandon(); return false }                            // focus is elsewhere

        // Fast path BEFORE taking any lock: this runs for every typed character.         // row 8
        if (session.modal == null && session.prefix.isIdle && !metaHeld &&
            KeyTranslator.isPlainPrintable(e, meta)) return false

        return WriteIntentReadAction.compute(Computable { handle(e, editor, meta) })       // §12.1
    }

    private fun handle(e: KeyEvent, editor: Editor, meta: MetaKey): Boolean {
        session.modal?.let { modal ->                                                      // row 3
            if (modal.editor !== editor) session.finishModal()
            else if (modal.handleKey(e, meta) == ModalResult.CONSUMED) return true
        }
        echo.clearTransient()
        val prefix = session.prefix

        if (!meta.isModifier && meta.matches(e)) {
            if (prefix.metaPending) { session.resetPrefix(); return false }                // row 4
            if (prefix.isIdle && guards.mustPassThrough(editor, e)) return false           // row 5
            session.prefix = prefix.copy(metaPending = true); return true                  // row 6
        }

        val metaActive = prefix.metaPending || metaHeld
        if (metaActive || prefix.arg != null) {
            KeyTranslator.digitOf(e, metaHeld, meta)?.let { d ->                           // row 7
                session.prefix = PrefixState(arg = minOf((prefix.arg ?: 0) * 10 + d, MAX_PREFIX_ARG))
                return true
            }
        }

        val ctx = CommandContext(editor, prefix, session)
        val candidates = KeyTranslator.candidates(e, metaActive, meta)
        val command = candidates
            .firstNotNullOfOrNull { keymap().lookup(it) }
            ?.takeIf { it.isApplicable(ctx) }
        val fallbackIsPending = prefix.keys.isNotEmpty() || prefix.metaPending || prefix.arg != null
        val fallbackAllowed = fallbackIsPending || (metaHeld && !FallbackKeymap.activeKeymapBinds(e))
        val fallbackActions = if (command == null && fallbackAllowed) {
            FallbackKeymap.actionIds(settings().fallbackKeymap, prefix.keys, prefix.metaPending, metaHeld, e, candidates)
        } else emptyList()

        session.resetPrefix()               // BEFORE executing: a command may open a dialog (nested event loop)
        if (command != null) { runner.run(command, ctx); return true }                     // row 9
        if (fallbackActions.isNotEmpty() && runner.runIdeAction(editor, fallbackActions, prefix.arg ?: 1, e)) return true // row 10

        return when {
            prefix.metaPending -> { echo.transient("${describe(e)} is undefined"); true }  // row 10
            prefix.arg != null && KeyTranslator.isPlainPrintable(e, meta) -> {
                runner.selfInsert(editor, e.keyChar, prefix.arg); true                     // row 11
            }
            else -> false                                                                  // row 12
        }
    }

    /** A mouse click ends any pending key sequence, as in Emacs. */
    fun onMousePressed() { if (!session.prefix.isIdle || session.modal != null) session.abandon() }

    fun resetAll() { session.abandon(); swallowTyped = false; metaHeld = false }
}
```

`session.abandon()` = reset the prefix and finish (accept) any modal session.
`session.prefix` setters MUST refresh the echo area (`ESC-`, `Arg: 10`, `Arg: 10 ESC-`).

### 5.6 Pass-through principle

An unbound key in the idle state continues to the IDE untouched. When a plugin prefix is pending,
the configured fallback gets the first chance to resolve it; if no action matches, the sequence is
consumed and reported as undefined. Arrow keys, Enter, Backspace, Tab, and IDE shortcuts not
shadowed by the plugin or a matching fallback action continue to behave as configured.

### 5.7 Swallowing `KEY_TYPED`

A consumed `KEY_PRESSED` is usually followed by a `KEY_TYPED` for the same key (`f` after `ESC f`,
`ƒ` after Option+F on macOS, a control character after `Ctrl+K`). It MUST be swallowed or the
character is inserted.

* Set `swallowTyped` to the result of every `KEY_PRESSED` decision; swallow every `KEY_TYPED`
  while it is set.
* The check MUST come **before** the focus/editor test. `M-%` opens a dialog on `KEY_PRESSED`; its
  `KEY_TYPED` is then delivered inside the dialog's nested event loop with focus in the dialog's
  text field — without this rule a stray `%` is typed there.
* `KEY_RELEASED` events are passed through.

---

## 6. Keymap

### 6.1 Structure

```kotlin
class EmacsKeymap(private val bindings: Map<List<KeyChord>, EmacsCommand>) {
    fun lookup(keys: List<KeyChord>): EmacsCommand? = bindings[keys]
    fun isPrefix(keys: List<KeyChord>): Boolean = … // a proper prefix of some bound sequence
    // No reverse lookup: the settings table renders DefaultBindings + pending (unapplied) overrides itself.

    companion object {
        /** Defaults (tier 1, plus tier 2 if enabled) with per-command overrides applied. Cache by settings.modificationCount. */
        fun build(state: EmacsSettings.State, registry: CommandRegistry): EmacsKeymap = …
    }
}
```

Plugin bindings are keyed by key sequences; `C-x` and `C-x 4` may be prefixes. When a chord is a
prefix, `KeyProcessor` stores it in `PrefixState.keys` (echoing the pending sequence and keeping a
numeric argument) and resolves the next key against the whole sequence. Plugin bindings win; when
none matches, `FallbackKeymap` asks the selected IDE keymap for matching actions. If no action is
available, `C-g` runs `keyboard-quit`, or the unresolved sequence is reported and consumed.
Overrides stay space-separated; `ChordNotation.parseBindings` keeps `C-x` and `C-x 4` together with
their following tokens.

### 6.2 Default bindings

Chord notation is defined in §6.3. Several chords for one command are alternatives.

**Tier 1 — required by the spec (always on)**

| Command id | Default chords | Spec name | Semantics |
|------------|----------------|-----------|-----------|
| `isearch-forward` | `C-s` | Incremental search | §8.2 |
| `set-mark-command` | `C-SPC` | Mark region | §7.4 |
| `kill-ring-save` | `M-w` | Copy region | §7.4 |
| `kill-region` | `C-w` | Cut region | §7.4 |
| `forward-word` | `M-f` | Forward one word | §7.3 |
| `backward-word` | `M-b` | Backward one word | §7.3 |
| `kill-word` | `M-d` | Delete next word | §7.4 |
| `kill-line` | `C-k` | Kill line | §7.4 |
| `undo` | `C-_` `C-S-<minus>` `C-x u` | Undo | §7.4 |
| `capitalize-word` | `M-c` | Capitalize next word | §7.3 |
| `downcase-word` | `M-l` | Lower-case next word | §7.3 |
| `upcase-word` | `M-u` | Upper-case word | §7.3 |
| `query-replace` | `M-%` `M-S-5` | Query-replace | §8.3 |
| `kmacro-start-macro` | `C-x (` `C-x S-9` | Start macro | §9 |
| `kmacro-end-macro` | `C-x )` `C-x S-0` | End macro | §9 |
| `kmacro-call-macro` | `C-x e` | Execute macro | §9 |
| *(digit argument)* | `M-0` … `M-9` | Command repeat | built into §5.5, not a keymap entry |

**Tier 1 additions — not in the spec, needed to make the above usable (assumption A3)**

| Command id | Default chords | Why |
|------------|----------------|-----|
| `yank` | `C-y` | counterpart of `C-w` / `M-w` / `C-k` |
| `keyboard-quit` | `C-g` | cancel a pending prefix/argument, the mark, a recording. Applicable **only when there is something to cancel**; otherwise the IDE's own `Ctrl+G` runs |

**Tier 2 — "main keymaps" (setting `extendedBindings`, assumption A2)**

Thin delegations to IDE editor actions; with the mark active they extend the region automatically (D2).

| Command id | Default chords | IDE action id |
|------------|----------------|---------------|
| `forward-char` | `C-f` | `EditorRight` |
| `backward-char` | `C-b` | `EditorLeft` |
| `next-line` | `C-n` | `EditorDown` |
| `previous-line` | `C-p` | `EditorUp` |
| `move-beginning-of-line` | `C-a` | `EditorLineStart` |
| `move-end-of-line` | `C-e` | `EditorLineEnd` |
| `delete-char` | `C-d` | `EditorDelete` |
| `beginning-of-buffer` | `M-<` | `EditorTextStart` |
| `end-of-buffer` | `M->` | `EditorTextEnd` |
| `backward-kill-word` | `M-DEL` | *(own implementation, mirror of `kill-word`)* |

**Tier 2 — additional common Emacs commands**

| Command id | Default chords | Implementation |
|------------|----------------|----------------|
| `transpose-chars` | `C-t` | swaps adjacent characters |
| `transpose-words` | `M-t` | swaps adjacent words while preserving intervening separators |
| `zap-to-char` | `M-z` | modal target-character input; kills through the requested occurrence |
| `fill-paragraph` | `M-q` | delegates to the IDE `FillParagraph` action |
| `list-buffers` | `C-x C-b` | delegates to the IDE `RecentFiles` action |
| `other-window-find-file` | `C-x 4 f`, `C-x 4 C-f` | splits if needed, switches splitter, then invokes `GotoFile` |
| `other-window-buffer` | `C-x 4 b` | splits if needed, switches splitter, then invokes `RecentFiles` |

These bindings are in the extended tier and can be disabled together with the basic cursor keys.

### 6.3 Chord notation (`ChordNotation`)

Used for defaults, persistence and display. Round-trip `parse(format(c)) == c` MUST hold.

```
chord    := modifier* key
modifier := "C-" | "M-" | "S-"
key      := lowercase letter | digit            → Key.Code(VK_A..VK_Z / VK_0..VK_9)
          | other printable ASCII character     → Key.Symbol(ch)        ("S-" is not allowed here)
          | "SPC" | "RET" | "TAB" | "DEL" | "ESC"
          | "<" name ">"                        → Key.Code, names: minus, backspace, delete, return, tab,
                                                  escape, space, left, right, up, down, home, end,
                                                  prior, next, insert, f1 … f24
```

`DEL` is Backspace (`VK_BACK_SPACE`), `<delete>` is forward delete — as in Emacs.

```kotlin
object DefaultBindings {
    val TIER1: Map<String, List<String>> = mapOf(
        "isearch-forward"    to listOf("C-s"),
        "set-mark-command"   to listOf("C-SPC"),
        "kill-ring-save"     to listOf("M-w"),
        "kill-region"        to listOf("C-w"),
        "forward-word"       to listOf("M-f"),
        "backward-word"      to listOf("M-b"),
        "kill-word"          to listOf("M-d"),
        "kill-line"          to listOf("C-k"),
        "undo"               to listOf("C-_", "C-S-<minus>", "C-x u"),
        "capitalize-word"    to listOf("M-c"),
        "downcase-word"      to listOf("M-l"),
        "upcase-word"        to listOf("M-u"),
        "query-replace"      to listOf("M-%", "M-S-5"),
        "kmacro-start-macro" to listOf("C-x (", "C-x S-9"),
        "kmacro-end-macro"   to listOf("C-x )", "C-x S-0"),
        "kmacro-call-macro"  to listOf("C-x e"),
        "yank"               to listOf("C-y"),
        "keyboard-quit"      to listOf("C-g"),
    )
    val TIER2: Map<String, List<String>> = mapOf(/* table above */)
}
```

### 6.4 IDE keymap fallback

`EmacsSettings.State.fallbackKeymap` stores `emacs` by default, or `active` / `none` from the
settings selector. `FallbackKeymap` asks `KeymapManager` for the named **Emacs** map or current IDE
map and resolves candidate `KeyboardShortcut`s through `Keymap.getActionIdList`. The resolver
tries plugin-prefix + current key, `Escape` + current key and the equivalent Alt shortcut for META,
or the current one-stroke shortcut after a numeric argument. It is consulted only for pending plugin
prefixes/arguments, or for a held modifier META when the active IDE keymap does not bind the actual
stroke. This preserves idle input and active IDE shortcuts such as `Alt+Enter`; a modifier META
shortcut already assigned by the IDE is always passed through. Plugin commands always win; matches
whose action ids belong to GodOfEmacs or `SetShortcutAction` are filtered out to avoid recursing
into plugin actions or invoking shortcut-assignment UI instead of the intended IDE action.

The first executable IDE action is run with `ActionManager` through `IdeActionInvoker`; a numeric
argument repeats it, and macro recording stores one `MacroStep.IdeAction(actionId, count)`. The IDE
keymap API represents at most two strokes, so longer sequences such as `C-x 4 f` are plugin-owned
commands rather than fallback entries. If the selected map has no matching action, existing
undefined-prefix handling is retained. The IDE keymap fallback invokes platform actions rather
than copying IDE key bindings into the plugin map.

Prefer the constants in `com.intellij.openapi.actionSystem.IdeActions` over string literals where
they exist.

### 6.5 IDE shortcuts shadowed inside main editors (document in the README)

Default Windows/Linux keymap: `Ctrl+S` Save All (the IDE auto-saves), `Ctrl+W` Extend Selection,
`Ctrl+K` Commit, `Ctrl+X` Cut (now the plugin's prefix), `Ctrl+Space` Basic Completion, `Ctrl+Y` Delete Line;
tier 2 adds `Ctrl+F/B/N/P/A/E/D`, with `Ctrl+E` (Recent Files) moving to the end of the line.
Users reach the shadowed IDE actions through
menus, *Find Action*, or by rebinding them in *Settings | Keymap*. On macOS the default keymap
uses Cmd, so almost nothing is shadowed.

---

## 7. Commands

### 7.1 Contract

```kotlin
interface EmacsCommand {
    /** Emacs function name, e.g. "forward-word". Stable: used in settings and in recorded macros. */
    val id: String
    /** False for commands that must not appear in a macro (macro control, modal starters, keyboard-quit). */
    val recordable: Boolean get() = true
    /** If false the key is treated as unbound (falls through to the IDE). */
    fun isApplicable(ctx: CommandContext): Boolean = true
    fun execute(ctx: CommandContext): CommandResult
}

class CommandContext(val editor: Editor, val prefix: PrefixState, val session: EmacsSession) {
    val project: Project? get() = editor.project
    val arg: Int? get() = prefix.arg
    /** Repeat count: the numeric argument, or 1. */
    val count: Int get() = prefix.arg ?: 1
}

sealed interface CommandResult {
    data object Ok : CommandResult
    /** Shown in the echo area; terminates a running macro. */
    data class Failed(val message: String) : CommandResult
}
```

`CommandRegistry` is a plain `Map<String, EmacsCommand>` built from a hard-coded list (no
extension point in v1). Commands are stateless singletons; all state lives in `EmacsSession`.

### 7.2 `CommandRunner` and the numeric argument

```kotlin
internal class CommandRunner(private val session: EmacsSession, private val echo: EchoArea) {
    /** Caller already holds the write-intent lock (KeyProcessor.onPressed / MacroPlayer). */
    fun run(command: EmacsCommand, ctx: CommandContext): CommandResult {
        val result = session.recorder.withListenerSuppressed { command.execute(ctx) }
        when (result) {
            is CommandResult.Failed -> echo.transient(result.message)
            CommandResult.Ok -> if (command.recordable) session.recorder.record(MacroStep.Command(command.id, ctx.arg))
        }
        return result
    }

    fun selfInsert(editor: Editor, ch: Char, count: Int) {
        TextTyper.type(editor, ch.toString().repeat(count))
        session.recorder.record(MacroStep.Insert(ch.toString().repeat(count)))
    }
}
```

**Every command interprets `ctx.count` itself** (R7). There is no generic "call it N times" loop,
because a native count is one undo step and one document change (`M-5 M-d` kills five words in a
single edit). Commands for which a count is meaningless (`set-mark-command`, `isearch-forward`,
`query-replace`, macro start/end, `keyboard-quit`) ignore it.

Shared helpers:

```kotlin
/** Runs an undoable document modification; false if the document is read-only (the IDE shows its usual hint). */
internal fun CommandContext.edit(@NlsContexts.Command name: String, action: () -> Unit): Boolean {
    if (!EditorModificationUtil.checkModificationAllowed(editor) || !EditorModificationUtil.requestWriting(editor)) return false
    WriteCommandAction.runWriteCommandAction(project, name, null, Runnable(action))
    return true
}

internal object IdeActionInvoker {
    /**
     * Runs an IDE action as if triggered from the editor. [verified] with `now = true` the action is run on the
     * calling stack (`now = false` launches a coroutine). Whether the returned callback is reliably "done" for
     * every successful action is NOT verified — see §15.
     */
    fun invoke(editor: Editor, actionId: String): Boolean {
        val manager = ActionManager.getInstance()
        val action = manager.getAction(actionId) ?: return false
        return manager.tryToExecute(action, null, editor.contentComponent, ActionPlaces.KEYBOARD_SHORTCUT, true).isDone
    }
}

internal object TextTyper {
    /** Types text through the IDE typing pipeline (auto-indent, pair insertion, overwrite mode, multi-caret). */
    fun type(editor: Editor, text: String) {
        val dataContext = DataManager.getInstance().getDataContext(editor.contentComponent)
        text.forEach { TypedAction.getInstance().actionPerformed(editor, it, dataContext) }
    }
}
```

Undo/redo command names are localized, title-cased messages from `GodOfEmacsBundle`; pass those
display strings to `edit` and `WriteCommandAction`, never the lowercase Emacs command ids. Keeping
`edit`'s name annotated with `@NlsContexts.Command` lets the IDE inspections enforce this for every
caller.

### 7.3 Text algorithms (`text/` — pure, unit-tested)

Word definition for motion/kill/case: a **word character** is `Character.isLetterOrDigit` (Emacs
default; `_` and punctuation separate words). No camel-hump logic.

```kotlin
object WordScanner {
    fun isWordChar(c: Char): Boolean = Character.isLetterOrDigit(c)

    /** Emacs `forward-word`: skip non-word chars, then word chars; `count` times. Clamps at text end. */
    fun forwardWordEnd(text: CharSequence, from: Int, count: Int = 1): Int {
        var i = from
        repeat(count) {
            while (i < text.length && !isWordChar(text[i])) i++
            while (i < text.length && isWordChar(text[i])) i++
        }
        return i
    }

    /** Emacs `backward-word`. Clamps at 0. */
    fun backwardWordStart(text: CharSequence, from: Int, count: Int = 1): Int {
        var i = from
        repeat(count) {
            while (i > 0 && !isWordChar(text[i - 1])) i--
            while (i > 0 && isWordChar(text[i - 1])) i--
        }
        return i
    }

    /** Symbol under/adjacent to the caret for query-replace: maximal run of `Character.isJavaIdentifierPart`. */
    fun symbolAt(text: CharSequence, offset: Int): IntRange? = …
}

enum class CaseOp { UPCASE, DOWNCASE, CAPITALIZE }

object CaseConverter {
    /** CAPITALIZE: first word char of each word upper-cased, the rest lower-cased; non-word chars untouched. */
    fun convert(segment: CharSequence, op: CaseOp): String = …
}
```

Case commands (`M-c`, `M-l`, `M-u`): the affected range is `[caret, forwardWordEnd(caret, count))`.
If the caret is inside a word only the part from the caret onwards changes (Emacs behaviour:
`fo|obar` + `M-u` → `foOBAR`). The caret ends at the end of the range. If the range is empty
(end of buffer) return `Ok` without editing.

`kill-line` range (`KillLine.range(document, offset, arg)`):

| `arg` | Range killed |
|-------|--------------|
| none | caret → end of line; **if only whitespace remains on the line, include the line break** |
| `N ≥ 1` | caret → start of the line `N` lines below (i.e. `N` line breaks), clamped at text end |
| `0` | start of the current line → caret |

### 7.4 Command catalogue

All motion/edit commands apply to every caret (`editor.caretModel.runForEachCaret { … }`), then
call `editor.scrollingModel.scrollToCaret(ScrollType.RELATIVE)`. The mark belongs to the primary
caret only.

| Command | Behaviour |
|---------|-----------|
| `forward-word` | `caret.moveToOffset(WordScanner.forwardWordEnd(text, caret.offset, count))`. Do not touch the selection (D2). |
| `backward-word` | mirror with `backwardWordStart`. |
| `kill-word` | `edit { KillRingUtil.cut(editor, offset, forwardWordEnd(…, count)) }`. Nothing to kill → `Ok`. |
| `backward-kill-word` | `KillRingUtil.cut(editor, backwardWordStart(…, count), offset)`. |
| `kill-line` | `edit { KillRingUtil.cut(editor, range.first, range.last) }` with the table above. At end of buffer → `Failed("End of buffer")`. |
| `kill-region` | Selection required, else `Failed("The mark is not set now, so there is no region")`. `edit { KillRingUtil.cut(editor, selectionStart, selectionEnd) }`. |
| `kill-ring-save` | `KillRingUtil.copyToKillRing(editor, start, end, false)` — this also deactivates the mark. No selection → same failure as above. |
| `yank` | `IdeActionInvoker.invoke(editor, "EditorPaste")`, `count` is ignored. |
| `set-mark-command` | `(editor as? EditorEx)`: set sticky selection `false` then `true`, so the mark is (re)placed at the caret and the region is empty and active. Echo "Mark set". |
| `keyboard-quit` | `isApplicable`: prefix not idle, **or** sticky selection on, **or** editor has a selection, **or** macro being recorded. Action: sticky off, `selectionModel.removeSelection()`, abort recording (keep the previous macro), echo "Quit". `recordable = false`. |
| `undo` | `val fe = TextEditorProvider.getInstance().getTextEditor(editor); val um = UndoManager.getInstance(project)`; up to `count` times `if (um.isUndoAvailable(fe)) um.undo(fe)`. Nothing to undo → `Failed("No further undo information")`. MUST NOT be called inside a command or write action. No project → `Failed`. |
| `capitalize-word` / `downcase-word` / `upcase-word` | `edit { document.replaceString(start, end, converted) }`, caret to `end`. |
| `kmacro-start-macro` / `kmacro-end-macro` / `kmacro-call-macro` | §9. |
| `isearch-forward` | starts an `ISearchSession` (§8.2). `recordable = false` (the session records itself). |
| `query-replace` | dialog + `QueryReplaceSession` (§8.3). `recordable = false`. |
| tier-2 delegations | `DelegatingCommand(id, ideActionId)`: `repeat(count) { IdeActionInvoker.invoke(editor, ideActionId) }`. |

Typing while the mark is active replaces the region (standard IDE behaviour, equal to Emacs'
`delete-selection-mode`); accepted for v1 (assumption A8).

---

## 8. Modal sessions: incremental search and query-replace

### 8.1 Contract

```kotlin
enum class ModalResult { CONSUMED, EXIT_AND_REPROCESS }

interface ModalSession {
    val editor: Editor
    /** Called for every KEY_PRESSED while active (write-intent lock held). */
    fun handleKey(e: KeyEvent, meta: MetaKey): ModalResult
    /** Idempotent cleanup: accept the current state, remove highlighters, clear the prompt, record the macro step. */
    fun finish()
}
```

`EmacsSession.modal` holds at most one session. `EmacsSession.finishModal()` calls `finish()` and
clears the field. A session MUST clear `session.modal` itself *before* returning
`EXIT_AND_REPROCESS`. Sessions end automatically when: focus moves to another component
(`session.abandon()`), the mouse is pressed, or the editor is released (`EditorTagger`).

Highlight of the current match **[verified API]**:

```kotlin
val h = editor.markupModel.addRangeHighlighter(
    EditorColors.SEARCH_RESULT_ATTRIBUTES, start, end, HighlighterLayer.LAST + 1, HighlighterTargetArea.EXACT_RANGE)
// …
editor.markupModel.removeHighlighter(h)
```

Searching is plain substring search implemented in `text/TextSearch` (pure, testable):

```kotlin
object TextSearch {
    /** Index of the first match at or after `from` (forward) / the last match starting at or before `from` (backward), or -1. */
    fun find(text: CharSequence, query: String, from: Int, forward: Boolean, ignoreCase: Boolean): Int = …
}
```

### 8.2 Incremental search (`C-s`)

State: `origin` (caret offset at start), `query`, `forward`, `match: TextRange?`, `failing`,
`steps` (how many matches were traversed — for the macro), one highlighter.
Case folding: ignore case unless the query contains an upper-case letter (Emacs "smart case").
Echo prompt: `I-search: foo`, `Failing I-search: foo`, `Wrapped I-search: foo`
(`I-search backward: …` when searching backwards).

| Key | Effect | Result |
|-----|--------|--------|
| plain printable character | append to `query`; search **from the current match start** (or `origin`) | `CONSUMED` |
| `DEL` (Backspace) | remove last character; search again from `origin`; empty query → caret back to `origin` | `CONSUMED` |
| `C-s` | empty query and a previous search string exists → reuse it. Otherwise next match from the caret; if `failing`, wrap to the start of the buffer | `CONSUMED` |
| `C-r` | same, backwards (wrap to the end) | `CONSUMED` |
| `RET` | accept: caret stays, `session.lastSearch = query` | `CONSUMED` |
| prefix-kind META key (`Escape`) | accept | `CONSUMED` |
| `C-g` | cancel: caret back to `origin`, nothing recorded | `CONSUMED` |
| anything else | accept, then let the key act normally | `EXIT_AND_REPROCESS` |

Caret placement: forward → **end** of the match; backward → **start** of the match. If the mark is
active the region follows automatically (D2). On a failed search the caret does not move.

Recorded macro step on *accept* with a non-empty query: `MacroStep.Search(query, forward, steps)`.

### 8.3 Query-replace (`M-%`)

1. **Defaults.** `from` = the selected text if there is a single-line selection, otherwise the
   symbol under the caret (`WordScanner.symbolAt`), otherwise empty.
2. **Prompt.** `QueryReplaceDialog` (`DialogWrapper`, Kotlin UI DSL) with two text fields:
   *Replace* (pre-filled with `from`) and *With* (empty, initially focused). `OK` requires a
   non-empty *Replace*. Cancel → `Ok`, nothing happens.
3. **Start offset.** Selection start if there was a selection; else the start of the symbol under
   the caret if `from` is still that symbol (so the occurrence the cursor is on is included);
   else the caret offset. Deactivate the mark.
4. **Loop** (`QueryReplaceSession`): find the next match of `from` at or after `pos`
   (case-sensitive, literal). None → finish with echo `Replaced N occurrences`. Otherwise move the
   caret to the match end, highlight it and prompt
   `Query replacing foo with bar: (y, n, !, ., q)`.

| Key | Decision | Effect |
|-----|----------|--------|
| `y`, `SPC` | `REPLACE` | replace, `pos = start + to.length` |
| `n`, `DEL`, `<delete>` | `SKIP` | `pos = match end` |
| `!` | `REPLACE_ALL` | replace this and all remaining matches in one write command, finish |
| `.` | `REPLACE_AND_EXIT` | replace, finish |
| `q`, `RET`, `C-g`, prefix-kind META key | — | finish |
| anything else | — | consumed; re-show the prompt (never `EXIT_AND_REPROCESS`: avoids accidental edits) |

Every replacement is
`WriteCommandAction.runWriteCommandAction(project, "Query Replace", groupId, …)` with one `groupId`
object per session, so a single undo reverts the whole session.

Recorded macro step on finish: `MacroStep.Replace(from, to, decisions)` with the literal strings
captured at record time. Replay applies the recorded decisions to successive matches without
prompting (start offset by rule 3); it stops when decisions or matches run out.

---

## 9. Keyboard macros

### 9.1 Model

```kotlin
sealed interface MacroStep {
    data class Command(val commandId: String, val arg: Int?) : MacroStep
    data class Insert(val text: String) : MacroStep                    // typed characters, coalesced
    data class IdeAction(val actionId: String) : MacroStep             // pass-through key that triggered an IDE action
    data class Search(val query: String, val forward: Boolean, val steps: Int) : MacroStep
    data class Replace(val from: String, val to: String, val decisions: List<Decision>) : MacroStep
}
```

`EmacsSession.lastMacro: List<MacroStep>?` — one macro, memory only, never persisted (R6).

### 9.2 Recording

Three sources feed `MacroRecorder.record(step)` while `isRecording`:

1. **Plugin commands** — `CommandRunner.run` after a successful, `recordable` command; self-insert
   with an argument.
2. **Modal sessions** — one composite step when they finish.
3. **Everything the plugin passed through to the IDE** — captured by an `AnActionListener`
   **[verified signatures]**:

```kotlin
internal class MacroRecordingListener : AnActionListener {
    override fun beforeEditorTyping(c: Char, dataContext: DataContext) {
        val recorder = listeningRecorder() ?: return
        val editor = CommonDataKeys.EDITOR.getData(dataContext) ?: return
        if (EditorTagger.isEligible(editor)) recorder.record(MacroStep.Insert(c.toString()))
    }

    override fun beforeActionPerformed(action: AnAction, event: AnActionEvent) {
        val recorder = listeningRecorder() ?: return
        if (event.inputEvent !is KeyEvent) return                       // keyboard only: no mouse, menus, toolbars
        val editor = event.getData(CommonDataKeys.EDITOR) ?: return
        if (!EditorTagger.isEligible(editor)) return
        val id = ActionManager.getInstance().getId(action) ?: return
        if (!id.startsWith("GodOfEmacs.")) recorder.record(MacroStep.IdeAction(id))
    }

    private fun listeningRecorder(): MacroRecorder? =
        serviceIfCreated<EmacsSession>()?.recorder?.takeIf { it.isListening }
}
```

This is how Enter (`EditorEnter`), Backspace (`EditorBackSpace`), arrows, Tab and ordinary typing
get into the macro. **[verified]** `beforeEditorTyping` is fired by real keyboard typing in
`EditorImpl`, not by `TypedAction.actionPerformed`, so replay and self-insert do not re-record.

```kotlin
class MacroRecorder {
    private var steps: MutableList<MacroStep>? = null
    private var suppressDepth = 0

    val isRecording: Boolean get() = steps != null
    /** The AnActionListener may record only when no plugin command / replay is running. */
    val isListening: Boolean get() = isRecording && suppressDepth == 0

    fun start() { steps = mutableListOf() }
    fun stop(): List<MacroStep> = steps.orEmpty().also { steps = null }
    fun abort() { steps = null }

    fun record(step: MacroStep) {
        val list = steps ?: return
        val last = list.lastOrNull()
        if (step is MacroStep.Insert && last is MacroStep.Insert) list[list.lastIndex] = MacroStep.Insert(last.text + step.text)
        else list += step
    }

    fun <T> withListenerSuppressed(block: () -> T): T {
        suppressDepth++
        try { return block() } finally { suppressDepth-- }
    }
}
```

`withListenerSuppressed` is essential: `yank` and the tier-2 commands invoke IDE actions
internally, which would otherwise be recorded twice (once as `Command`, once as `IdeAction`).

### 9.3 Macro commands

| Command | Behaviour |
|---------|-----------|
| `kmacro-start-macro` (`C-x (`) | Already recording → `Failed("Already defining kbd macro")`. Else `recorder.start()`; echo shows `Defining kbd macro…` until recording ends. |
| `kmacro-end-macro` (`C-x )`) | Not recording → `Failed("Not defining kbd macro")`. `val steps = recorder.stop()`; if empty keep the previous macro and echo "Ignore empty macro"; else `session.lastMacro = steps`, echo "Keyboard macro defined". |
| `kmacro-call-macro` (`C-x e`) | `MacroPlayer.play(editor, ctx.count)`. |
| `keyboard-quit` (`C-g`) while recording | `recorder.abort()`; the previous macro is kept. |

All three macro commands have `recordable = false`.

### 9.4 Playback

```kotlin
internal class MacroPlayer(private val session: EmacsSession, private val runner: CommandRunner, private val registry: CommandRegistry) {
    private var playing = false

    fun play(editor: Editor, times: Int): CommandResult {
        val macro = session.lastMacro ?: return CommandResult.Failed("No kbd macro has been defined")
        if (session.recorder.isRecording) return CommandResult.Failed("Can't execute a macro while defining one")
        if (playing) return CommandResult.Failed("Macro is already executing")
        playing = true
        try {
            return session.recorder.withListenerSuppressed {
                repeat(times) {
                    val before = Progress.of(editor)                  // document.modificationStamp + primary caret offset
                    for (step in macro) {
                        if (editor.isDisposed || !execute(step, editor)) return@withListenerSuppressed CommandResult.Failed("Keyboard macro terminated")
                    }
                    if (Progress.of(editor) == before) return@withListenerSuppressed CommandResult.Ok   // no progress: stop early
                }
                CommandResult.Ok
            }
        }
        finally { playing = false }
    }

    private fun execute(step: MacroStep, editor: Editor): Boolean = when (step) {
        is MacroStep.Command -> registry[step.commandId]
            ?.let { runner.run(it, CommandContext(editor, PrefixState(arg = step.arg), session)) == CommandResult.Ok } ?: false
        is MacroStep.Insert -> { TextTyper.type(editor, step.text); true }
        is MacroStep.IdeAction -> IdeActionInvoker.invoke(editor, step.actionId)
        is MacroStep.Search -> ISearchSession.replay(editor, step)        // false when not found
        is MacroStep.Replace -> QueryReplaceSession.replay(editor, step)
    }
}
```

* `META-10 C-x e` → `play(editor, 10)` (R8).
* A failing step (search not found, disabled IDE action, read-only document) terminates the whole
  run, as in Emacs. The *no-progress* check stops `M-9999 C-x e` once the macro reaches the end of
  the buffer.
* Playback is synchronous on the EDT. `MAX_PREFIX_ARG` bounds the worst case.
* Undo granularity during playback is that of the individual steps (as in Emacs).

**Known limitation:** interactions with transient UI while recording (choosing a completion item,
live-template navigation, anything in popups or dialogs) are not reproducible. Macros are reliable
for typing, plugin commands and plain editor actions — "simple macros" in the spec's words.

---

## 10. Settings, persistence and the META key UI

### 10.1 Persisted state

```kotlin
@Service(Service.Level.APP)
@State(name = "GodOfEmacsSettings", storages = [Storage("godOfEmacs.xml")], category = SettingsCategory.KEYMAP)
class EmacsSettings : SimplePersistentStateComponent<EmacsSettings.State>(State()) {
    class State : BaseState() {
        var enabled by property(true)
        var metaKeyCode by property(KeyEvent.VK_ESCAPE)
        var metaKeyLocation by property(KeyEvent.KEY_LOCATION_UNKNOWN)
        var extendedBindings by property(true)
        var fallbackKeymap by string("emacs") // "emacs", "active", or "none"
        /** commandId → space-separated chords in ChordNotation. "" = explicitly unbound. Absent = defaults. */
        var bindingOverrides by map<String, String>()
    }

    companion object {
        fun getInstance(): EmacsSettings = service()
    }
}
```

Only **overrides** are stored, so future changes to defaults reach existing users. Macros, the
prefix state and the last search string are runtime state in `EmacsSession` and are **not**
persisted.

### 10.2 Settings page — *Settings | Editor | God of Emacs*

`EmacsConfigurable : BoundConfigurable` built with the Kotlin UI DSL v2:

```
[x] Enable Emacs key handling in editors

META key
  Current META key:  Escape        [ Change… ]  [ Reset to Default (Escape) ]
  (comment) Escape and other ordinary keys act as a prefix: press and release, then press the
            command key. Option/Alt/Cmd act as a modifier: hold while pressing the command key.

[x] Enable basic Emacs cursor keys (C-f, C-b, C-n, C-p, C-a, C-d, M-<, M->, M-DEL)

Fallback keymap: [ Emacs ▼ ]   // also Active IDE keymap or None

Key bindings
  ┌──────────────────────┬──────────────────────┐
  │ Command              │ Keys                 │      [ Edit… ]  [ Reset ]  [ Reset All ]
  │ forward-word         │ M-f                  │
  │ …                    │ …                    │
  └──────────────────────┴──────────────────────┘
```

The page edits a working copy; `apply()` writes to `EmacsSettings.state` (which bumps its
modification count and thereby invalidates the cached `EmacsKeymap`). The bindings table is the
last milestone (§14); the persistence model above already supports it. *Edit…* captures a chord
with the same technique as §10.3 and stores it through `ChordNotation.format`; a chord already
used by another command MUST be reported and rejected.

### 10.3 Choosing the META key (R3)

*Change…* opens a small dialog: "Press the key to use as META…". The key MUST be captured
**before** the dialog's own key handling (otherwise `Escape` closes the dialog and `Tab` moves
focus), so a temporary event-queue dispatcher bound to the dialog's lifetime grabs it:

```kotlin
class MetaKeyCaptureDialog(parent: Component) : DialogWrapper(parent, false) {
    var captured: MetaKey? = null
        private set

    init {
        title = GodOfEmacsBundle.message("meta.capture.title")
        init()
        val capture = object : IdeEventQueue.NonLockedEventDispatcher {     // not a lambda, see §5.1
            override fun dispatch(e: AWTEvent): Boolean {
                if (e !is KeyEvent || !window.isActive) return false
                if (e.id == KeyEvent.KEY_PRESSED) {
                    val candidate = MetaKey(e.keyCode, MetaKeyValidator.normalizedLocation(e))
                    when (val verdict = MetaKeyValidator.validate(candidate)) {
                        is Verdict.Ok -> { captured = candidate; close(OK_EXIT_CODE) }
                        is Verdict.Rejected -> setErrorText(verdict.reason)
                    }
                }
                return true                        // swallow every key event while capturing
            }
        }
        IdeEventQueue.getInstance().addDispatcher(capture, disposable)
    }

    override fun createCenterPanel() = panel { row { label(GodOfEmacsBundle.message("meta.capture.prompt")) } }
    override fun createActions(): Array<Action> = arrayOf(cancelAction)      // cancel with the mouse
}
```

`MetaKeyValidator`:

| Key pressed | Verdict |
|-------------|---------|
| `Escape` | OK (the default) |
| Alt/Option, Cmd, AltGr | OK — modifier kind; store `KEY_LOCATION_LEFT` / `KEY_LOCATION_RIGHT` |
| function keys, `Insert`, `Pause`, `Context Menu`, other non-printing keys | OK — prefix kind; store `KEY_LOCATION_UNKNOWN` |
| Shift, Control, Caps Lock | rejected: "needed for Shift/Control chords" |
| letters, digits, punctuation, Space, Enter, Tab, Backspace, Delete, arrows | rejected: "would make the key unusable for typing/navigation" |
| `VK_UNDEFINED` | rejected |

The display name ("Escape", "Left Option", "Right Alt", "F13") comes from
`KeyEvent.getKeyText(keyCode)` plus the location; on macOS show "Option"/"Command" for
`VK_ALT`/`VK_META`. *Reset to Default* sets `MetaKey.DEFAULT`. A changed META key takes effect on
*Apply* without restart; `KeyProcessor` reads it on every key press.

---

## 11. Echo area (user feedback)

Emacs users rely on the echo area to see pending state. Provide an app service `EchoArea` and a
status-bar text widget.

Displayed text = `[recording marker] [prefix state] [message]`:

| Situation | Text |
|-----------|------|
| META prefix pending | `ESC-` (or the META key's name) |
| numeric argument | `Arg: 10` / `Arg: 10 ESC-` |
| recording | `Defining kbd macro…` prepended to anything else |
| modal prompt | `I-search: foo`, `Query replacing foo with bar: (y, n, !, ., q)` |
| transient message | `Mark set`, `Quit`, `M-z is undefined`, command failures — cleared on the next key press |

```kotlin
class EchoAreaWidgetFactory : StatusBarWidgetFactory {
    override fun getId(): String = EchoAreaWidget.ID
    override fun getDisplayName(): String = GodOfEmacsBundle.message("echo.widget.name")
    override fun createWidget(project: Project): StatusBarWidget = EchoAreaWidget()
}

class EchoAreaWidget : StatusBarWidget, StatusBarWidget.TextPresentation {
    override fun ID(): String = ID
    override fun getPresentation(): StatusBarWidget.WidgetPresentation = this
    override fun getText(): String = service<EchoArea>().text
    override fun getAlignment(): Float = Component.LEFT_ALIGNMENT
    override fun getTooltipText(): String = GodOfEmacsBundle.message("echo.widget.tooltip")

    companion object { const val ID = "GodOfEmacs.EchoArea" }
}
```

`EchoArea` refreshes all open frames after every change:
`ProjectManager.getInstance().openProjects.forEach { WindowManager.getInstance().getStatusBar(it)?.updateWidget(EchoAreaWidget.ID) }`.
All user-visible strings go through `GodOfEmacsBundle` (`DynamicBundle`).

---

## 12. Threading, undo, lifecycle, error handling

### 12.1 Threading

* Everything runs on the **EDT**. No coroutines, no background threads, no PSI.
* **[verified]** `NonLockedEventDispatcher.dispatch` is invoked **without** the write-intent lock.
  Therefore: the cheap checks (enabled, focus tag, fast path) touch only AWT state and plain
  fields; everything that reads or modifies editor/document state runs inside
  `WriteIntentReadAction.compute { … }` (one wrapper in `KeyProcessor.onPressed`). On 2026.2,
  this is the available editor-access wrapper for a non-locked dispatcher; alternatives either
  acquire locks in a deprecated/discouraged way or are also experimental. Suppress its
  `UnstableApiUsage` warning narrowly on `onPressed`, and keep the call in that single place.
* Document changes: always `WriteCommandAction.runWriteCommandAction(project, name, groupId, runnable)`.
* Commands may open modal dialogs (query-replace). The dispatcher is then re-entered from the
  nested event loop, which is why the prefix state is reset *before* a command executes and why
  `swallowTyped` ignores focus.

### 12.2 Undo

* One plugin command = one undo step (single write command, native `count`).
* `undo` delegates to `UndoManager` and MUST run outside any command/write action.
* A query-replace session is one undo step (shared `groupId`).
* Macro playback is *not* grouped.

### 12.3 Lifecycle

| Event | Reaction |
|-------|----------|
| first project opened / plugin loaded dynamically | `DispatcherInstaller.ensureInstalled()` (idempotent) |
| focus leaves the editor, mouse pressed | `session.abandon()` — prefix reset, modal session accepted |
| editor released | `EmacsSession.editorReleased(editor)` — drop a modal session bound to it |
| plugin disabled in settings | dispatcher stays installed but returns `false` immediately; `session.abandon()` on apply |
| plugin unloaded | services disposed → dispatcher removed; `EditorTagger` client properties are harmless leftovers |

Recording is **not** bound to an editor: steps are recorded from any eligible editor and replayed
in whichever editor has focus when `C-x e` is pressed.

### 12.4 Error handling

* `EmacsEventDispatcher.dispatch` catches everything except `ProcessCanceledException`, logs with
  `Logger.error` and resets all transient state. A broken command must never break typing.
* Expected failures are `CommandResult.Failed(message)`, shown in the echo area, never logged.
* No `Messages.showErrorDialog` for command failures.

---

## 13. Testing strategy

**Unit tests (plain JUnit, no IDE)** — the bulk of the logic:

* `WordScanner`, `CaseConverter`, `TextSearch`, `KillLine.range` — tables of input/caret/expected,
  including empty text, caret at 0 / end, punctuation runs, non-ASCII letters.
* `ChordNotation` — parse/format round trip for every default key sequence; `C-x` / `C-x 4`
  grouping in overrides; rejection of malformed input and of unsupported prefixes.
* `Transpose` and `ZapToChar` — count, end-of-line, failed match, and case-fold behavior.
* `KeyTranslator` — synthetic `KeyEvent(JPanel(), id, when, modifiersEx, keyCode, keyChar)`:
  `Ctrl+K`, `Ctrl+Shift+9` with and without `keyChar '('`, Option+F (`ƒ`), Shift+F, AltGr chars.
* `MetaKeyValidator`.
* `MacroRecorder` — coalescing, suppression, abort.

**Platform tests (`BasePlatformTestCase`)**:

* Commands: `myFixture.configureByText("a.txt", "foo <caret>bar baz")`, run through `CommandRunner`,
  `myFixture.checkResult(…)`. Cover counts, end-of-buffer, read-only document, multiple carets,
  kill-append (`C-k C-k` then `yank`), mark + motion + `kill-region`.
* `KeyProcessor` end-to-end: feed synthetic events with the fixture editor passed explicitly
  (no real focus needed — this is why `process(e, editor)` takes the editor as a parameter).
  A tiny helper `keys("ESC 1 0 ESC f")` that expands notation into `KEY_PRESSED`/`KEY_TYPED`
  pairs keeps tests readable. Assert the consumed/passed-through result for every row of §5.5.
* Fallback resolution and execution: `C-x C-f`, `ESC x`, `C-x o`, numeric META + fallback action,
  plugin-binding precedence, `None` selection, and one counted macro record per fallback action.
* Macros: record via `recorder.record(…)` and via the processor; replay ×1 and ×N; termination on
  failed search; no-progress stop.
* I-search and query-replace sessions driven by key events; undo of a whole replace session.
* Settings: state round trip, override applied to the keymap, META key change picked up.

**Manual matrix (cannot be automated)** — Windows, Linux, macOS × {`Escape`, Left Option/Alt as
META}: every tier-1 binding; `ESC ESC`; Escape with a completion popup open; Option dead keys
(`M-u`, `M-n`, `M-e` on macOS); a non-US layout (German or French) for `C-x (`, `C-x )`, `C-_`, `M-%`;
macro of *typing + Enter + `M-f`* replayed with `ESC 5 C-x e`; settings capture dialog capturing
`Escape`.

Run `./gradlew test verifyPlugin` before declaring a milestone done.

---

## 14. Implementation order

Each milestone ends with green tests and a working `./gradlew runIde`.

| # | Milestone | Done when |
|---|-----------|-----------|
| M0 | Scaffold: Gradle files, `plugin.xml`, bundle, empty services | sandbox IDE starts with the plugin listed |
| M1 | `text/` package with unit tests | all pure algorithms tested |
| M2 | Input pipeline: `EditorTagger`, dispatcher, `KeyTranslator`, `ChordNotation`, `EmacsKeymap`, `KeyProcessor` rows 1–2, 4–6, 8–10, 12; `EchoArea`; `forward-word`/`backward-word` | `ESC f` moves by word; plain typing and all IDE shortcuts unaffected; `ESC ESC` = IDE Escape |
| M3 | Remaining tier-1 editing commands: mark, kills, yank, case, undo, `keyboard-quit` | R4 except search/replace |
| M4 | Numeric argument (rows 7, 11) | `ESC 1 0 ESC f` moves ten words (R7) |
| M5 | Macros: recorder, listener, player, three commands | R6, R8 |
| M6 | Modal sessions: I-search, query-replace (+ macro steps) | R4 complete, R5 |
| M7 | Settings: persistence, page with enable switch, META capture + reset, modifier-kind META | R2, R3 |
| M8 | Tier-2 bindings; bindings table in settings | rebinding works, overrides persist |
| M9 | Hardening: manual matrix, `verifyPlugin`, README user guide | release candidate |

---

## 15. Verify at implementation time

Not checked against sources for this document — confirm by compiling/testing:

1. `SimplePersistentStateComponent` / `BaseState` delegates (`property`, `map`) and
   `SettingsCategory.KEYMAP`.
2. Kotlin UI DSL v2 names used for the settings page and dialogs (`panel`, `row`, `group`,
   `bindSelected`, `onApply`/`onReset`/`onIsModified`).
3. `DialogWrapper.getDisposable()` / `getWindow()` accessibility from the capture dialog.
4. `untilBuild = provider { null }` and `pluginVerification { ides { recommended() } }` in the
   installed Gradle plugin version.
5. `EditorKind` of editors created by `BasePlatformTestCase` (tests pass the editor explicitly, so
   only `EditorTagger` tests depend on it).
6. `KeyEvent.keyChar` on `KEY_PRESSED` while Control is held, per OS (drives which candidate of
   §5.3 matches; both are bound by default).
7. macOS: whether consuming `KEY_PRESSED` for Option+`u`/`e`/`n`/`i` prevents dead-key
   composition. If not, document "use Escape or Left Option with a layout without dead keys".
8. That an empty status-bar text widget collapses rather than leaving a gap.
9. Whether `UndoManager.undo` may be invoked while holding only the write-intent lock from the
   dispatcher (expected: yes — the IDE's own Undo action runs the same way).
10. `ActionManager.tryToExecute(…, now = true)`: what the returned `ActionCallback` reports for a
    disabled action and for a successful one (`isDone` / `isRejected`). `IdeActionInvoker` and the
    macro's "failing step terminates the run" rule depend on it. Fallback: build an `AnActionEvent`
    and call `ActionUtil.performAction(action, event)`, which returns an `AnActionResult`.
11. The IDE action ids in §6.2 (`EditorRight`, `EditorLeft`, `EditorDown`, `EditorUp`,
    `EditorLineStart`, `EditorLineEnd`, `EditorDelete`, `EditorTextStart`, `EditorTextEnd`,
    `EditorPaste`) and `StatusBar.updateWidget(id)` — written from memory, not looked up.
12. `LookupManager.getActiveLookup(editor)` and `TemplateManager.getActiveTemplate(editor)` used by
    `PassThroughGuards`, and that they are safe to call under the write-intent lock.
13. `DialogWrapper(parent: Component, canBeParent: Boolean)` and `setErrorText(String)` in the
    capture dialog.

---

## 16. Pitfalls checklist

* [ ] Dispatchers are classes/`object :` expressions implementing **only** `NonLockedEventDispatcher` — never a lambda, never typed as `EventDispatcher` (§5.1).
* [ ] No editor/document access outside `WriteIntentReadAction` in the dispatcher path.
* [ ] Fast path for plain typing takes no lock, allocates nothing, touches no services beyond settings.
* [ ] `KEY_TYPED` swallowing happens before the focus check.
* [ ] Prefix state reset **before** command execution (nested event loops).
* [ ] Unbound keys in the idle state are returned to the IDE unchanged.
* [ ] `ESC ESC` passes the second Escape through; Escape passes through when a lookup or live template is active.
* [ ] Modifier-kind META: its own press/release is not consumed; unbound chords pass through; `metaHeld` cleared on stale state.
* [ ] AltGr combinations are treated as typing, never as `C-`/`M-` chords.
* [ ] Never call `selectionModel.removeSelection()` in motion commands expecting to "clean up" — with the mark active it is a no-op by design; without it, leave IDE selections alone.
* [ ] `undo` runs outside commands/write actions.
* [ ] IDE actions invoked by plugin commands are wrapped in `withListenerSuppressed` (no double recording).
* [ ] `C-x e` while recording, `C-x (` while recording, `C-x )` while not recording → error message, no state change.
* [ ] Modal sessions always remove their highlighter and prompt (`finish()` idempotent; also on editor release).
* [ ] Numeric argument capped at `MAX_PREFIX_ARG`; macro replay stops on failure or no progress.
* [ ] No static mutable state; plugin loads and unloads without restart.
* [ ] No Kotlin stdlib/coroutines bundled; only `platform` + `lang` module dependencies.

---

## 17. Assumptions to confirm with the product owner

These go beyond the letter of the spec. Each is isolated so it can be reversed cheaply.

| # | Assumption | Where to change |
|---|------------|-----------------|
| A1 | Plugin id / base package `co.vigilans.godofemacs`, vendor "Vigilans" | `plugin.xml`, `gradle.properties`, package names |
| A2 | "All the main keymaps" is read as: also provide basic cursor keys (`C-f`, `C-b`, `C-n`, `C-p`, `C-a`, `C-e`, `C-d`, `M-<`, `M->`, `M-DEL`), **on by default**, switchable off. `C-e` moves to end of line; `C-x e` executes the last macro | `extendedBindings` default, `DefaultBindings.TIER2` |
| A3 | `C-y` (yank) and a conditional `C-g` (quit) are added although the spec does not list them | `DefaultBindings.TIER1` |
| A4 | Baseline IntelliJ Platform 2026.2 / JDK 25 | Gradle files (§2.1) |
| A5 | Words for motion/kill/case are runs of letters and digits; the query-replace default uses the whole identifier under the caret | `WordScanner` |
| A6 | Query-replace is literal and case-sensitive, runs from the current occurrence to the end of the file, and its dialog lets the user edit the search text too | §8.3 |
| A7 | Only main file editors are handled | `EditorTagger.isEligible` |
| A8 | Typing with an active region replaces it (IDE behaviour) | §7.4 |
| A9 | Key bindings are rebindable from the plugin's own settings table, not from the IDE's *Settings → Keymap* page | D1, §10.2 |
