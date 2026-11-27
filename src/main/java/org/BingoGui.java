package org;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Utilidades comunes de los menús de cofre del editor. */
public final class BingoGui {

    private BingoGui() {}

    // Fuente del resource pack con los fondos (tools/gui_backgrounds.py)
    private static final Key FONT = Key.key("bingo", "gui");
    public static final char BG_CARD   = '\uF000';
    public static final char BG_PICKER = '\uF001';

    public static final TextColor ACCENT = TextColor.color(0x4FA3FF);
    public static final TextColor MUTED  = TextColor.color(0x9AA6B6);

    /** Título del cofre: con resource pack lleva el fondo dibujado detrás; sin él, solo el texto. */
    public static Component title(char background, String text) {
        if (!BingoConfig.isUseResourcePack()) return Component.text(text);
        return Component.text()
                .append(Component.text("\uF801" + background + "\uF802").font(FONT).color(NamedTextColor.WHITE))
                .append(Component.text(text, NamedTextColor.WHITE))
                .build();
    }

    public static ItemStack button(Material material, Component name, Component... lore) {
        return named(new ItemStack(material), name, List.of(lore));
    }

    /** Copia del ítem con nombre y lore propios (sin cursiva, que es lo que pone el juego por defecto). */
    public static ItemStack named(ItemStack stack, Component name, List<Component> lore) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack; // AIR y similares no tienen meta
        if (name != null) meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (Component c : lore) lines.add(c.decoration(TextDecoration.ITALIC, false));
        meta.lore(lines);
        stack.setItemMeta(meta);
        return stack;
    }

    public static Component hint(String text) {
        return Component.text(text, MUTED);
    }

    /** Sin resource pack no hay fondo: se rellenan los huecos con cristal para que se vea ordenado. */
    public static void fillEmpty(Inventory inv) {
        if (BingoConfig.isUseResourcePack()) return;
        ItemStack glass = named(new ItemStack(Material.GRAY_STAINED_GLASS_PANE), Component.empty(), List.of());
        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null) inv.setItem(i, glass);
        }
    }

    /** Los callbacks de los diálogos pueden llegar fuera del hilo principal. */
    public static void sync(Runnable task) {
        if (Bukkit.isPrimaryThread()) task.run();
        else Bukkit.getScheduler().runTask(BingoPatataPlugin.getInstance(), task);
    }

    /** Menú de cofre de 6 filas. Todos los clics se cancelan y se pasan a onClick. */
    public abstract static class Menu implements InventoryHolder {
        protected final Inventory inventory;

        protected Menu(char background, String title) {
            this.inventory = Bukkit.createInventory(this, 54, BingoGui.title(background, title));
        }

        protected abstract void render();

        public abstract void onClick(Player player, int slot, ClickType click);

        public void refresh() {
            inventory.clear();
            render();
            fillEmpty(inventory);
        }

        public void open(Player player) {
            refresh();
            player.openInventory(inventory);
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }
}
