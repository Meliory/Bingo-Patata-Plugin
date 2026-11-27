package org;

import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Catálogo de ítems para sustituir una casilla de la tarjeta, sin necesidad de tenerlos en el inventario. */
public class BingoItemPicker extends BingoGui.Menu {

    private static final int PER_PAGE = 45;
    private static final int SLOT_PREV = 45, SLOT_SEARCH = 47, SLOT_FILTER = 48, SLOT_INFO = 49,
            SLOT_CLEAR = 50, SLOT_BACK = 51, SLOT_NEXT = 53;

    private final int cardIndex;
    private String query = "";
    private boolean showAll = false;
    private int page = 0;
    private List<BingoItem> results = List.of();

    public BingoItemPicker(int cardIndex) {
        super(BingoGui.BG_PICKER, "Elige el ítem " + (cardIndex + 1) + "/25");
        this.cardIndex = cardIndex;
    }

    private List<BingoItem> filter() {
        List<BingoItem> source = new ArrayList<>(BingoItemsConfig.getEnabledItems());
        if (showAll) source.addAll(BingoItemsConfig.getDisabledItems());
        return search(source, query);
    }

    /** Ítems cuyo nombre o clave contiene el texto (sin distinguir mayúsculas). */
    static List<BingoItem> search(List<BingoItem> source, String query) {
        String q = query.toLowerCase(Locale.ROOT);
        List<BingoItem> out = new ArrayList<>();
        for (BingoItem item : source) {
            if (item.getMaterial().isAir()) continue; // items.yml lista AIR entre los desactivados: no se puede mostrar
            if (q.isEmpty() || BingoItemText.formatName(item).toLowerCase(Locale.ROOT).contains(q)
                    || item.toKey().toLowerCase(Locale.ROOT).replace('_', ' ').contains(q)) out.add(item);
        }
        return out;
    }

    private int pages() {
        return Math.max(1, (results.size() + PER_PAGE - 1) / PER_PAGE);
    }

    @Override
    protected void render() {
        results = filter();
        page = Math.min(page, pages() - 1);
        List<BingoItem> card = BingoCard.getActiveCard();
        List<BingoItem> disabled = BingoItemsConfig.getDisabledItems();

        int from = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && from + i < results.size(); i++) {
            BingoItem item = results.get(from + i);
            List<Component> lore = new ArrayList<>();
            if (card.contains(item)) lore.add(Component.text("Ya está en la tarjeta", NamedTextColor.RED));
            else lore.add(Component.text("Clic: poner en la casilla " + (cardIndex + 1), BingoGui.ACCENT));
            if (disabled.contains(item)) lore.add(BingoGui.hint("Desactivado en items.yml"));
            inventory.setItem(i, BingoGui.named(item.toItemStack(),
                    Component.text(BingoItemText.formatName(item), NamedTextColor.YELLOW), lore));
        }

        if (page > 0) inventory.setItem(SLOT_PREV, BingoGui.button(Material.ARROW,
                Component.text("« Página anterior", BingoGui.ACCENT)));
        if (page < pages() - 1) inventory.setItem(SLOT_NEXT, BingoGui.button(Material.ARROW,
                Component.text("Página siguiente »", BingoGui.ACCENT)));
        inventory.setItem(SLOT_SEARCH, BingoGui.button(Material.OAK_SIGN,
                Component.text("Buscar", BingoGui.ACCENT),
                BingoGui.hint(query.isEmpty() ? "Filtra por nombre" : "Búsqueda: \"" + query + "\"")));
        inventory.setItem(SLOT_FILTER, BingoGui.button(showAll ? Material.CHEST : Material.HOPPER,
                Component.text(showAll ? "Mostrando: todos" : "Mostrando: solo activos", BingoGui.ACCENT),
                BingoGui.hint("Clic: cambiar")));
        BingoItem current = card.get(cardIndex);
        inventory.setItem(SLOT_INFO, BingoGui.named(current.toItemStack(),
                Component.text("Sustituyendo: " + BingoItemText.formatName(current), NamedTextColor.GOLD),
                List.of(BingoGui.hint("Página " + (page + 1) + "/" + pages() + " · " + results.size() + " ítems"))));
        if (!query.isEmpty()) inventory.setItem(SLOT_CLEAR, BingoGui.button(Material.WATER_BUCKET,
                Component.text("Quitar búsqueda", BingoGui.ACCENT)));
        inventory.setItem(SLOT_BACK, BingoGui.button(Material.BARRIER,
                Component.text("Volver a la tarjeta", NamedTextColor.RED)));
    }

    @Override
    public void onClick(Player player, int slot, ClickType click) {
        if (slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx >= results.size()) return;
            pick(player, results.get(idx));
            return;
        }
        switch (slot) {
            case SLOT_PREV -> { if (page > 0) { page--; refresh(); } }
            case SLOT_NEXT -> { if (page < pages() - 1) { page++; refresh(); } }
            case SLOT_FILTER -> { showAll = !showAll; page = 0; refresh(); }
            case SLOT_CLEAR -> { query = ""; page = 0; refresh(); }
            case SLOT_SEARCH -> openSearch(player);
            case SLOT_BACK -> new BingoCardMenu().open(player);
            default -> {}
        }
    }

    private void pick(Player player, BingoItem item) {
        if (BingoTimer.isRunning()) {
            player.sendMessage(Component.text("No se puede cambiar la tarjeta con una partida en curso", NamedTextColor.RED));
            return;
        }
        List<BingoItem> card = new ArrayList<>(BingoCard.getActiveCard());
        if (card.contains(item)) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f);
            return;
        }
        card.set(cardIndex, item);
        BingoCardMenu.changeCard(card);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1.2f);
        new BingoCardMenu().open(player);
    }

    private void openSearch(Player player) {
        askSearch(player, "Tarjeta", query, text -> { query = text; page = 0; open(player); }, () -> open(player));
    }

    /** Diálogo de búsqueda compartido por los catálogos. */
    static void askSearch(Player player, String section, String current, java.util.function.Consumer<String> onSearch, Runnable onBack) {
        player.closeInventory();
        DialogBase base = DialogBase.builder(BingoDialogs.title(section, "Buscar ítem"))
                .inputs(List.of(DialogInput.text("query", Component.text("Nombre en inglés (p. ej. \"oak\" o \"diamond\")"))
                        .initial(current).maxLength(40).width(BingoDialogs.TEXT_WIDTH).build()))
                .build();
        BingoDialogs.confirm(player, base,
                BingoDialogs.button(BingoDialogs.ok("Buscar"), null, view -> {
                    String text = view.getText("query");
                    onSearch.accept(text == null ? "" : text.trim());
                }),
                BingoDialogs.button(BingoDialogs.back(), null, onBack));
    }
}
