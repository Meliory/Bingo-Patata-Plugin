package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class BingoProcess {

    public static void processItemPlayer(Player player, BingoItem item) {
        try {
            if (!BingoTimer.isRunning() || BingoTimer.isPaused()) return;
            if (player == null || item == null) return;
            Team team = TeamManager.getplayerTeam(player);
            if (team == null) return;
            if (BingoData.hasTeamItem(team, item)) return;

            Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(),
                    () -> removeItemFromInventory(player, item), 1L);

            processItemForTeam(team, player, item);
        } catch (Exception e) {
            Bukkit.getLogger().severe("[BingoProcess] Error en processItemPlayer: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Cuenta cualquier ítem de la tarjeta que esté en un inventario, llegue como llegue: cubos de mobs
     * (ajolote, peces), leche, botellas... que aparecen en la mano sin evento de recoger ni craftear.
     */
    public static void scanInventories() {
        if (!BingoTimer.isRunning() || BingoTimer.isPaused()) return;
        List<BingoItem> card = BingoCard.getActiveCard();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Team team = TeamManager.getplayerTeam(player);
            if (team == null) continue;
            for (ItemStack stack : player.getInventory().getContents()) {
                if (stack == null || stack.getType().isAir()) continue;
                BingoItem item = BingoItem.fromItemStack(stack);
                if (card.contains(item) && !BingoData.hasTeamItem(team, item)) processItemPlayer(player, item);
            }
        }
    }

    public static void processItemTeam(Team team, BingoItem item) {
        if (BingoData.hasTeamItem(team, item)) return;
        processItemForTeam(team, null, item);
    }

    public static void removeItemTeam(Team team, BingoItem item) {
        if (!BingoData.hasTeamItem(team, item)) return;
        BingoData.removeTeamItem(team, item);
        BingoScoreboard.updateTeamScoreboard(team);
        for (UUID uuid : team.getPlayers()) {
            Player tp = Bukkit.getPlayer(uuid);
            if (tp != null && tp.isOnline())
                tp.sendMessage(Component.text("Al equipo se le ha quitado: ", NamedTextColor.GREEN)
                        .append(Component.text(BingoItemText.formatName(item), NamedTextColor.WHITE)));
        }
    }

    private static void processItemForTeam(Team team, Player player, BingoItem item) {
        List<BingoItem> bingoItems = BingoCard.getActiveCard();
        Set<BingoItem> teamItemsBefore = new HashSet<>(BingoData.getTeamItems(team));
        int itemsBefore = teamItemsBefore.size();

        BingoData.addTeamItem(team, item);
        BingoScoreboard.updateTeamScoreboard(team);

        String gameTime = BingoTimer.getActualTimeFormatted();
        if (player != null) BingoLogger.logItem(team, player, item.toKey(), gameTime);

        Set<BingoItem> teamItemsAfter = BingoData.getTeamItems(team);
        int itemsAfter = teamItemsAfter.size();

        String playerName = player != null ? player.getName() : "Admin";
        var placeholders = MessageManager.builder()
                .add("player", playerName)
                .add("team", team.getName())
                .add("team_color", team.getColorTag())
                .add("item", BingoItemText.miniMessageWithHover(item))
                .build();

        if (BingoConfig.isBroadcastItemAnnouncements()) {
            MessageManager.broadcast("item.obtained_broadcast", placeholders);
        } else {
            MessageManager.broadcastToTeam(team, "item.obtained_team", placeholders);
        }

        for (UUID uuid : team.getPlayers()) {
            Player tp = Bukkit.getPlayer(uuid);
            if (tp != null && tp.isOnline())
                tp.playSound(tp.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!team.HasPlayer(online.getUniqueId()))
                online.playSound(online.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.2f);
        }

        // Detectar líneas nuevas
        Set<BingoData.CompletedLine> linesBef = BingoData.getCompletedLines(teamItemsBefore, bingoItems);
        Set<BingoData.CompletedLine> linesAft = BingoData.getCompletedLines(teamItemsAfter, bingoItems);
        Set<BingoData.CompletedLine> newLines  = new HashSet<>(linesAft);
        newLines.removeAll(linesBef);

        if (!newLines.isEmpty()) {
            var linePlaceholders = MessageManager.builder()
                    .add("team", team.getName())
                    .add("team_color", team.getColorTag())
                    .build();

            for (BingoData.CompletedLine line : newLines) {
                String messageKey;
                String lineTypeStr;
                switch (line.getType()) {
                    case HORIZONTAL:
                        messageKey = BingoConfig.isBroadcastItemAnnouncements()
                                ? "item.line_completed_horizontal_broadcast" : "item.line_completed_horizontal_team";
                        lineTypeStr = "HORIZONTAL"; break;
                    case VERTICAL:
                        messageKey = BingoConfig.isBroadcastItemAnnouncements()
                                ? "item.line_completed_vertical_broadcast" : "item.line_completed_vertical_team";
                        lineTypeStr = "VERTICAL"; break;
                    case DIAGONAL:
                        messageKey = BingoConfig.isBroadcastItemAnnouncements()
                                ? "item.line_completed_diagonal_broadcast" : "item.line_completed_diagonal_team";
                        lineTypeStr = "DIAGONAL"; break;
                    default: continue;
                }
                BingoLogger.logEvent(team.getName() + " completó LÍNEA " + lineTypeStr, gameTime);
                if (BingoConfig.isBroadcastItemAnnouncements()) MessageManager.broadcast(messageKey, linePlaceholders);
                else MessageManager.broadcastToTeam(team, messageKey, linePlaceholders);
                for (UUID uuid : team.getPlayers()) {
                    Player tp = Bukkit.getPlayer(uuid);
                    if (tp != null && tp.isOnline())
                        tp.playSound(tp.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                }
            }

            if (BingoConfig.isSpeedrunMode() && "line".equalsIgnoreCase(BingoConfig.getSpeedrunGoal())) {
                Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(), () -> {
                    BingoTimer.stopTimer();
                    BingoGameSave.clear();
                    Bukkit.broadcast(Component.text("¡SPEEDRUN COMPLETADO!", NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
                    Bukkit.broadcast(Component.text("Equipo ", NamedTextColor.YELLOW).append(team.getColoredName()).append(Component.text(" completó una línea!", NamedTextColor.YELLOW)));
                    Bukkit.broadcast(Component.text("Tiempo final: ", NamedTextColor.GRAY).append(Component.text(BingoTimer.getActualTimeFormatted(), NamedTextColor.WHITE)));
                    for (Player p : Bukkit.getOnlinePlayers())
                        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                }, 100L);
                return;
            }
        }

        // Detectar bingo completo
        if (itemsBefore < bingoItems.size() && itemsAfter == bingoItems.size()) {
            BingoLogger.logEvent(team.getName() + " completó el BINGO COMPLETO! (25/25 items)", gameTime);
            var bingoPlaceholders = MessageManager.builder()
                    .add("team", team.getName())
                    .add("team_color", team.getColorTag())
                    .build();
            if (BingoConfig.isBroadcastItemAnnouncements()) MessageManager.broadcast("item.bingo_completed_broadcast", bingoPlaceholders);
            else MessageManager.broadcastToTeam(team, "item.bingo_completed_team", bingoPlaceholders);
            for (UUID uuid : team.getPlayers()) {
                Player tp = Bukkit.getPlayer(uuid);
                if (tp != null && tp.isOnline())
                    tp.playSound(tp.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.5f);
            }
            boolean shouldEnd = BingoConfig.isEndGameOnBingoComplete()
                    || (BingoConfig.isSpeedrunMode() && "bingo".equalsIgnoreCase(BingoConfig.getSpeedrunGoal()));
            if (shouldEnd) {
                Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(), () -> {
                    BingoTimer.stopTimer();
                    BingoGameSave.clear();
                    if (BingoConfig.isSpeedrunMode()) {
                        Bukkit.broadcast(Component.text("¡SPEEDRUN COMPLETADO!", NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
                        Bukkit.broadcast(Component.text("Equipo ", NamedTextColor.YELLOW).append(team.getColoredName()).append(Component.text(" completó el bingo completo!", NamedTextColor.YELLOW)));
                        Bukkit.broadcast(Component.text("Tiempo final: ", NamedTextColor.GRAY).append(Component.text(BingoTimer.getActualTimeFormatted(), NamedTextColor.WHITE)));
                    } else {
                        for (Player p : Bukkit.getOnlinePlayers())
                            p.sendMessage(Component.text("¡PARTIDA TERMINADA!", NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
                    }
                    for (Player p : Bukkit.getOnlinePlayers())
                        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                }, 100L);
            }
        }
    }

    private static void removeItemFromInventory(Player player, BingoItem bingoItem) {
        try {
            if (player == null || bingoItem == null) return;
            // Cogido con el ratón (resultado de crafteo, cofre...): un tick después sigue en el cursor
            ItemStack cursor = player.getItemOnCursor();
            if (!cursor.getType().isAir() && bingoItem.matches(cursor)) {
                cursor.setAmount(cursor.getAmount() - 1);
                player.setItemOnCursor(cursor.getAmount() > 0 ? cursor : null);
                return;
            }
            PlayerInventory inventory = player.getInventory();
            for (ItemStack stack : inventory.getContents()) {
                if (stack != null && bingoItem.matches(stack)) {
                    stack.setAmount(stack.getAmount() - 1); // a 0 desaparece; remove(stack) quitaría todas las pilas iguales
                    break;
                }
            }
        } catch (Exception e) {
            Bukkit.getLogger().severe("[BingoProcess] Error en removeItemFromInventory: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
