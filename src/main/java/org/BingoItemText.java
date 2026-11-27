package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class BingoItemText {

    private static final Map<String, String> POTION_BASE_ES = Map.ofEntries(
            Map.entry("UNCRAFTABLE",    "Sin Elaborar"),
            Map.entry("WATER",          "Agua"),
            Map.entry("MUNDANE",        "Mundana"),
            Map.entry("THICK",          "Espesa"),
            Map.entry("AWKWARD",        "Extraña"),
            Map.entry("NIGHT_VISION",   "Visión Nocturna"),
            Map.entry("INVISIBILITY",   "Invisibilidad"),
            Map.entry("LEAPING",        "Salto"),
            Map.entry("FIRE_RESISTANCE","Resistencia al Fuego"),
            Map.entry("SWIFTNESS",      "Velocidad"),
            Map.entry("SLOWNESS",       "Lentitud"),
            Map.entry("WATER_BREATHING","Respiración Acuática"),
            Map.entry("HEALING",        "Curación"),
            Map.entry("HARMING",        "Daño Instantáneo"),
            Map.entry("POISON",         "Veneno"),
            Map.entry("REGENERATION",   "Regeneración"),
            Map.entry("STRENGTH",       "Fuerza"),
            Map.entry("WEAKNESS",       "Debilidad"),
            Map.entry("LUCK",           "Suerte"),
            Map.entry("TURTLE_MASTER",  "Maestro Tortuga"),
            Map.entry("SLOW_FALLING",   "Caída Lenta"),
            Map.entry("WIND_CHARGED",   "Cargado de Viento"),
            Map.entry("WEAVING",        "Tejido"),
            Map.entry("OOZING",         "Rezumante"),
            Map.entry("INFESTED",       "Infestado")
    );

    // ── API pública con BingoItem ─────────────────────────────────────────────

    public static String miniMessageWithHover(BingoItem item) {
        String name = formatName(item);
        if (item.isPotion()) {
            // Hover de texto para pociones (no requiere NBT en MiniMessage)
            return "<hover:show_text:'" + name + "'><yellow>" + name + "</yellow></hover>";
        }
        String key = item.getMaterial().getKey().toString();
        return "<hover:show_item:'" + key + "':1><yellow>" + name + "</yellow></hover>";
    }

    public static Component charWithHover(BingoItem item, boolean done) {
        ItemStack stack = item.isPotion() ? item.toItemStack() : new ItemStack(item.getMaterial());
        return sprite(item, done).hoverEvent(stack.asHoverEvent());
    }

    /** Icono del ítem: glifo del resource pack o sprite vanilla según use_resource_pack. */
    public static Component sprite(BingoItem item, boolean done) {
        if (!BingoConfig.isUseResourcePack()) return BingoSprites.of(item, done);
        String text = String.valueOf(item.getChar());
        if (done) text += BingoItemsConfig.NEGATIVE_SPACER + String.valueOf(BingoItemsConfig.DONE_OVERLAY);
        return Component.text(text);
    }

    public static String formatName(BingoItem item) {
        if (item.isPotion()) return formatPotionName(item.getMaterial(), item.getPotionBase());
        return formatName(item.getMaterial());
    }

    // ── Métodos con Material (compatibilidad interna) ─────────────────────────

    public static String miniMessageWithHover(Material material) {
        return miniMessageWithHover(BingoItem.of(material));
    }

    // Nombre en Title Case: "GOLDEN_CARROT" → "Golden Carrot"
    public static String formatName(Material material) {
        String[] words = material.name().toLowerCase().split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!word.isEmpty())
                result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(" ");
        }
        return result.toString().trim();
    }

    // ── Formato de pociones ───────────────────────────────────────────────────

    private static String formatPotionName(Material material, String potionBase) {
        String effect = POTION_BASE_ES.getOrDefault(potionBase, titleCase(potionBase));
        return switch (material) {
            case SPLASH_POTION    -> "Poción Splash de " + effect;
            case LINGERING_POTION -> "Poción de Zona de " + effect;
            case TIPPED_ARROW     -> "Flecha de " + effect;
            default               -> "Poción de " + effect;
        };
    }

    private static String titleCase(String s) {
        String[] words = s.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String w : words)
            if (!w.isEmpty()) sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(" ");
        return sb.toString().trim();
    }
}
