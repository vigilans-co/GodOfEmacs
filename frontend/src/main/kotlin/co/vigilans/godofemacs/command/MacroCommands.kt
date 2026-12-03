package co.vigilans.godofemacs.command

internal class MacroStartCommand : EmacsCommand {
    override val id = "kmacro-start-macro"
    override val recordable = false
    override fun execute(ctx: CommandContext): CommandResult {
        if (ctx.session.recorder.isRecording) return CommandResult.Failed("Already defining kbd macro")
        ctx.session.recorder.start()
        ctx.session.refreshEcho()
        return CommandResult.Ok
    }
}

internal class MacroEndCommand : EmacsCommand {
    override val id = "kmacro-end-macro"
    override val recordable = false
    override fun execute(ctx: CommandContext): CommandResult {
        if (!ctx.session.recorder.isRecording) return CommandResult.Failed("Not defining kbd macro")
        val steps = ctx.session.recorder.stop()
        if (steps.isEmpty()) {
            ctx.session.echo.show("Ignore empty macro")
        } else {
            ctx.session.lastMacro = steps
            ctx.session.echo.show("Keyboard macro defined")
        }
        return CommandResult.Ok
    }
}

internal class MacroCallCommand : EmacsCommand {
    override val id = "kmacro-call-macro"
    override val recordable = false
    override fun execute(ctx: CommandContext): CommandResult = ctx.session.macroPlayer.play(ctx.editor, ctx.count)
}