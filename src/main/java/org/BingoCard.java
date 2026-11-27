package org;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class BingoCard {

    private static List<BingoItem> itemPool   = new ArrayList<>();
    private static List<BingoItem> activeCard = new ArrayList<>();

    private static File cardFile() {
        return new File(BingoPatataPlugin.getInstance().getDataFolder(), "card.yml");
    }

    public static void initialize() {
        itemPool   = new ArrayList<>(BingoItemsConfig.getEnabledItems());
        activeCard = loadFromFile();
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public static List<BingoItem> getItemPool()   { return Collections.unmodifiableList(itemPool); }
    public static List<BingoItem> getActiveCard() { return Collections.unmodifiableList(activeCard); }
    public static boolean isItemOnBingo(BingoItem item) { return activeCard.contains(item); }

    // ── Mutaciones (guardan en card.yml) ─────────────────────────────────────

    public static void generateRandomCard() {
        List<BingoItem> pool = new ArrayList<>(itemPool);
        Collections.shuffle(pool);
        activeCard = new ArrayList<>(pool.subList(0, Math.min(25, pool.size())));
        saveToFile();
    }

    public static void setActiveCard(List<BingoItem> items) {
        activeCard = new ArrayList<>(items);
        saveToFile();
    }

    public static void resetToDefault() {
        activeCard = new ArrayList<>(itemPool.subList(0, Math.min(25, itemPool.size())));
        saveToFile();
    }

    /** Tras cambiar los ítems permitidos: el pool de la tarjeta aleatoria se actualiza, la tarjeta actual no. */
    public static void refreshPool() {
        itemPool = new ArrayList<>(BingoItemsConfig.getEnabledItems());
    }

    public static void reload() {
        BingoItemsConfig.reload(BingoPatataPlugin.getInstance());
        itemPool   = new ArrayList<>(BingoItemsConfig.getEnabledItems());
        activeCard = loadFromFile();
    }

    // ── Persistencia ─────────────────────────────────────────────────────────

    private static List<BingoItem> loadFromFile() {
        File file = cardFile();
        if (file.exists()) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            List<String> keys = yaml.getStringList("card");
            if (!keys.isEmpty()) {
                List<BingoItem> loaded = new ArrayList<>();
                for (String key : keys) {
                    try {
                        loaded.add(BingoItem.fromKey(key));
                    } catch (Exception e) {
                        BingoPatataPlugin.getInstance().getLogger()
                                .warning("[BingoCard] Item desconocido en card.yml: " + key);
                    }
                }
                if (loaded.size() == 25) {
                    BingoPatataPlugin.getInstance().getLogger().info("[BingoCard] Carta cargada desde card.yml");
                    return loaded;
                }
                BingoPatataPlugin.getInstance().getLogger()
                        .warning("[BingoCard] card.yml tiene " + loaded.size() + " items válidos (se esperaban 25), usando pool por defecto");
            }
        }
        return new ArrayList<>(itemPool.subList(0, Math.min(25, itemPool.size())));
    }

    private static void saveToFile() {
        File file = cardFile();
        YamlConfiguration yaml = new YamlConfiguration();
        List<String> keys = new ArrayList<>();
        for (BingoItem item : activeCard) keys.add(item.toKey());
        yaml.set("card", keys);
        try {
            yaml.save(file);
        } catch (IOException e) {
            BingoPatataPlugin.getInstance().getLogger()
                    .severe("[BingoCard] Error al guardar card.yml: " + e.getMessage());
        }
    }
}
