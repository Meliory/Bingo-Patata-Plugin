package org;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

public class BingoItemsConfig {

    private static List<BingoItem> enabledItems  = new ArrayList<>();
    private static List<BingoItem> disabledItems = new ArrayList<>();

    // Tipos base de poción (normalizados, sin LONG_/STRONG_), en orden fijo para codepoints
    public static final List<String> POTION_BASES = List.of(
            "UNCRAFTABLE", "WATER", "MUNDANE", "THICK", "AWKWARD",
            "NIGHT_VISION", "INVISIBILITY", "LEAPING", "FIRE_RESISTANCE",
            "SWIFTNESS", "SLOWNESS", "WATER_BREATHING", "HEALING", "HARMING",
            "POISON", "REGENERATION", "STRENGTH", "WEAKNESS", "LUCK",
            "TURTLE_MASTER", "SLOW_FALLING", "WIND_CHARGED", "WEAVING",
            "OOZING", "INFESTED"
    );

    static final List<Material> POTION_MATERIALS = List.of(
            Material.POTION, Material.SPLASH_POTION,
            Material.LINGERING_POTION, Material.TIPPED_ARROW
    );

    // Offsets de codepoint por tipo de recipiente
    private static final int POTION_CP    = 0xEA00;
    private static final int SPLASH_CP    = 0xEB00;
    private static final int LINGERING_CP = 0xEC00;
    private static final int TIPPED_CP    = 0xED00;

    private static final Set<String> DEFAULT_DISABLED = new HashSet<>(Arrays.asList(
            "COMMAND_BLOCK", "REPEATING_COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK",
            "COMMAND_BLOCK_MINECART",
            "BARRIER", "BEDROCK",
            "STRUCTURE_BLOCK", "STRUCTURE_VOID", "JIGSAW",
            "DEBUG_STICK", "TEST_BLOCK", "TEST_INSTANCE_BLOCK",
            "KNOWLEDGE_BOOK", "LIGHT",
            "TRIAL_SPAWNER", "SPAWNER", "VAULT",
            "END_PORTAL_FRAME", "REINFORCED_DEEPSLATE",
            "PETRIFIED_OAK_SLAB", "BUDDING_AMETHYST",
            "FARMLAND", "DIRT_PATH", "FROGSPAWN",
            "LARGE_FERN", "TALL_GRASS", "TALL_DRY_GRASS",
            "OPEN_EYEBLOSSOM", "CLOSED_EYEBLOSSOM",
            "SUSPICIOUS_SAND", "SUSPICIOUS_GRAVEL",
            "PLAYER_HEAD",
            "AIR", "CAVE_AIR", "VOID_AIR"
    ));

    public static void loadOrGenerate(BingoPatataPlugin plugin) {
        File file = new File(plugin.getDataFolder(), "items.yml");
        if (!file.exists()) generate(plugin, file);
        else load(file);
        plugin.getLogger().info("[BingoItemsConfig] Items cargados: " + enabledItems.size() +
                " activos, " + disabledItems.size() + " desactivados");
    }

