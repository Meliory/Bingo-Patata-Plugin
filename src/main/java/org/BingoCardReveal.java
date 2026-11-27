package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

public class BingoCardReveal {

    public enum Speed {
        SLOW(30), NORMAL(20), FAST(10);
        final int ticksPerItem;
        Speed(int t) { this.ticksPerItem = t; }
    }

    private static final int INTRO_TICKS = 50;
    private static final int OUTRO_TICKS = 80;

    private static BukkitTask     currentTask     = null;
    private static Runnable        pendingComplete  = null;
    private static List<Player>    revealPlayers   = null;
    private static List<BingoItem> revealCard      = null;

    public static void start(Collection<Player> players, List<BingoItem> card, Speed speed, Runnable onComplete) {
        if (currentTask != null) currentTask.cancel();

        revealPlayers   = new ArrayList<>(players);
        revealCard      = new ArrayList<>(card);
        pendingComplete = onComplete;

        BingoScoreboard.setRevealIndex(0);
        for (Player p : revealPlayers) BingoScoreboard.showBingoCard(p);

        showIntro(revealPlayers);

        final int[] counter = {0};
        currentTask = new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                revealPlayers.removeIf(p -> !p.isOnline());
                if (counter[0] < revealCard.size()) {
                    showItemReveal(revealPlayers, revealCard.get(counter[0]), counter[0] + 1, revealCard.size());
                    BingoScoreboard.setRevealIndex(counter[0] + 1);
                    BingoScoreboard.updateAllTeamScoreboards();
                    counter[0]++;
                } else {
                    cancel();
                    currentTask = null;
                    showOutro(revealPlayers, revealCard);
                    Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(),
                            BingoCardReveal::triggerComplete, OUTRO_TICKS);
                }
            }
        }.runTaskTimer(BingoPatataPlugin.getInstance(), INTRO_TICKS, speed.ticksPerItem);
    }

    public static void skip() {
        if (!isRunning()) return;
        currentTask.cancel();
        currentTask = null;
        if (revealPlayers != null && revealCard != null) {
            revealPlayers.removeIf(p -> !p.isOnline());
            BingoScoreboard.setRevealIndex(Integer.MAX_VALUE);
            BingoScoreboard.updateAllTeamScoreboards();
            showOutro(revealPlayers, revealCard);
        }
        Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(),
                BingoCardReveal::triggerComplete, OUTRO_TICKS);
    }

    public static boolean isRunning() { return currentTask != null; }

    /** Aborta el reveal sin ejecutar lo que venía después (para /bingo stop). */
    public static void cancel() {
        if (currentTask != null) currentTask.cancel();
        currentTask     = null;
        pendingComplete = null;
        revealPlayers   = null;
        revealCard      = null;
    }

    // ── Fases ────────────────────────────────────────────────────────────────

    private static void showIntro(List<Player> players) {
        Title intro = Title.title(
                Component.text("¡Carta de Bingo!").color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Component.text("Preparaos para ver vuestros ítems...").color(NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(1800), Duration.ofMillis(300))
        );
        for (Player p : players) {
            p.showTitle(intro);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 0.7f);
        }
    }

    private static void showItemReveal(List<Player> players, BingoItem item, int index, int total) {
        Component sprite = BingoItemText.sprite(item, false);
        String name   = BingoItemText.formatName(item);
        float pitch = 0.7f + (index / (float) total) * 0.8f;

        Title reveal = Title.title(
                sprite,
                Component.text(name).color(NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofMillis(50), Duration.ofMillis(550), Duration.ofMillis(100))
        );
        for (Player p : players) {
            p.showTitle(reveal);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, pitch);
        }
    }

    private static void showOutro(List<Player> players, List<BingoItem> card) {
        Title outro = Title.title(
                Component.text("¡Que empiece el juego!").color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD),
                Component.text("Buena suerte a todos").color(NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2500), Duration.ofMillis(600))
        );
        for (Player p : players) {
            p.showTitle(outro);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
            showCardInChat(p, card);
        }
    }

    private static void triggerComplete() {
        revealPlayers   = null;
        revealCard      = null;
        if (pendingComplete != null) {
            pendingComplete.run();
            pendingComplete = null;
        }
    }

    static void showCardInChat(Player player, List<BingoItem> card) {
        Team team = TeamManager.getplayerTeam(player);
        Set<BingoItem> teamItems = team != null ? BingoData.getTeamItems(team) : new HashSet<>();

        player.sendMessage(Component.text("══════ Carta de Bingo ══════").color(NamedTextColor.GOLD));
        player.sendMessage(Component.empty());

        for (int row = 0; row < 5; row++) {
            TextComponent.Builder line = Component.text();
            for (int col = 0; col < 5; col++) {
                BingoItem mat = card.get(row * 5 + col);
                line.append(BingoItemText.charWithHover(mat, teamItems.contains(mat)));
                if (col < 4) line.append(Component.text(" "));
            }
            player.sendMessage(line.build());
            if (row < 4) player.sendMessage(Component.empty());
        }

        player.sendMessage(Component.text("════════════════════════════").color(NamedTextColor.GOLD));
    }
}
