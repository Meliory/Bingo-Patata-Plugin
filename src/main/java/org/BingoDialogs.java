package org;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Piezas comunes de los diálogos del editor. El fondo de los botones es el de Minecraft y no se puede cambiar
 * desde el servidor, así que el color va en el texto: verde = guardar, rojo = cerrar/borrar, azul = navegar.
 */
public final class BingoDialogs {

    private BingoDialogs() {}

    /** Ancho único de todos los botones, en dos columnas. */
    public static final int WIDTH = 150;
    public static final int COLUMNS = 2;
    public static final int TEXT_WIDTH = 310;

    public static final TextColor OK     = TextColor.color(0x3FBF6F);
    public static final TextColor DANGER = TextColor.color(0xE5534B);
    public static final TextColor NAV    = TextColor.color(0x4FA3FF);
    public static final TextColor WARN   = TextColor.color(0xF2C14E);

    public static Component ok(String text)     { return Component.text("✔ " + text, OK); }
    public static Component danger(String text) { return Component.text("✖ " + text, DANGER); }
    public static Component nav(String text)    { return Component.text(text, NAV); }
    public static Component back()              { return Component.text("↩ Volver", NAV); }

    public static ActionButton button(Component label, String tooltip, Consumer<DialogResponseView> onClick) {
        return button(label, tooltip, WIDTH, onClick);
    }

    /** Botón de ancho propio (p. ej. las flechas de la secuencia de inicio). */
    public static ActionButton button(Component label, String tooltip, int width, Consumer<DialogResponseView> onClick) {
        return ActionButton.create(label, tooltip == null ? null : Component.text(tooltip), width,
                DialogAction.customClick((view, audience) -> BingoGui.sync(() -> onClick.accept(view)),
                        ClickCallback.Options.builder().uses(1).build()));
    }

    public static ActionButton button(Component label, String tooltip, Runnable onClick) {
        return button(label, tooltip, view -> onClick.run());
    }

    /** Botón que solo cierra el diálogo. */
    public static ActionButton close() {
        return ActionButton.builder(danger("Cerrar")).width(WIDTH).build();
    }

    /** Título de sección: "Opciones › Tiempo y modo". */
    public static Component title(String section, String page) {
        Component t = Component.text(section, NamedTextColor.GOLD);
        return page == null ? t : t.append(Component.text(" › ", NamedTextColor.DARK_GRAY))
                .append(Component.text(page, NamedTextColor.YELLOW));
    }

    public static DialogBody text(Component text) {
        return DialogBody.plainMessage(text, TEXT_WIDTH);
    }

    public static DialogBody hint(String text) {
        return text(Component.text(text, NamedTextColor.GRAY));
    }

    /** Diálogo con botones en la cuadrícula estándar y un botón de salida abajo. */
    public static void show(Player player, DialogBase base, List<ActionButton> buttons, ActionButton exit) {
        show(player, base, buttons, exit, COLUMNS);
    }

    public static void show(Player player, DialogBase base, List<ActionButton> buttons, ActionButton exit, int columns) {
        List<ActionButton> list = new ArrayList<>(buttons);
        if (list.isEmpty()) list.add(ActionButton.builder(Component.empty()).width(WIDTH).build());
        player.showDialog(Dialog.create(b -> b.empty().base(base).type(
                DialogType.multiAction(list).columns(columns).exitAction(exit).build())));
    }

    /** Diálogo de sí/no. */
    public static void confirm(Player player, DialogBase base, ActionButton yes, ActionButton no) {
        player.showDialog(Dialog.create(b -> b.empty().base(base).type(DialogType.confirmation(yes, no))));
    }
}
