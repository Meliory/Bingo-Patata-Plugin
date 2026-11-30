package org;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.function.Consumer;

import static org.BingoDialogs.*;

/** Diálogos del editor: panel principal, opciones de partida (por secciones) y secuencia de inicio. */
public final class BingoGameDialogs {

    private BingoGameDialogs() {}

    private static final int MAX_STEPS = 10;
    // Secuencia en edición por cada administrador; se guarda al pulsar "Guardar"
    private static final Map<UUID, List<String>> drafts = new HashMap<>();

    private static DialogInput toggle(String key, String label, boolean value) {
        return DialogInput.bool(key, Component.text(label)).initial(value).build();
    }

    private static Component yesNo(boolean v) {
        return v ? Component.text("sí", OK) : Component.text("no", DANGER);
    }

    // ── Panel principal (/bingo menu) ────────────────────────────────────────

    public static void openMain(Player player) {
        List<String> steps = BingoStartSequence.load();
        StringBuilder seq = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) seq.append(i == 0 ? "" : " → ").append(BingoStartSequence.describe(steps.get(i)));

        DialogBase base = DialogBase.builder(title("Bingo Patata", "Editor"))
                .body(List.of(
                        text(Component.text("Partida: ", NamedTextColor.GRAY).append(BingoTimer.isRunning()
                                ? Component.text("en curso", OK) : Component.text("parada", WARN))
                                .append(Component.text("   Equipos: ", NamedTextColor.GRAY))
                                .append(Component.text(TeamManager.getAllTeams().size(), NamedTextColor.WHITE))),
                        text(Component.text("Inicio: ", NamedTextColor.GRAY).append(Component.text(seq.toString(), NamedTextColor.WHITE)))))
                .build();
        List<ActionButton> buttons = new ArrayList<>();
        if (BingoGameSave.exists() && !BingoTimer.isRunning() && !BingoStartSequence.isRunning()) {
            buttons.add(button(ok("Retomar partida"), "La que estaba en marcha cuando se cerró el servidor", () -> {
                String error = BingoGameSave.restore();
                if (error != null) player.sendMessage(Component.text("✖ " + error, NamedTextColor.RED));
                else org.bukkit.Bukkit.broadcast(Component.text("▶ Partida retomada", NamedTextColor.GREEN));
            }));
        }
        buttons.addAll(List.of(
                button(nav("Tarjeta"), "Ver y cambiar los 25 ítems", () -> new BingoCardMenu().open(player)),
                button(nav("Equipos"), "Crear, editar y repartir equipos", () -> BingoTeamDialogs.openList(player)),
                button(nav("Visibilidad"), "Mostrar u ocultar la tarjeta", () -> openVisibility(player)),
                button(nav("Ítems prohibidos"), "Qué ítems pueden salir en la tarjeta", () -> new BingoItemsMenu().open(player)),
                button(nav("Opciones de partida"), "Timer, modo, mundo, mensajes...", () -> openGame(player)),
                button(nav("Secuencia de inicio"), "Orden de reveal y cuentas atrás", () -> openSequence(player))));
        show(player, base, buttons, close());
    }

    // ── Opciones de partida ──────────────────────────────────────────────────

    public static void openGame(Player player) {
        DialogBase base = DialogBase.builder(title("Opciones de partida", null))
                .body(List.of(
                        text(Component.text("Timer: ", NamedTextColor.GRAY)
                                .append(Component.text(BingoConfig.getTimerDuration() / 60 + " min", NamedTextColor.WHITE))
                                .append(Component.text("   Speedrun: ", NamedTextColor.GRAY)).append(yesNo(BingoConfig.isSpeedrunMode()))
                                .append(Component.text("   Mundo compartido: ", NamedTextColor.GRAY)).append(yesNo(BingoConfig.isShareWorld()))),
                        hint("Elige una sección. Cada una se guarda por separado en config.yml.")))
                .build();
        show(player, base, List.of(
                button(nav("Tiempo y modo"), "Duración y speedrun", () -> openTime(player)),
                button(nav("Final y avisos"), "Cuándo termina y qué se anuncia", () -> openEnd(player)),
                button(nav("Mundo y reglas"), "Mundo compartido y gamerules", () -> openWorld(player)),
                button(nav("Mundos"), "Nombres de los mundos y descarga", () -> openWorlds(player)),
                button(nav("Visual"), "Iconos de la tarjeta", () -> openVisual(player)),
                button(nav("Mensajes"), "Textos del chat, títulos y sidebar", () -> openMessages(player)),
                button(back(), null, () -> openMain(player))),
                close());
    }

    /** Página de una sección: título, explicación, entradas y Guardar / Volver. */
    private static void section(Player player, String page, String help, List<DialogInput> inputs) {
        DialogBase base = DialogBase.builder(title("Opciones", page))
                .body(List.of(hint(help)))
                .inputs(inputs)
                .build();
        show(player, base, List.of(
                button(ok("Guardar"), null, view -> {
                    saveGame(view);
                    player.sendMessage(Component.text("✔ Opciones guardadas: " + page, NamedTextColor.GREEN));
                    openGame(player);
                }),
                button(back(), "Sin guardar", () -> openGame(player))),
                close());
    }

    private static void openTime(Player player) {
        String goal = BingoConfig.getSpeedrunGoal();
        int minutes = Math.max(5, Math.min(600, Math.round(BingoConfig.getTimerDuration() / 300f) * 5));
        section(player, "Tiempo y modo", "En modo speedrun el tiempo sube y la partida acaba al cumplir el objetivo.", List.of(
                DialogInput.numberRange("timer", Component.text("Duración"), 5f, 600f)
                        .step(5f).initial((float) minutes).labelFormat("%s: %s min").width(TEXT_WIDTH).build(),
                toggle("speedrun", "Modo speedrun (el tiempo sube)", BingoConfig.isSpeedrunMode()),
                DialogInput.singleOption("speedrun_goal", Component.text("Objetivo del speedrun"), List.of(
                                SingleOptionDialogInput.OptionEntry.create("bingo", Component.text("Tarjeta completa"), !"line".equals(goal)),
                                SingleOptionDialogInput.OptionEntry.create("line", Component.text("Una línea"), "line".equals(goal))))
                        .width(TEXT_WIDTH).build()));
    }

    private static void openEnd(Player player) {
        section(player, "Final y avisos", "Qué pasa cuando un equipo completa la tarjeta y quién se entera de cada ítem.", List.of(
                toggle("end_on_bingo", "Terminar al completar la tarjeta", BingoConfig.isEndGameOnBingoComplete()),
                toggle("broadcast", "Anunciar los ítems a todos los jugadores", BingoConfig.isBroadcastItemAnnouncements())));
    }

    private static void openWorld(Player player) {
        section(player, "Mundo y reglas", "El mundo compartido se aplica en la próxima partida.", List.of(
                toggle("share_world", "Mundo compartido entre equipos", BingoConfig.isShareWorld()),
                toggle("gr_advancements", "Mensajes de logros", BingoConfig.isShowAdvancementMessages()),
                toggle("gr_mobs", "Aparecen mobs", BingoConfig.isSpawnMobs()),
                toggle("gr_time", "Ciclo de día y noche", BingoConfig.isAdvanceTime()),
                toggle("gr_griefing", "Los mobs rompen bloques", BingoConfig.isMobGriefing()),
                DialogInput.numberRange("fire_radius", Component.text("Radio de propagación del fuego"), 0f, 256f)
                        .step(8f).initial((float) Math.max(0, Math.min(256, Math.round(BingoConfig.getFireSpreadRadius() / 8f) * 8)))
                        .labelFormat("%s: %s bloques").width(TEXT_WIDTH).build()));
    }

    private static void openWorlds(Player player) {
        int unloadMin = (int) Math.max(1, Math.min(60, BingoConfig.getWorldUnloadDelay() / 60000));
        section(player, "Mundos", "Mundos que se usan con el mundo compartido, y cuánto esperar antes de descargar "
                + "los mundos de equipo sin jugadores.", List.of(
                DialogInput.text("world_overworld", Component.text("Overworld")).initial(BingoConfig.getVanillaOverworld()).maxLength(64).width(TEXT_WIDTH).build(),
                DialogInput.text("world_nether", Component.text("Nether")).initial(BingoConfig.getVanillaNether()).maxLength(64).width(TEXT_WIDTH).build(),
                DialogInput.text("world_end", Component.text("End")).initial(BingoConfig.getVanillaEnd()).maxLength(64).width(TEXT_WIDTH).build(),
                DialogInput.numberRange("unload_delay", Component.text("Descargar mundos inactivos tras"), 1f, 60f)
                        .step(1f).initial((float) unloadMin).labelFormat("%s: %s min").width(TEXT_WIDTH).build()));
    }

    private static void openVisual(Player player) {
        section(player, "Visual", "Con resource pack, iconos 3D de 16 px; sin él, sprites vanilla de 8 px.", List.of(
                toggle("use_rp", "Iconos 3D del resource pack", BingoConfig.isUseResourcePack()),
                toggle("preview", "Ver los ítems en el sidebar antes de empezar", BingoConfig.isShowItemsBeforeStart())));
    }

    /** Guarda en config.yml solo las entradas que traiga el diálogo (cada sección trae las suyas). */
    private static void saveGame(DialogResponseView view) {
        BingoPatataPlugin plugin = BingoPatataPlugin.getInstance();
        FileConfiguration c = plugin.getConfig();
        Float timer = view.getFloat("timer");
        if (timer != null) c.set("timer_duration", Math.round(timer) * 60);
        String goal = view.getText("speedrun_goal");
        if (goal != null) c.set("speedrun_goal", goal);
        setBool(c, "speedrun_mode", view.getBoolean("speedrun"));
        setBool(c, "end_game_on_bingo_complete", view.getBoolean("end_on_bingo"));
        setBool(c, "broadcast_item_announcements", view.getBoolean("broadcast"));
        setBool(c, "share_world", view.getBoolean("share_world"));
        setBool(c, "use_resource_pack", view.getBoolean("use_rp"));
        setBool(c, "show_items_before_start", view.getBoolean("preview"));
        setBool(c, "gamerules.show_advancement_messages", view.getBoolean("gr_advancements"));
        setBool(c, "gamerules.spawn_mobs", view.getBoolean("gr_mobs"));
        setBool(c, "gamerules.advance_time", view.getBoolean("gr_time"));
        setBool(c, "gamerules.mob_griefing", view.getBoolean("gr_griefing"));
        Float fire = view.getFloat("fire_radius");
        if (fire != null) c.set("gamerules.fire_spread_radius", Math.round(fire));
        Float unload = view.getFloat("unload_delay");
        if (unload != null) c.set("world_unload_delay", Math.round(unload) * 60000L);
        setText(c, "vanilla_worlds.overworld", view.getText("world_overworld"));
        setText(c, "vanilla_worlds.nether", view.getText("world_nether"));
        setText(c, "vanilla_worlds.end", view.getText("world_end"));
        plugin.saveConfig();
        BingoConfig.loadConfig(c);
        BingoScoreboard.refreshCardDisplay();
    }

    private static void setBool(FileConfiguration c, String path, Boolean value) {
        if (value != null) c.set(path, value);
    }

    private static void setText(FileConfiguration c, String path, String value) {
        if (value != null && !value.isBlank()) c.set(path, value.trim());
    }

    // ── Mensajes (config.yml → messages) ─────────────────────────────────────

    private static final String GENERAL = "general";

    /** Grupos: los textos sueltos de "messages" van en "general"; cada subsección es un grupo. */
    private static void openMessages(Player player) {
        ConfigurationSection root = BingoPatataPlugin.getInstance().getConfig().getConfigurationSection("messages");
        List<ActionButton> buttons = new ArrayList<>();
        if (root != null) {
            if (root.getKeys(false).stream().anyMatch(root::isString)) {
                buttons.add(button(nav(GENERAL), null, () -> openMessageGroup(player, GENERAL)));
            }
            for (String key : root.getKeys(false)) {
                if (root.isConfigurationSection(key)) buttons.add(button(nav(key), null, () -> openMessageGroup(player, key)));
            }
        }
        buttons.add(button(back(), null, () -> openGame(player)));
        DialogBase base = DialogBase.builder(title("Opciones", "Mensajes"))
                .body(List.of(hint("Textos en formato MiniMessage (<red>, <bold>, <gradient:a:b>...). "
                        + "Los {placeholders} se sustituyen solos: no los borres.")))
                .build();
        show(player, base, buttons, close());
    }

    private static void openMessageGroup(Player player, String group) {
        FileConfiguration c = BingoPatataPlugin.getInstance().getConfig();
        ConfigurationSection section = group.equals(GENERAL) ? c.getConfigurationSection("messages")
                : c.getConfigurationSection("messages." + group);
        if (section == null) { openMessages(player); return; }

        // Las claves de las entradas no admiten puntos: se usan índices y se guarda la ruta aparte
        List<String> paths = new ArrayList<>();
        List<DialogInput> inputs = new ArrayList<>();
        for (String key : section.getKeys(!group.equals(GENERAL))) {
            if (!section.isString(key)) continue;
            String value = section.getString(key, "");
            inputs.add(DialogInput.text("m" + paths.size(), Component.text(key, NamedTextColor.YELLOW))
                    .initial(value).maxLength(Math.max(256, value.length() + 64)).width(TEXT_WIDTH).build());
            paths.add(section.getCurrentPath() + "." + key);
        }
        DialogBase base = DialogBase.builder(title("Mensajes", group))
                .body(List.of(hint("Formato MiniMessage. Los {placeholders} se sustituyen solos.")))
                .inputs(inputs)
                .build();
        show(player, base, List.of(
                button(ok("Guardar"), null, view -> {
                    for (int i = 0; i < paths.size(); i++) setText(c, paths.get(i), view.getText("m" + i));
                    BingoPatataPlugin.getInstance().saveConfig();
                    MessageManager.loadMessages();
                    BingoScoreboard.reloadAllScoreboards();
                    player.sendMessage(Component.text("✔ Mensajes guardados: " + group, NamedTextColor.GREEN));
                    openMessages(player);
                }),
                button(back(), "Sin guardar", () -> openMessages(player))),
                close());
    }

    // ── Visibilidad de la tarjeta ────────────────────────────────────────────

    private static List<Player> teamPlayers() {
        List<Player> out = new ArrayList<>();
        for (Team team : TeamManager.getAllTeams()) {
            for (UUID uuid : team.getPlayers()) {
                Player p = org.bukkit.Bukkit.getPlayer(uuid);
                if (p != null && p.isOnline()) out.add(p);
            }
        }
        return out;
    }

    public static void openVisibility(Player player) {
        DialogBase base = DialogBase.builder(title("Tarjeta", "Visibilidad"))
                .body(List.of(text(Component.text("Jugadores con equipo conectados: ", NamedTextColor.GRAY)
                                .append(Component.text(teamPlayers().size(), NamedTextColor.WHITE))),
                        text(Component.text("Ítems antes de empezar: ", NamedTextColor.GRAY)
                                .append(BingoConfig.isShowItemsBeforeStart() ? Component.text("visibles", OK) : Component.text("ocultos", DANGER))),
                        hint("El sidebar solo se muestra a quien tiene equipo. Durante la partida los ítems siempre se ven.")))
                .build();
        boolean preview = BingoConfig.isShowItemsBeforeStart();
        show(player, base, List.of(
                button(preview ? Component.text("Ocultar ítems hasta empezar", WARN) : Component.text("Ver ítems antes de empezar", WARN),
                        "Qué se ve en el sidebar sin partida", () -> {
                    BingoPatataPlugin plugin = BingoPatataPlugin.getInstance();
                    plugin.getConfig().set("show_items_before_start", !preview);
                    plugin.saveConfig();
                    BingoConfig.loadConfig(plugin.getConfig());
                    BingoScoreboard.updateAllTeamScoreboards();
                    openVisibility(player);
                }),
                button(ok("Mostrar a todos"), "Sidebar de cada equipo", () -> { BingoScoreboard.showAllTeamCards(); openVisibility(player); }),
                button(danger("Ocultar a todos"), null, () -> { BingoScoreboard.hideAllTeamCards(); openVisibility(player); }),
                button(nav("Mostrármela"), "Solo a ti", () -> { BingoScoreboard.showBingoCard(player); openVisibility(player); }),
                button(nav("Ocultármela"), "Solo a ti", () -> { BingoScoreboard.hideBingoCard(player); openVisibility(player); }),
                button(nav("Enviar al chat de todos"), "Cada uno ve lo que lleva su equipo", () -> {
                    List<BingoItem> card = BingoCard.getActiveCard();
                    for (Player p : teamPlayers()) BingoCardReveal.showCardInChat(p, card);
                    openVisibility(player);
                }),
                button(back(), null, () -> openMain(player))),
                close());
    }


    // ── Secuencia de inicio ──────────────────────────────────────────────────

    public static void openSequence(Player player) {
        drafts.put(player.getUniqueId(), BingoStartSequence.load());
        showSequence(player);
    }

    private static final int STEP_WIDTH = 200, ICON_WIDTH = 20;

    /** Lista de pasos: [paso][▲][▼][✖] por fila; clic en el paso abre su página. */
    private static void showSequence(Player player) {
        List<String> steps = drafts.computeIfAbsent(player.getUniqueId(), k -> BingoStartSequence.load());
        List<ActionButton> buttons = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            final int idx = i;
            buttons.add(button(Component.text((i + 1) + ". " + BingoStartSequence.describe(steps.get(i))),
                    "Clic: personalizar", STEP_WIDTH, view -> editStep(player, idx)));
            buttons.add(button(nav("▲"), "Subir", ICON_WIDTH, view -> { move(steps, idx, -1); showSequence(player); }));
            buttons.add(button(nav("▼"), "Bajar", ICON_WIDTH, view -> { move(steps, idx, 1); showSequence(player); }));
            buttons.add(button(Component.text("✖", DANGER), "Quitar", ICON_WIDTH, view -> { steps.remove(idx); showSequence(player); }));
        }
        // Fila de añadir: el botón grande abre el selector; los pequeños son atajos.
        // (Las columnas miden lo que su botón más ancho, por eso aquí solo caben iconos.)
        boolean full = steps.size() >= MAX_STEPS;
        Consumer<String> quick = step -> { if (!full) steps.add(step); showSequence(player); };
        buttons.add(button(nav("+ Añadir paso"), full ? "Máximo " + MAX_STEPS + " pasos" : null, STEP_WIDTH,
                view -> { if (!full) addStep(player); else showSequence(player); }));
        buttons.add(button(nav("⏱"), "Añadir cuenta atrás", ICON_WIDTH, view -> quick.accept("countdown:3")));
        buttons.add(button(nav("✦"), "Añadir reveal de ítems", ICON_WIDTH, view -> quick.accept("reveal:normal")));
        buttons.add(button(nav("✉"), "Añadir tarjeta en el chat", ICON_WIDTH, view -> quick.accept("card_chat")));
        buttons.add(button(Component.text("↺ Por defecto", WARN), "Cuenta atrás de 3 s y reveal normal", STEP_WIDTH, view -> {
            steps.clear();
            steps.addAll(BingoStartSequence.DEFAULT);
            showSequence(player);
        }));

        DialogBase base = DialogBase.builder(title("Secuencia de inicio", null))
                .body(List.of(hint("Lo que pasa tras /bingo start, en orden. Al terminar empieza el timer con un \"¡YA!\". "
                        + "Esc: salir sin guardar.")))
                .build();
        ActionButton save = button(ok("Guardar"), null, STEP_WIDTH, view -> {
            BingoStartSequence.save(steps);
            drafts.remove(player.getUniqueId());
            player.sendMessage(Component.text("✔ Secuencia de inicio guardada", NamedTextColor.GREEN));
            openMain(player);
        });
        show(player, base, buttons, save, 4);
    }

    private static void addStep(Player player) {
        List<String> steps = drafts.get(player.getUniqueId());
        Consumer<String> add = step -> { steps.add(step); showSequence(player); };
        show(player, DialogBase.builder(title("Secuencia de inicio", "Añadir paso")).build(), List.of(
                button(Component.text("Cuenta atrás"), "Números en pantalla", () -> add.accept("countdown:3")),
                button(Component.text("Reveal de ítems"), "Animación que destapa la tarjeta", () -> add.accept("reveal:normal")),
                button(Component.text("Tarjeta en el chat"), "Envía la tarjeta por el chat", () -> add.accept("card_chat")),
                button(Component.text("Espera"), "Pausa sin nada en pantalla", () -> add.accept("wait:5"))),
                button(back(), null, () -> showSequence(player)));
    }

    /** Un paso: su valor (si tiene) y los botones para aplicarlo, moverlo o quitarlo. */
    private static void editStep(Player player, int idx) {
        List<String> steps = drafts.get(player.getUniqueId());
        String step = steps.get(idx);
        String type = BingoStartSequence.type(step);
        List<DialogInput> inputs = switch (type) {
            case "countdown" -> List.of(DialogInput.numberRange("value", Component.text("Segundos"), 1f, 30f)
                    .step(1f).initial((float) Math.min(30, BingoStartSequence.seconds(step, 3))).width(TEXT_WIDTH).build());
            case "wait" -> List.of(DialogInput.numberRange("value", Component.text("Segundos"), 1f, 60f)
                    .step(1f).initial((float) Math.min(60, BingoStartSequence.seconds(step, 5))).width(TEXT_WIDTH).build());
            case "reveal" -> {
                String speed = BingoStartSequence.arg(step, "normal");
                yield List.of(DialogInput.singleOption("value", Component.text("Velocidad"), List.of(
                        SingleOptionDialogInput.OptionEntry.create("slow", Component.text("Lento"), speed.equals("slow")),
                        SingleOptionDialogInput.OptionEntry.create("normal", Component.text("Normal"), speed.equals("normal")),
                        SingleOptionDialogInput.OptionEntry.create("fast", Component.text("Rápido"), speed.equals("fast"))))
                        .width(TEXT_WIDTH).build());
            }
            default -> List.of();   // "card_chat" no tiene opciones
        };
        // Aplica el valor del diálogo al paso (si lo tiene) antes de mover o volver
        Consumer<DialogResponseView> apply = view -> {
            if (inputs.isEmpty()) return;
            String value = type.equals("reveal") ? view.getText("value")
                    : (view.getFloat("value") == null ? null : String.valueOf(Math.round(view.getFloat("value"))));
            if (value != null) steps.set(idx, type + ":" + value);
        };

        DialogBase base = DialogBase.builder(title("Secuencia de inicio", "Paso " + (idx + 1)))
                .body(List.of(text(Component.text(BingoStartSequence.describe(step), NamedTextColor.WHITE))))
                .inputs(inputs)
                .build();
        show(player, base, List.of(
                button(ok("Aplicar"), null, view -> { apply.accept(view); showSequence(player); }),
                button(danger("Quitar paso"), null, () -> { steps.remove(idx); showSequence(player); }),
                button(nav("▲ Subir"), null, view -> { apply.accept(view); move(steps, idx, -1); showSequence(player); }),
                button(nav("▼ Bajar"), null, view -> { apply.accept(view); move(steps, idx, 1); showSequence(player); })),
                button(back(), "Sin aplicar", () -> showSequence(player)));
    }

    private static void move(List<String> steps, int idx, int delta) {
        int to = idx + delta;
        if (to >= 0 && to < steps.size()) Collections.swap(steps, idx, to);
    }
}
