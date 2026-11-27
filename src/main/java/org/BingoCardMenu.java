package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/** Tarjeta 5x5 en un cofre: clic en una casilla abre el catálogo para cambiar ese ítem. */
public class BingoCardMenu extends BingoGui.Menu {

    public static final int[] CARD_SLOTS = {
             2,  3,  4,  5,  6,
            11, 12, 13, 14, 15,
            20, 21, 22, 23, 24,
            29, 30, 31, 32, 33,
            38, 39, 40, 41, 42
    };
    private static final int SLOT_INFO = 0, SLOT_RANDOM = 8, SLOT_UNDO = 17, SLOT_GAME = 26, SLOT_VISIBILITY = 35, SLOT_CLOSE = 53;

    // Tarjeta anterior al último cambio (un solo nivel de deshacer, compartido entre administradores)
    private static List<BingoItem> previousCard = null;

    public BingoCardMenu() {
        super(BingoGui.BG_CARD, "Tarjeta de Bingo");
    }

    /** Cambia la tarjeta guardando la anterior para poder deshacer. */
    static void changeCard(List<BingoItem> newCard) {
        previousCard = new ArrayList<>(BingoCard.getActiveCard());
        BingoCard.setActiveCard(newCard);
        BingoScoreboard.refreshCardDisplay();
    }

    @Override
    protected void render() {
        List<BingoItem> card = BingoCard.getActiveCard();
        for (int i = 0; i < CARD_SLOTS.length && i < card.size(); i++) {
            BingoItem item = card.get(i);
            inventory.setItem(CARD_SLOTS[i], BingoGui.named(item.toItemStack(),
                    Component.text(BingoItemText.formatName(item), NamedTextColor.YELLOW),
                    List.of(BingoGui.hint("Casilla " + (i + 1) + " de 25"),
                            Component.text("Clic: cambiar por otro ítem", BingoGui.ACCENT))));
        }

        inventory.setItem(SLOT_INFO, BingoGui.button(Material.BOOK,
                Component.text("Cómo funciona", NamedTextColor.GOLD),
                BingoGui.hint("Pulsa una casilla para elegir otro ítem"),
                BingoGui.hint("del catálogo. Los cambios se guardan"),
                BingoGui.hint("al momento en card.yml.")));
        inventory.setItem(SLOT_RANDOM, BingoGui.button(Material.RECOVERY_COMPASS,
                Component.text("Tarjeta aleatoria", BingoGui.ACCENT),
                BingoGui.hint("25 ítems al azar de los activos")));
        inventory.setItem(SLOT_UNDO, BingoGui.button(previousCard != null ? Material.SPECTRAL_ARROW : Material.ARROW,
                Component.text("Deshacer último cambio", previousCard != null ? BingoGui.ACCENT : NamedTextColor.GRAY),
                BingoGui.hint(previousCard != null ? "Vuelve a la tarjeta anterior" : "No hay nada que deshacer")));
        inventory.setItem(SLOT_GAME, BingoGui.button(Material.CLOCK,
                Component.text("Opciones de partida", BingoGui.ACCENT),
                BingoGui.hint("Timer, modo, secuencia de inicio...")));
        inventory.setItem(SLOT_VISIBILITY, BingoGui.button(Material.ENDER_EYE,
                Component.text("Visibilidad", BingoGui.ACCENT),
                BingoGui.hint("Mostrar u ocultar la tarjeta")));
        inventory.setItem(SLOT_CLOSE, BingoGui.button(Material.BARRIER,
                Component.text("Cerrar", NamedTextColor.RED)));
    }

    @Override
    public void onClick(Player player, int slot, ClickType click) {
        int index = indexOf(slot);
        if (index >= 0 || slot == SLOT_RANDOM || slot == SLOT_UNDO) {
            if (BingoTimer.isRunning()) {
                player.sendMessage(Component.text("No se puede cambiar la tarjeta con una partida en curso", NamedTextColor.RED));
                return;
            }
        }
        if (index >= 0) {
            new BingoItemPicker(index).open(player);
            return;
        }
        switch (slot) {
            case SLOT_RANDOM -> {
                previousCard = new ArrayList<>(BingoCard.getActiveCard());
                BingoCard.generateRandomCard();
                BingoScoreboard.refreshCardDisplay();
                player.playSound(player.getLocation(), Sound.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1f, 1f);
                refresh();
            }
            case SLOT_UNDO -> {
                if (previousCard == null) return;
                List<BingoItem> undo = previousCard;
                changeCard(undo);
                previousCard = null;
                refresh();
            }
            case SLOT_GAME -> {
                player.closeInventory();
                BingoGameDialogs.openGame(player);
            }
            case SLOT_VISIBILITY -> {
                player.closeInventory();
                BingoGameDialogs.openVisibility(player);
            }
            case SLOT_CLOSE -> player.closeInventory();
            default -> {}
        }
    }

    private static int indexOf(int slot) {
        for (int i = 0; i < CARD_SLOTS.length; i++) if (CARD_SLOTS[i] == slot) return i;
        return -1;
    }
}
