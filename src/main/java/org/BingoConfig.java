package org;

import org.bukkit.configuration.file.FileConfiguration;

public class BingoConfig {

    private static FileConfiguration config;

    // ==================== MUNDOS ====================
    private static boolean shareWorld;
    private static String vanillaOverworld;
    private static String vanillaNether;
    private static String vanillaEnd;

    // ==================== VISUALIZACIÓN ====================
    private static boolean useResourcePack;
    private static boolean showItemsBeforeStart;

    // ==================== TIMER ====================
    private static int timerDuration;

    // ==================== ANUNCIOS ====================
    private static boolean broadcastItemAnnouncements;

    // ==================== PARTIDA ====================
    private static boolean endGameOnBingoComplete;

    // ==================== MODO SPEEDRUN ====================
    private static boolean speedrunMode;
    private static String speedrunGoal;

    // ==================== OPTIMIZACIONES ====================
    private static long worldUnloadDelay;

    // ==================== GAMERULES ====================
    private static boolean showAdvancementMessages;
    private static boolean spawnMobs;
    private static boolean advanceTime;
    private static boolean mobGriefing;
    private static int fireSpreadRadius;

    /**
     * Carga la configuración desde el archivo config.yml
     */
    public static void loadConfig(FileConfiguration fileConfig) {
        config = fileConfig;

        // Mundos
        shareWorld = config.getBoolean("share_world", false);
        vanillaOverworld = config.getString("vanilla_worlds.overworld", "world");
        vanillaNether = config.getString("vanilla_worlds.nether", "world_nether");
        vanillaEnd = config.getString("vanilla_worlds.end", "world_the_end");

        useResourcePack = config.getBoolean("use_resource_pack", true);
        showItemsBeforeStart = config.getBoolean("show_items_before_start", false);

        // Timer
        timerDuration = config.getInt("timer_duration", 10800);

        // Anuncios
        broadcastItemAnnouncements = config.getBoolean("broadcast_item_announcements", false);

        // Partida
        endGameOnBingoComplete = config.getBoolean("end_game_on_bingo_complete", false);

        // Modo Speedrun
        speedrunMode = config.getBoolean("speedrun_mode", false);
        speedrunGoal = config.getString("speedrun_goal", "line");

        // Optimizaciones
        worldUnloadDelay = config.getLong("world_unload_delay", 300000L);

        // GameRules
        showAdvancementMessages = config.getBoolean("gamerules.show_advancement_messages", false);
        spawnMobs = config.getBoolean("gamerules.spawn_mobs", true);
        advanceTime = config.getBoolean("gamerules.advance_time", true);
        mobGriefing = config.getBoolean("gamerules.mob_griefing", true);
        fireSpreadRadius = config.getInt("gamerules.fire_spread_radius", 128);

        BingoPatataPlugin.getInstance().getLogger().info("[BingoConfig] Configuración cargada correctamente");
        BingoPatataPlugin.getInstance().getLogger().info("[BingoConfig] Modo compartir mundos: " + shareWorld);
    }

    /**
     * Recarga la configuración
     */
    public static void reloadConfig() {
        BingoPatataPlugin plugin = BingoPatataPlugin.getInstance();
        plugin.reloadConfig();
        loadConfig(plugin.getConfig());
    }

    // ==================== GETTERS ====================

    public static boolean isShareWorld() {
        return shareWorld;
    }

    public static String getVanillaOverworld() {
        return vanillaOverworld;
    }

    public static String getVanillaNether() {
        return vanillaNether;
    }

    public static String getVanillaEnd() {
        return vanillaEnd;
    }

    public static int getTimerDuration() {
        return timerDuration;
    }

    public static long getWorldUnloadDelay() {
        return worldUnloadDelay;
    }

    public static boolean isShowAdvancementMessages() {
        return showAdvancementMessages;
    }

    public static boolean isSpawnMobs() {
        return spawnMobs;
    }

    public static boolean isAdvanceTime() {
        return advanceTime;
    }

    public static boolean isMobGriefing() {
        return mobGriefing;
    }

    public static int getFireSpreadRadius() {
        return fireSpreadRadius;
    }

    public static boolean isBroadcastItemAnnouncements() {
        return broadcastItemAnnouncements;
    }

    public static boolean isEndGameOnBingoComplete() {
        return endGameOnBingoComplete;
    }

    public static boolean isSpeedrunMode() {
        return speedrunMode;
    }

    public static String getSpeedrunGoal() {
        return speedrunGoal;
    }

    public static boolean isUseResourcePack() {
        return useResourcePack;
    }

    public static boolean isShowItemsBeforeStart() {
        return showItemsBeforeStart;
    }
}
