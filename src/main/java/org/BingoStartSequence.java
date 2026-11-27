package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Secuencia de inicio de partida configurable (config.yml → start_sequence).
 * Pasos: "countdown:<seg>", "reveal:<slow|normal|fast>", "card_chat", "wait:<seg>".
 */
public final class BingoStartSequence {

    private BingoStartSequence() {}

    public static final List<String> DEFAULT = List.of("countdown:3", "reveal:normal");

    private static boolean running = false;
    // Sube al cancelar: lo que ya estaba programado comprueba que sigue siendo de la secuencia vigente
    private static int generation = 0;

    /** Mientras dura la secuencia el sidebar no enseña la tarjeta antes de tiempo. */
    public static boolean isRunning() { return running; }

    public static List<String> load() {
        List<String> steps = BingoPatataPlugin.getInstance().getConfig().getStringList("start_sequence");
        return steps.isEmpty() ? new ArrayList<>(DEFAULT) : new ArrayList<>(steps);
    }

    public static void save(List<String> steps) {
        BingoPatataPlugin plugin = BingoPatataPlugin.getInstance();
        plugin.getConfig().set("start_sequence", steps);
        plugin.saveConfig();
    }

    public static String type(String step) {
        return step.split(":", 2)[0].toLowerCase(Locale.ROOT);
    }

    public static String arg(String step, String fallback) {
        String[] p = step.split(":", 2);
        return p.length > 1 ? p[1] : fallback;
    }

    public static int seconds(String step, int fallback) {
        try { return Math.max(1, Integer.parseInt(arg(step, String.valueOf(fallback)))); }
        catch (NumberFormatException e) { return fallback; }
    }

    /** Texto legible de un paso, para los menús. */
    public static String describe(String step) {
        return switch (type(step)) {
            case "countdown" -> "Cuenta atrás (" + seconds(step, 3) + " s)";
            case "reveal" -> "Reveal de ítems (" + switch (arg(step, "normal")) {
                case "slow" -> "lento";
                case "fast" -> "rápido";
                default -> "normal";
            } + ")";
            case "card_chat" -> "Mostrar tarjeta en el chat";
            case "wait" -> "Espera (" + seconds(step, 5) + " s)";
            default -> "Paso desconocido: " + step;
        };
    }

    /** Ejecuta los pasos en orden y al acabar llama a onFinish. */
    public static void run(List<Player> players, Runnable onFinish) {
        running = true;
        int gen = ++generation;
        BingoScoreboard.updateAllTeamScoreboards(); // ocultar la tarjeta si se estaba enseñando antes de empezar
        next(load(), 0, players, () -> { running = false; onFinish.run(); }, gen);
    }

    /** /bingo stop durante la secuencia: no se ejecuta ningún paso más ni el arranque del timer. */
    public static void cancel() {
        generation++;
        running = false;
        BingoCardReveal.cancel();
    }

    private static void next(List<String> steps, int i, List<Player> players, Runnable onFinish, int gen) {
        if (gen != generation) return;
        players.removeIf(p -> !p.isOnline());
        if (i >= steps.size()) {
            onFinish.run();
            return;
        }
        String step = steps.get(i);
        Runnable cont = () -> next(steps, i + 1, players, onFinish, gen);
        List<BingoItem> card = BingoCard.getActiveCard();
        switch (type(step)) {
            case "countdown" -> countdown(players, seconds(step, 3), cont);
            case "reveal" -> BingoCardReveal.start(players, card, speed(arg(step, "normal")), cont);
            case "card_chat" -> {
                for (Player p : players) BingoCardReveal.showCardInChat(p, card);
                cont.run();
            }
            case "wait" -> later(seconds(step, 5) * 20L, cont);
            default -> {
                BingoPatataPlugin.getInstance().getLogger().warning("[BingoStartSequence] Paso desconocido: " + step);
                cont.run();
            }
        }
    }

    private static BingoCardReveal.Speed speed(String s) {
        try { return BingoCardReveal.Speed.valueOf(s.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { return BingoCardReveal.Speed.NORMAL; }
    }

    private static void countdown(List<Player> players, int seconds, Runnable cont) {
        for (int s = seconds; s >= 1; s--) {
            final int n = s;
            later((long) (seconds - s) * 20L, () -> {
                Title title = Title.title(
                        Component.text(String.valueOf(n), NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                        Component.empty(),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(100)));
                for (Player p : players) {
                    p.showTitle(title);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
                }
            });
        }
        later(seconds * 20L, cont);
    }

    private static void later(long ticks, Runnable task) {
        int gen = generation;
        Bukkit.getScheduler().runTaskLater(BingoPatataPlugin.getInstance(), () -> { if (gen == generation) task.run(); }, ticks);
    }
}