    private static void generate(BingoPatataPlugin plugin, File file) {
        plugin.getLogger().info("[BingoItemsConfig] Generando items.yml...");

        List<Material> allItems = allItemMaterials();

        List<String> enabled  = new ArrayList<>();
        List<String> disabled = new ArrayList<>();

        for (Material m : allItems) {
            (isDefaultDisabled(m) ? disabled : enabled).add(m.name());
        }

        // Todas las pociones van a disabled por defecto; el usuario activa las que quiera
        for (Material potionMat : POTION_MATERIALS) {
            for (String base : POTION_BASES) {
                disabled.add(potionMat.name() + ":" + base);
            }
        }

        FileConfiguration config = new YamlConfiguration();
        config.set("enabled", enabled);
        config.set("disabled", disabled);
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("[BingoItemsConfig] Error al guardar items.yml: " + e.getMessage());
        }
        loadFromLists(enabled, disabled);
    }

    private static List<Material> allItemMaterials() {
        return Arrays.stream(Material.values())
                .filter(m -> !m.name().startsWith("LEGACY_"))
                .filter(Material::isItem)
                .filter(m -> !POTION_MATERIALS.contains(m))
                .sorted(Comparator.comparing(Material::name))
                .collect(Collectors.toList());
    }

    private static void load(File file) {
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        List<String> enabled  = new ArrayList<>(config.getStringList("enabled"));
        List<String> disabled = new ArrayList<>(config.getStringList("disabled"));

        // Ítems que no estaban en el items.yml (p. ej. tras actualizar de versión de Minecraft)
        Set<String> known = new HashSet<>(enabled);
        known.addAll(disabled);
        List<String> added = new ArrayList<>();
        for (Material m : allItemMaterials()) {
            if (known.contains(m.name())) continue;
            (isDefaultDisabled(m) ? disabled : enabled).add(m.name());
            added.add(m.name());
        }
        if (!added.isEmpty()) {
            config.set("enabled", enabled);
            config.set("disabled", disabled);
            try {
                config.save(file);
                BingoPatataPlugin.getInstance().getLogger().info("[BingoItemsConfig] Añadidos " + added.size()
                        + " ítems nuevos a items.yml: " + String.join(", ", added));
            } catch (IOException e) {
                BingoPatataPlugin.getInstance().getLogger().severe("[BingoItemsConfig] Error al guardar items.yml: " + e.getMessage());
            }
        }
        loadFromLists(enabled, disabled);
    }

    private static void loadFromLists(List<String> enabledKeys, List<String> disabledKeys) {
        enabledItems.clear();
        disabledItems.clear();
        for (String key : enabledKeys) {
            try { enabledItems.add(BingoItem.fromKey(key)); }
            catch (Exception e) {
                BingoPatataPlugin.getInstance().getLogger()
                        .warning("[BingoItemsConfig] Item desconocido en enabled: " + key);
            }
        }
        for (String key : disabledKeys) {
            try { disabledItems.add(BingoItem.fromKey(key)); }
            catch (Exception ignored) {}
        }
    }

    private static boolean isDefaultDisabled(Material m) {
        String name = m.name();
        return DEFAULT_DISABLED.contains(name)
                || name.endsWith("_SPAWN_EGG")
                || name.endsWith("_POTTERY_SHERD")
                || name.endsWith("_BANNER_PATTERN")
                || name.startsWith("INFESTED_");
    }

    public static void reload(BingoPatataPlugin plugin) {
        File file = new File(plugin.getDataFolder(), "items.yml");
        if (file.exists()) { load(file); plugin.getLogger().info("[BingoItemsConfig] items.yml recargado"); }
        else loadOrGenerate(plugin);
    }

    /** Permite o prohíbe ítems desde el editor y guarda items.yml. */
    public static void setEnabled(Collection<BingoItem> items, boolean enabled) {
        for (BingoItem item : items) {
            enabledItems.remove(item);
            disabledItems.remove(item);
            (enabled ? enabledItems : disabledItems).add(item);
        }
        enabledItems.sort(Comparator.comparing(BingoItem::toKey));
        disabledItems.sort(Comparator.comparing(BingoItem::toKey));

        FileConfiguration config = new YamlConfiguration();
        config.set("enabled", enabledItems.stream().map(BingoItem::toKey).collect(Collectors.toList()));
        config.set("disabled", disabledItems.stream().map(BingoItem::toKey).collect(Collectors.toList()));
        try {
            config.save(new File(BingoPatataPlugin.getInstance().getDataFolder(), "items.yml"));
        } catch (IOException e) {
            BingoPatataPlugin.getInstance().getLogger().severe("[BingoItemsConfig] Error al guardar items.yml: " + e.getMessage());
        }
        BingoCard.refreshPool();
    }

    public static List<BingoItem> getEnabledItems()  { return Collections.unmodifiableList(enabledItems); }
    public static List<BingoItem> getDisabledItems() { return Collections.unmodifiableList(disabledItems); }

    // Codepoint de sprite para items normales (ordinal estable entre versiones de MC)
    public static char getItemChar(Material material) {
        return (char) (0xE000 + material.ordinal());
    }

    // Codepoint de sprite para pociones
    public static char getPotionChar(Material material, String potionBase) {
        int idx = POTION_BASES.indexOf(potionBase);
        if (idx < 0) idx = 0;
        int cp = switch (material) {
            case SPLASH_POTION    -> SPLASH_CP;
            case LINGERING_POTION -> LINGERING_CP;
            case TIPPED_ARROW     -> TIPPED_CP;
            default               -> POTION_CP;
        };
        return (char) (cp + idx);
    }

    public static final char NEGATIVE_SPACER = ''; // advance negativo en el RP
    public static final char DONE_OVERLAY    = ''; // overlay de "completado"
}
