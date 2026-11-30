package org;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scoreboard.Scoreboard;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Nombre de cada jugador con el color y el prefijo de su equipo: chat, tabulador y sobre la cabeza.
 * Lo de la cabeza va con equipos vanilla ("bingo_<id>") que tienen que existir en cada scoreboard,
 * porque cada equipo de bingo ve el suyo propio.
 */
public class BingoDisplayManager implements Listener {

    private static final String PREFIX = "bingo_";

    private static Component prefix(Team team) {
        return Component.text("[" + team.getName() + "] ", team.getColor());
    }

    private static Component fullName(Player player) {
        Team team = TeamManager.getplayerTeam(player);
        if (team == null) return Component.text(player.getName());
        return prefix(team).append(Component.text(player.getName(), team.getColor()));
    }

    private static void applyName(Player player) {
        Component name = fullName(player);
        player.displayName(name);
        player.playerListName(name);
    }

    public static void updatePlayerDisplay(Player player) {
        applyName(player);
        syncNametags();
    }

    public static void updateAllPlayersDisplay() {
        for (Player player : Bukkit.getOnlinePlayers()) applyName(player);
        syncNametags();
    }

    public static void resetAllPlayersDisplay() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.displayName(Component.text(player.getName()));
            player.playerListName(Component.text(player.getName()));
        }
    }

    /** Pone los equipos vanilla al día en todos los scoreboards que ven los jugadores. */
    public static void syncNametags() {
        Set<Scoreboard> boards = new HashSet<>(BingoScoreboard.allScoreboards());
        boards.add(Bukkit.getScoreboardManager().getMainScoreboard());
        for (Player p : Bukkit.getOnlinePlayers()) boards.add(p.getScoreboard());
        for (Scoreboard board : boards) applyTeams(board);
    }

    /** Equipos vanilla de un scoreboard: color, prefijo y jugadores de cada equipo de bingo. */
    public static void applyTeams(Scoreboard board) {
        Set<String> wanted = new HashSet<>();
        for (Team team : TeamManager.getAllTeams()) {
            String id = PREFIX + team.getID();
            wanted.add(id);
            org.bukkit.scoreboard.Team vt = board.getTeam(id);
            if (vt == null) vt = board.registerNewTeam(id);
            vt.color(team.getColor());
            vt.prefix(prefix(team));

            Set<String> names = new HashSet<>();
            for (UUID uuid : team.getPlayers()) {
                OfflinePlayer p = Bukkit.getOfflinePlayer(uuid);
                if (p.getName() != null) names.add(p.getName());
            }
            for (String entry : new HashSet<>(vt.getEntries())) if (!names.contains(entry)) vt.removeEntry(entry);
            for (String name : names) if (!vt.hasEntry(name)) vt.addEntry(name);
        }
        for (org.bukkit.scoreboard.Team vt : new HashSet<>(board.getTeams())) {
            if (vt.getName().startsWith(PREFIX) && !wanted.contains(vt.getName())) vt.unregister();
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerChat(AsyncChatEvent event) {
        Component name = fullName(event.getPlayer());
        event.renderer((source, sourceDisplayName, message, viewer) ->
                Component.text("<").append(name).append(Component.text("> ")).append(message));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(), () -> updatePlayerDisplay(player), 5L);
    }
}
