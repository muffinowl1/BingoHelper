package io.github.lilfroggy.bingohelper.command.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import io.github.lilfroggy.bingohelper.command.ClientCommand;
import io.github.lilfroggy.bingohelper.util.ChatLib;
import io.github.lilfroggy.bingohelper.util.DiagnosticExporter;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public class BhDiagnosticsCommand implements ClientCommand {
    @Override
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("bhdiagnostics").executes(this::execute));
    }

    @Override
    public String getName() {
        return "bhdiagnostics";
    }

    @Override
    public String getDescription() {
        return "Copies a diagnostic report and saves it in the config folder";
    }

    private int execute(CommandContext<FabricClientCommandSource> context) {
        DiagnosticExporter.Result result = DiagnosticExporter.export();
        if (result.file() == null) {
            ChatLib.chat("§cCould not export BingoHelper diagnostics.");
        } else {
            ChatLib.chat("§aDiagnostics copied to clipboard and saved at: §b" + result.file());
        }
        return 1;
    }
}
