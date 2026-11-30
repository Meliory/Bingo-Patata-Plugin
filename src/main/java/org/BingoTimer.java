package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

public class BingoTimer {

    private static BukkitRunnable timerTask;
    private static int timeLeftInSeconds;
    private static int timeElapsedSeconds;
    private static boolean isRunning = false;
    private static boolean isPaused = false;

    // Duración de la partida actual: se toma de timer_duration (config.yml) al arrancar
    private static int TOTAL_time = 3 * 60 * 60;

    private static final int TIME_2_HOURS_30_MIN = 9000;
    private static final int TIME_2_HOURS = 7200;
    private static final int TIME_1_HOUR_30_MIN = 5400;
    private static final int TIME_1_HOUR = 3600;
    private static final int TIME_30_MIN = 1800;
    private static final int TIME_15_MIN = 900;
    private static final int TIME_5_MIN = 300;

    private static final Set<Integer> announcedTimes = new HashSet<>();

    public static void startTimer(){
        if(isRunning){
            return;
        }

        if(BingoConfig.isSpeedrunMode()) {
            timeElapsedSeconds = 0;
        } else {
            TOTAL_time = BingoConfig.getTimerDuration();
            timeLeftInSeconds = TOTAL_time;
        }
        setupTimer();
    }

    /** Retomar una partida guardada (BingoGameSave) en el punto exacto en que se quedó. */
    public static void restore(int total, int left, int elapsed, boolean paused){
        if(isRunning){
            return;
        }
        TOTAL_time = total;
        timeLeftInSeconds = left;
        timeElapsedSeconds = elapsed;
        isPaused = paused;
        setupTimer();
    }

    public static int getTotalTime(){
        return TOTAL_time;
    }

    public static void resumeTimer(){
        if(isRunning){
            return;
        }
        setupTimer();
    }

    public static void setTimer(int seconds){
        timeLeftInSeconds = seconds;
    }

    private static void setupTimer(){
        isRunning = true;

        timerTask = new BukkitRunnable() {
            @Override
            public void run() {
                if(isPaused){
                    showTimeToAllPlayers();
                    return;
                }

                if(BingoConfig.isSpeedrunMode()) {
                    showTimeToAllPlayers();
                    timeElapsedSeconds++;
                } else {
                    if(timeLeftInSeconds <= 0){
                        endGame();
                        this.cancel();
                        return;
                    }

                    showTimeToAllPlayers();
                    checkTimeAnnouncements();
                    timeLeftInSeconds--;
                }
            }
        };

        timerTask.runTaskTimer(BingoPatataPlugin.getInstance(), 0L, 20L);
    }

    private static void checkTimeAnnouncements() {

        if (timeLeftInSeconds == TIME_2_HOURS_30_MIN && !announcedTimes.contains(TIME_2_HOURS_30_MIN)) {
            announceTimeRemaining("2 horas y 30 minutos", NamedTextColor.YELLOW);
            announcedTimes.add(TIME_2_HOURS_30_MIN);
        }
        else if (timeLeftInSeconds == TIME_2_HOURS && !announcedTimes.contains(TIME_2_HOURS)) {
            announceTimeRemaining("2 horas", NamedTextColor.YELLOW);
            announcedTimes.add(TIME_2_HOURS);
        }
        else if (timeLeftInSeconds == TIME_1_HOUR_30_MIN && !announcedTimes.contains(TIME_1_HOUR_30_MIN)) {
            announceTimeRemaining("1 hora y 30 minutos", NamedTextColor.GOLD);
            announcedTimes.add(TIME_1_HOUR_30_MIN);
        }
        else if (timeLeftInSeconds == TIME_1_HOUR && !announcedTimes.contains(TIME_1_HOUR)) {
            announceTimeRemaining("1 hora", NamedTextColor.GOLD);
            announcedTimes.add(TIME_1_HOUR);
        }
        else if (timeLeftInSeconds == TIME_30_MIN && !announcedTimes.contains(TIME_30_MIN)) {
            announceTimeRemaining("30 minutos", NamedTextColor.RED);
            announcedTimes.add(TIME_30_MIN);
        }
        else if (timeLeftInSeconds == TIME_15_MIN && !announcedTimes.contains(TIME_15_MIN)) {
            announceTimeRemaining("15 minutos", NamedTextColor.RED);
            announcedTimes.add(TIME_15_MIN);
        }
        else if (timeLeftInSeconds == TIME_5_MIN && !announcedTimes.contains(TIME_5_MIN)) {
            announceTimeRemaining("5 minutos", NamedTextColor.DARK_RED);
            announcedTimes.add(TIME_5_MIN);
        }
        else if (timeLeftInSeconds <= 5 && timeLeftInSeconds >= 1) {
            announceCountdown(timeLeftInSeconds);
        }
    }

