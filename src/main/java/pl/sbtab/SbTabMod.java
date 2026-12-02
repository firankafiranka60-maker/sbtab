package pl.sbtab;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static net.minecraft.server.command.CommandManager.literal;

public class SbTabMod implements ModInitializer {

    // Miejsca, w ktorych mod szuka configu TAB (pierwsze istniejace wygrywa)
    private static final String[] CONFIG_PATHS = {
            "plugins/TAB/config.yml",
            "config/tab/config.yml",
            "Tab/config.yml",
            "TAB/config.yml"
    };

    private static final int MAX_CHAT_LINES = 40;

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        // /sbtab tab -> otwiera / pokazuje caly config.yml pluginu TAB
        dispatcher.register(literal("sbtab")
                .requires(s -> s.hasPermissionLevel(2))
                .then(literal("tab").executes(ctx -> openConfig(ctx.getSource()))));

        // /cbtab sb -> przeladowuje TAB (wykonuje "tab reload") po edycji configu
        dispatcher.register(literal("cbtab")
                .requires(s -> s.hasPermissionLevel(2))
                .then(literal("sb").executes(ctx -> reloadTab(ctx.getSource()))));
    }

    private Path findConfig() {
        Path root = FabricLoader.getInstance().getGameDir();
        for (String p : CONFIG_PATHS) {
            Path path = root.resolve(p);
            if (Files.isRegularFile(path)) return path;
        }
        return null;
    }

    private int openConfig(ServerCommandSource source) {
        Path file = findConfig();
        if (file == null) {
            source.sendError(Text.literal("Nie znaleziono Tab/config.yml. Szukano w: " + String.join(", ", CONFIG_PATHS)));
            return 0;
        }

        // 1) Proba otwarcia pliku w domyslnym edytorze (dziala przy grze lokalnej / serwerze z GUI)
        boolean opened = false;
        try {
            if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(file.toFile());
                opened = true;
            }
        } catch (Exception ignored) {
        }

        source.sendFeedback(() -> Text.literal("Config TAB: " + file.toAbsolutePath()), false);
        if (opened) {
            source.sendFeedback(() -> Text.literal("Otwarto plik w edytorze."), false);
        }

        // 2) Zawsze pokaz zawartosc na czacie (serwer dedykowany nie ma edytora)
        try {
            List<String> lines = Files.readAllLines(file);
            int shown = Math.min(lines.size(), MAX_CHAT_LINES);
            for (int i = 0; i < shown; i++) {
                String line = lines.get(i);
                source.sendFeedback(() -> Text.literal(line), false);
            }
            if (lines.size() > shown) {
                int rest = lines.size() - shown;
                source.sendFeedback(() -> Text.literal("... (+" + rest + " linii, otworz plik, aby zobaczyc calosc)"), false);
            }
        } catch (Exception e) {
            source.sendError(Text.literal("Blad odczytu pliku: " + e.getMessage()));
            return 0;
        }
        return 1;
    }

    private int reloadTab(ServerCommandSource source) {
        source.getServer().getCommandManager().executeWithPrefix(source, "tab reload");
        source.sendFeedback(() -> Text.literal("Wykonano: /tab reload"), true);
        return 1;
    }
}
