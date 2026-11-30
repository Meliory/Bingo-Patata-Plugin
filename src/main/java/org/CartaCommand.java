package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** /carta para los jugadores: ver la tarjeta por chat y poner o quitar el sidebar. */
public class CartaCommand implements CommandExecutor, TabCompleter {

    private static final Component USAGE = Component.text("Usa: /carta chat  |  /carta mostrar <on|off>", NamedTextColor.YELLOW);

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Solo los jugadores pueden usar este comando");
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(USAGE);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "chat" -> {
                // Misma regla que el sidebar: antes de empezar solo si se permite ver la tarjeta
                boolean visible = BingoTimer.isRunning()
                        || (BingoConfig.isShowItemsBeforeStart() && !BingoStartSequence.isRunning());
                if (!visible) player.sendMessage(Component.text("La tarjeta se verá cuando empiece la partida", NamedTextColor.YELLOW));
                else BingoCardReveal.showCardInChat(player, BingoCard.getActiveCard());
            }
            case "mostrar" -> {
                if (args.length < 2 || !(args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    player.sendMessage(USAGE);
                } else if (TeamManager.getplayerTeam(player) == null) {
                    player.sendMessage(Component.text("Necesitas estar en un equipo para ver la tarjeta", NamedTextColor.RED));
                } else if (args[1].equalsIgnoreCase("on")) {
                    BingoScoreboard.showBingoCard(player);
                } else {
                    BingoScoreboard.hideBingoCard(player);
                }
            }
            default -> player.sendMessage(USAGE);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String alias, String[] args) {
        if (args.length == 1) return filter(List.of("chat", "mostrar"), args[0]);
        if (args.length == 2 && args[0].equalsIgnoreCase("mostrar")) return filter(List.of("on", "off"), args[1]);
        return List.of();
    }

    private static List<String> filter(List<String> options, String typed) {
        return options.stream().filter(o -> o.startsWith(typed.toLowerCase())).toList();
    }
}