    private static void announceTimeRemaining(String timeString, NamedTextColor color) {
        Bukkit.broadcast(Component.empty());
        Bukkit.broadcast(Component.text("═══════════════════════════", color));
        Bukkit.broadcast(Component.text("TIEMPO RESTANTE: " + timeString.toUpperCase(), color));
        Bukkit.broadcast(Component.text("═══════════════════════════", color));
        Bukkit.broadcast(Component.empty());

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.0f);
        }
    }

    private static void announceCountdown(int seconds) {
        NamedTextColor color = seconds <= 3 ? NamedTextColor.DARK_RED : NamedTextColor.RED;

        Bukkit.broadcast(Component.text("⏰ " + seconds + " SEGUNDOS RESTANTES", color).decorate(TextDecoration.BOLD));

        Title title = Title.title(
                Component.text(String.valueOf(seconds), color).decorate(TextDecoration.BOLD),
                Component.space(),
                Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(750), Duration.ofMillis(250))
        );

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f,
                    seconds <= 3 ? 2.0f : 1.5f);
        }
    }

    public static void stopTimer(){
        if(timerTask != null){
            timerTask.cancel();
        }
        isRunning = false;
        isPaused = false;
    }

    public static void pauseTimer(){
        if(!isRunning || isPaused){
            return;
        }
        isPaused = true;
        Bukkit.broadcast(Component.text("⏸ PARTIDA EN PAUSA", NamedTextColor.YELLOW).decorate(TextDecoration.BOLD));
    }

    public static void unpauseTimer(){
        if(!isRunning || !isPaused){
            return;
        }
        isPaused = false;
        Bukkit.broadcast(Component.text("▶ PARTIDA REANUDADA", NamedTextColor.GREEN).decorate(TextDecoration.BOLD));
    }

    public static boolean isPaused(){
        return isPaused;
    }

    private static void showTimeToAllPlayers(){
        Component actionBar;

        if(BingoConfig.isSpeedrunMode()) {
            if(isPaused){
                actionBar = Component.text("⏸ PAUSADO ", NamedTextColor.YELLOW)
                        .append(Component.text("| ", NamedTextColor.GRAY))
                        .append(Component.text("⏱ SPEEDRUN: ", NamedTextColor.GOLD))
                        .append(Component.text(formatTime(timeElapsedSeconds), NamedTextColor.WHITE));
            } else {
                actionBar = Component.text("⏱ SPEEDRUN: ", NamedTextColor.GOLD)
                        .append(Component.text(formatTime(timeElapsedSeconds), NamedTextColor.WHITE));
            }
        } else {
            if(isPaused){
                actionBar = Component.text("⏸ PAUSADO ", NamedTextColor.YELLOW)
                        .append(Component.text("| ", NamedTextColor.GRAY))
                        .append(Component.text(formatTime(timeLeftInSeconds), NamedTextColor.WHITE));
            } else {
                actionBar = Component.text(formatTime(timeLeftInSeconds));
            }
        }

        for(Player player : Bukkit.getOnlinePlayers()){
            player.sendActionBar(actionBar);
        }
    }

    private static String formatTime(int seconds){
        int hours = seconds/3600;
        int minutes = (seconds % 3600) / 60;
        int second = seconds % 60;

        return String.format("%02d:%02d:%02d", hours, minutes, second);
    }

    private static void endGame(){
        isRunning = false;
        BingoGameSave.clear();
        BingoCommands.endGame();
    }

    public static boolean isRunning(){
        return isRunning;
    }

    public static int getTimeLeft(){
        return timeLeftInSeconds;
    }

    public static String getActualTimeFormatted(){
        if(BingoConfig.isSpeedrunMode()) {
            return formatTime(timeElapsedSeconds);
        } else {
            return formatTime(TOTAL_time - timeLeftInSeconds);
        }
    }

    public static int getElapsedSeconds(){
        return timeElapsedSeconds;
    }
}
