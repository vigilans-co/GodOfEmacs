package co.vigilans.godofemacs.input

import co.vigilans.godofemacs.command.CommandContext
import co.vigilans.godofemacs.keymap.ChordNotation
import co.vigilans.godofemacs.keymap.EmacsKeymap
import co.vigilans.godofemacs.keymap.FallbackKeymap
import co.vigilans.godofemacs.settings.EmacsSettings
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.state.Mark
import co.vigilans.godofemacs.state.MAX_PREFIX_ARG
import co.vigilans.godofemacs.state.PrefixState
import com.intellij.openapi.editor.Editor
import java.awt.event.KeyEvent

internal class KeyProcessor(private val session: EmacsSession) {
    private var swallowTyped = false
    private var metaHeld = false
    private val guards = PassThroughGuards()
    private var cachedKeymap: EmacsKeymap? = null
    private var cachedSettingsModificationCount = -1L

    fun process(event: KeyEvent, editor: Editor?): Boolean = when (event.id) {
        KeyEvent.KEY_TYPED -> swallowTyped
        KeyEvent.KEY_RELEASED -> {
            if (MetaKey.from(EmacsSettings.getInstance().state).matches(event)) metaHeld = false
            false
        }
        KeyEvent.KEY_PRESSED -> onPressed(event, editor).also { swallowTyped = it }
        else -> false
    }

    private fun onPressed(event: KeyEvent, editor: Editor?): Boolean {
        val settings = EmacsSettings.getInstance().state
        val meta = MetaKey.from(settings)
        if (meta.isModifier) {
            if (meta.matches(event)) {
                metaHeld = true
                return false
            }
            if (metaHeld && event.modifiersEx and meta.modifierMask == 0) metaHeld = false
        }
        if (KeyTranslator.isBareModifier(event)) return false
        if (editor == null) {
            session.abandon()
            return false
        }
        if (session.modal == null && session.prefix.isIdle && !metaHeld && KeyTranslator.isPlainPrintable(event, meta)) return false
        return handle(event, editor, meta, settings)
    }

    private fun handle(event: KeyEvent, editor: Editor, meta: MetaKey, settings: EmacsSettings.State): Boolean {
        session.modal?.let { modal ->
            if (modal.editor !== editor) session.finishModal()
            else if (modal.handleKey(event, meta) == co.vigilans.godofemacs.modal.ModalResult.CONSUMED) return true
        }

        session.echo.clearTransient()
        val prefix = session.prefix
        if (!meta.isModifier && meta.matches(event) && prefix.keys.isEmpty()) {
            if (prefix.metaPending) {
                session.resetPrefix()
                return false
            }
            if (prefix.isIdle && guards.mustPassThrough(editor, event)) return false
            session.prefix = prefix.copy(metaPending = true)
            return true
        }

        val metaActive = prefix.metaPending || metaHeld
        if ((metaActive || prefix.arg != null) && prefix.keys.isEmpty()) {
            KeyTranslator.digitOf(event, metaHeld, meta)?.let { digit ->
                session.prefix = PrefixState(arg = minOf((prefix.arg ?: 0) * 10 + digit, MAX_PREFIX_ARG))
                return true
            }
        }

        val keymap = keymap(settings)
        val candidates = KeyTranslator.candidates(event, metaActive, meta)
        candidates.firstOrNull { keymap.isPrefix(prefix.keys + it) }?.let { chord ->
            session.prefix = PrefixState(arg = prefix.arg, keys = prefix.keys + chord)
            return true
        }

        val context = CommandContext(editor, prefix, session)
        val command = (candidates.firstNotNullOfOrNull { keymap.lookup(prefix.keys + it) }
            ?: candidates.firstNotNullOfOrNull { keymap.lookup(it) }?.takeIf { prefix.keys.isNotEmpty() && it.id == "keyboard-quit" })
            ?.takeIf { it.isApplicable(context) }
        val fallbackIsPending = prefix.keys.isNotEmpty() || prefix.metaPending || prefix.arg != null
        val fallbackAllowed = fallbackIsPending || (metaHeld && !FallbackKeymap.activeKeymapBinds(event))
        val fallbackActions = if (command == null && fallbackAllowed) {
            FallbackKeymap.actionIds(settings.fallbackKeymap, prefix.keys, prefix.metaPending, metaHeld, event, candidates)
        } else emptyList()
        val actionsToRun = if (Mark.isActive(editor)) {
            fallbackActions.map { Mark.selectionVariant(it) ?: it }
        } else fallbackActions

        session.resetPrefix()
        if (command != null) {
            session.commandRunner.run(command, context)
            return true
        }
        if (actionsToRun.isNotEmpty() && session.commandRunner.runIdeAction(editor, actionsToRun, prefix.arg ?: 1, event)) return true
        return when {
            prefix.keys.isNotEmpty() -> {
                val key = if (KeyTranslator.isPlainPrintable(event, meta)) event.keyChar.toString() else describe(event, meta)
                session.echo.transient("${ChordNotation.formatSequence(prefix.keys)} $key is undefined")
                true
            }
            prefix.metaPending -> {
                session.echo.transient("${describe(event, meta)} is undefined")
                true
            }
            prefix.arg != null && KeyTranslator.isPlainPrintable(event, meta) -> {
                session.commandRunner.selfInsert(editor, event.keyChar, prefix.arg)
                true
            }
            else -> {
                if (Mark.isActive(editor) && prefix.keys.isEmpty()) {
                    val selectionActions = FallbackKeymap.activeKeymapActionIds(event).mapNotNull(Mark::selectionVariant)
                    if (selectionActions.isNotEmpty() && session.commandRunner.runIdeAction(editor, selectionActions, prefix.arg ?: 1, event)) return true
                }
                if (prefix.arg != null) session.echo.transient("Argument discarded")
                false
            }
        }
    }

    private fun keymap(settings: EmacsSettings.State): EmacsKeymap {
        if (cachedKeymap == null || cachedSettingsModificationCount != settings.modificationCount) {
            cachedKeymap = EmacsKeymap.build(settings, session.commandRegistry)
            cachedSettingsModificationCount = settings.modificationCount
        }
        return cachedKeymap!!
    }

    private fun describe(event: KeyEvent, meta: MetaKey): String = when {
        meta.matches(event) -> MetaKeyValidator.displayName(meta)
        event.isControlDown -> "C-${KeyEvent.getKeyText(event.keyCode).lowercase()}"
        else -> KeyEvent.getKeyText(event.keyCode)
    }

    fun onMousePressed() {
        if (!session.prefix.isIdle || session.modal != null) session.abandon()
    }

    fun resetAll() {
        session.abandon()
        swallowTyped = false
        metaHeld = false
    }
}