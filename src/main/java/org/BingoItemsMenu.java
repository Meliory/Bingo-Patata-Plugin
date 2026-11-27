package org;

import io.papermc.paper.registry.data.dialog.DialogBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/** Ítems permitidos y prohibidos (items.yml): clic en un ítem lo cambia de lista. */
public class BingoItemsMenu extends BingoGui.Menu {

    private enum Filter {
        ALL("todos"), ALLOWED("permitidos"), BANNED("prohibidos");
        final String label;
        Filter(String label) { this.label = label; }
        Filter next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static final int PER_PAGE = 45;
    private static final int SLOT_PREV = 45, SLOT_SEARCH = 47, SLOT_FILTER = 48, SLOT_BULK = 49,
            SLOT_CLEAR = 50, SLOT_BACK = 51, SLOT_NEXT = 53;

    private String query = "";
    private Filter filter = Filter.ALL;
    private int page = 0;
    private List<BingoItem> results = List.of();

    public BingoItemsMenu() {
        super(BingoGui.BG_PICKER, "Ítems permitidos y prohibidos");
    }

    private List<BingoItem> filtered() {
        List<BingoItem> source = new ArrayList<>();
        if (filter != Filter.BANNED) source.addAll(BingoItemsConfig.getEnabledItems());
        if (filter != Filter.ALLOWED) source.addAll(BingoItemsConfig.getDisabledItems());
        if (filter == Filter.ALL) source.sort(java.util.Comparator.comparing(BingoItem::toKey));
        return BingoItemPicker.search(source, query);
    }

    private int pages() {
        return Math.max(1, (results.size() + PER_PAGE - 1) / PER_PAGE);
    }

    @Override
    protected void render() {
        results = filtered();
        page = Math.min(page, pages() - 1);
        List<BingoItem> banned = BingoItemsConfig.getDisabledItems();
        List<BingoItem> card = BingoCard.getActiveCard();

        int from = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && from + i < results.size(); i++) {
            BingoItem item = results.get(from + i);
            boolean isBanned = banned.contains(item);
            List<Component> lore = new ArrayList<>();
            lore.add(isBanned ? Component.text("✖ Prohibido: no sale en tarjetas aleatorias", BingoDialogs.DANGER)
                    : Component.text("✔ Permitido", BingoDialogs.OK));
            if (isBanned && card.contains(item)) lore.add(Component.text("⚠ Está en la tarjeta actual", BingoDialogs.WARN));
            lore.add(BingoGui.hint(isBanned ? "Clic: permitir" : "Clic: prohibir"));
            inventory.setItem(i, BingoGui.named(item.toItemStack(),
                    Component.text(BingoItemText.formatName(item), isBanned ? NamedTextColor.RED : NamedTextColor.GREEN), lore));
        }

        if (page > 0) inventory.setItem(SLOT_PREV, BingoGui.button(Material.ARROW, Component.text("« Página anterior", BingoGui.ACCENT)));
        if (page < pages() - 1) inventory.setItem(SLOT_NEXT, BingoGui.button(Material.ARROW, Component.text("Página siguiente »", BingoGui.ACCENT)));
        inventory.setItem(SLOT_SEARCH, BingoGui.button(Material.OAK_SIGN, Component.text("Buscar", BingoGui.ACCENT),
                BingoGui.hint(query.isEmpty() ? "Filtra por nombre" : "Búsqueda: \"" + query + "\"")));
        inventory.setItem(SLOT_FILTER, BingoGui.button(filter == Filter.BANNED ? Material.BARRIER : filter == Filter.ALLOWED ? Material.LIME_DYE : Material.HOPPER,
                Component.text("Mostrando: " + filter.label, BingoGui.ACCENT), BingoGui.hint("Clic: cambiar")));
        inventory.setItem(SLOT_BULK, BingoGui.button(Material.COMPARATOR, Component.text("Aplicar a todos los mostrados", NamedTextColor.GOLD),
                BingoGui.hint(results.size() + " ítems · página " + (page + 1) + "/" + pages()),
                BingoGui.hint("Permitidos: " + BingoItemsConfig.getEnabledItems().size()
                        + " · Prohibidos: " + BingoItemsConfig.getDisabledItems().size())));
        if (!query.isEmpty()) inventory.setItem(SLOT_CLEAR, BingoGui.button(Material.WATER_BUCKET, Component.text("Quitar búsqueda", BingoGui.ACCENT)));
        inventory.setItem(SLOT_BACK, BingoGui.button(Material.BARRIER, Component.text("Volver al editor", NamedTextColor.RED)));
    }

    @Override
    public void onClick(Player player, int slot, ClickType click) {
        if (slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx >= results.size()) return;
            BingoItem item = results.get(idx);
            boolean allow = BingoItemsConfig.getDisabledItems().contains(item);
            BingoItemsConfig.setEnabled(List.of(item), allow);
            player.playSound(player.getLocation(), allow ? Sound.BLOCK_NOTE_BLOCK_CHIME : Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1.2f);
            refresh();
            return;
        }
        switch (slot) {
            case SLOT_PREV -> { if (page > 0) { page--; refresh(); } }
            case SLOT_NEXT -> { if (page < pages() - 1) { page++; refresh(); } }
            case SLOT_FILTER -> { filter = filter.next(); page = 0; refresh(); }
            case SLOT_CLEAR -> { query = ""; page = 0; refresh(); }
            case SLOT_SEARCH -> BingoItemPicker.askSearch(player, "Ítems", query,
                    text -> { query = text; page = 0; open(player); }, () -> open(player));
            case SLOT_BULK -> openBulk(player);
            case SLOT_BACK -> { player.closeInventory(); BingoGameDialogs.openMain(player); }
            default -> {}
        }
    }

    /** Permitir o prohibir de golpe todo lo que muestra el filtro y la búsqueda actuales. */
    private void openBulk(Player player) {
        List<BingoItem> targets = new ArrayList<>(results);
        player.closeInventory();
        DialogBase base = DialogBase.builder(BingoDialogs.title("Ítems", "Aplicar a todos"))
                .body(List.of(BingoDialogs.text(Component.text(targets.size() + " ítems", NamedTextColor.WHITE)
                        .append(Component.text(query.isEmpty() ? " (filtro: " + filter.label + ")"
                                : " (búsqueda \"" + query + "\", filtro: " + filter.label + ")", NamedTextColor.GRAY)))))
                .build();
        BingoDialogs.show(player, base, List.of(
                BingoDialogs.button(BingoDialogs.ok("Permitir todos"), null, () -> { BingoItemsConfig.setEnabled(targets, true); open(player); }),
                BingoDialogs.button(BingoDialogs.danger("Prohibir todos"), null, () -> { BingoItemsConfig.setEnabled(targets, false); open(player); })),
                BingoDialogs.button(BingoDialogs.back(), null, () -> open(player)));
    }
}
