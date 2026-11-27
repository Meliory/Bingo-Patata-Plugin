package org;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class BingoDisplayManager implements Listener {

    public static void updatePlayerDisplay(Player player) {
        Team bingoTeam = TeamManager.getplayerTeam(player);

        if (bingoTeam != null) {
            NamedTextColor teamColor = bingoTeam.getColor();
            player.displayName(Component.text(player.getName(), teamColor));
            player.playerListName(Component.text(player.getName(), teamColor));
        } else {
            player.displayName(Component.text(player.getName()));
            player.playerListName(Component.text(player.getName()));
        }
    }

    public static void updateAllPlayersDisplay() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayerDisplay(player);
        }
    }

    public static void resetAllPlayersDisplay() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.displayName(Component.text(player.getName()));
            player.playerListName(Component.text(player.getName()));
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Team bingoTeam = TeamManager.getplayerTeam(player);

        if (bingoTeam != null) {
            Component coloredName = Component.text(player.getName(), bingoTeam.getColor());
            event.renderer((source, sourceDisplayName, message, viewer) ->
                    Component.text("<").append(coloredName).append(Component.text("> ")).append(message));
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(), () -> {
            updatePlayerDisplay(player);
        }, 5L);
    }
}
