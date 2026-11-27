package org;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.Objects;
import java.util.Set;

public class BingoItem {

    private static final Set<Material> POTION_MATERIALS = Set.of(
            Material.POTION, Material.SPLASH_POTION,
            Material.LINGERING_POTION, Material.TIPPED_ARROW
    );

    private final Material material;
    private final String potionBase; // null para items normales

    private BingoItem(Material material, String potionBase) {
        this.material = material;
        this.potionBase = potionBase;
    }

    public static BingoItem of(Material material) {
        return new BingoItem(material, null);
    }

    public static BingoItem ofPotion(Material material, String potionBase) {
        return new BingoItem(material, potionBase);
    }

    /** Construye un BingoItem desde un ItemStack (detecta PotionMeta si aplica). */
    public static BingoItem fromItemStack(ItemStack stack) {
        Material mat = stack.getType();
        if (POTION_MATERIALS.contains(mat) && stack.getItemMeta() instanceof PotionMeta meta) {
            PotionType type = meta.getBasePotionType();
            if (type != null) return new BingoItem(mat, normalize(type.name()));
        }
        return new BingoItem(mat, null);
    }

    /** Parsea "DIRT", "POTION:SWIFTNESS", "TIPPED_ARROW:STRENGTH", etc. */
    public static BingoItem fromKey(String key) {
        int colon = key.indexOf(':');
        if (colon < 0) return new BingoItem(Material.valueOf(key), null);
        Material mat = Material.valueOf(key.substring(0, colon));
        return new BingoItem(mat, key.substring(colon + 1));
    }

    /** Devuelve true si el ItemStack coincide con este ítem (para pociones ignora duración/potencia). */
    public boolean matches(ItemStack stack) {
        if (stack.getType() != material) return false;
        if (potionBase == null) return true;
        if (!(stack.getItemMeta() instanceof PotionMeta meta)) return false;
        PotionType type = meta.getBasePotionType();
        return type != null && normalize(type.name()).equals(potionBase);
    }

    public boolean isPotion() { return potionBase != null; }

    public String toKey() {
        return potionBase == null ? material.name() : material.name() + ":" + potionBase;
    }

    public char getChar() {
        return potionBase == null
                ? BingoItemsConfig.getItemChar(material)
                : BingoItemsConfig.getPotionChar(material, potionBase);
    }

    /** Color RGB del líquido de la poción, como lo pinta el cliente. */
    public int potionColor() {
        return toItemStack().getItemMeta() instanceof PotionMeta meta
                ? meta.computeEffectiveColor().asRGB()
                : 0x385DC6; // agua
    }

    /** Crea el ItemStack real de esta poción (para mostrar en inventario/hover). */
    public ItemStack toItemStack() {
        ItemStack stack = new ItemStack(material);
        if (potionBase != null && stack.getItemMeta() instanceof PotionMeta meta) {
            for (PotionType pt : PotionType.values()) {
                if (normalize(pt.name()).equals(potionBase)) {
                    meta.setBasePotionType(pt);
                    break;
                }
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public Material getMaterial() { return material; }
    public String getPotionBase() { return potionBase; }

    /** LONG_SWIFTNESS → SWIFTNESS, STRONG_HEALING → HEALING */
    public static String normalize(String potionTypeName) {
        if (potionTypeName.startsWith("LONG_"))   return potionTypeName.substring(5);
        if (potionTypeName.startsWith("STRONG_")) return potionTypeName.substring(7);
        return potionTypeName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BingoItem other)) return false;
        return material == other.material && Objects.equals(potionBase, other.potionBase);
    }

    @Override
    public int hashCode() { return Objects.hash(material, potionBase); }

    @Override
    public String toString() { return toKey(); }
}
