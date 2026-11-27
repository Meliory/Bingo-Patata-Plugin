package org;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.*;

import static org.BingoDialogs.*;

/** Diálogos de equipos: lista, crear, editar (nombre, color, jugadores), borrar y reparto aleatorio. */
public final class BingoTeamDialogs {

    private BingoTeamDialogs() {}

    // ── Utilidades ───────────────────────────────────────────────────────────

    /** Cara del jugador (componente "object" vanilla) + nombre. */
    private static Component face(UUID uuid, String name, NamedTextColor color) {
        return Component.object(ObjectContents.playerHead(uuid))
                .append(Component.text(" " + name, color == null ? NamedTextColor.WHITE : color));
    }

    // Nicks encontrados en Mojang de jugadores que aún no han entrado (el servidor no los conoce)
    private static final Map<UUID, String> lookedUpNames = new HashMap<>();

    private static String nameOf(UUID uuid) {
        OfflinePlayer p = Bukkit.getOfflinePlayer(uuid);
        if (p.getName() != null) return p.getName();
        return lookedUpNames.getOrDefault(uuid, uuid.toString().substring(0, 8));
    }

    private static DialogInput colorInput(NamedTextColor current) {
        List<SingleOptionDialogInput.OptionEntry> options = new ArrayList<>();
        for (Map.Entry<String, NamedTextColor> e : NamedTextColor.NAMES.keyToValue().entrySet()) {
            options.add(SingleOptionDialogInput.OptionEntry.create(e.getKey(),
                    Component.text("■ " + e.getKey(), e.getValue()), e.getValue().equals(current)));
        }
        return DialogInput.singleOption("color", Component.text("Color"), options).width(TEXT_WIDTH).build();
    }

    private static DialogInput nameInput(String current) {
        return DialogInput.text("name", Component.text("Nombre")).initial(current).maxLength(16).width(TEXT_WIDTH).build();
    }

    private static void refreshPlayer(Player player) {
        if (TeamManager.getplayerTeam(player) != null) BingoScoreboard.showBingoCard(player);
        else BingoScoreboard.hideBingoCard(player);
    }

    // ── Lista ────────────────────────────────────────────────────────────────

    public static void openList(Player player) {
        List<Team> teams = TeamManager.getAllTeams();
        long loose = Bukkit.getOnlinePlayers().stream().filter(p -> TeamManager.getplayerTeam(p) == null).count();

        List<ActionButton> buttons = new ArrayList<>();
        for (Team team : teams) {
            buttons.add(button(team.getColoredName().append(Component.text(" (" + team.getPlayers().size() + ")", NamedTextColor.GRAY)),
                    "Clic: editar", () -> openTeam(player, team)));
        }
        buttons.add(button(Component.text("+ Nuevo equipo", OK), null, () -> openCreate(player)));
        buttons.add(button(nav("⚄ Reparto aleatorio"), "Repartir jugadores conectados", () -> openRandom(player)));
        buttons.add(button(back(), null, () -> BingoGameDialogs.openMain(player)));

        DialogBase base = DialogBase.builder(title("Equipos", null))
                .body(List.of(text(Component.text(teams.size() + " equipos", NamedTextColor.WHITE)
                        .append(Component.text("   Conectados sin equipo: ", NamedTextColor.GRAY))
                        .append(Component.text(loose, loose > 0 ? WARN : OK)))))
                .build();
        show(player, base, buttons, close());
    }

    // ── Crear ────────────────────────────────────────────────────────────────

    private static void openCreate(Player player) {
        DialogBase base = DialogBase.builder(title("Equipos", "Nuevo equipo"))
                .inputs(List.of(nameInput(""), colorInput(NamedTextColor.WHITE)))
                .build();
        show(player, base, List.of(
                button(ok("Crear"), null, view -> {
                    String name = cleanName(view);
                    NamedTextColor color = colorOf(view, NamedTextColor.WHITE);
                    if (name == null) { player.sendMessage(Component.text("✖ El nombre no puede estar vacío", NamedTextColor.RED)); openCreate(player); return; }
                    Team team = TeamManager.createTeam(name, color);
                    if (team == null) { player.sendMessage(Component.text("✖ Ya existe un equipo llamado " + name, NamedTextColor.RED)); openCreate(player); return; }
                    openTeam(player, team);
                }),
                button(back(), "Sin crear", () -> openList(player))),
                close());
    }

    private static String cleanName(DialogResponseView view) {
        String name = view.getText("name");
        if (name == null) return null;
        // Los comandos (/bingo team ...) reciben el nombre como una sola palabra
        name = name.trim().replaceAll("\\s+", "_");
        return name.isEmpty() ? null : name;
    }

    private static NamedTextColor colorOf(DialogResponseView view, NamedTextColor fallback) {
        String key = view.getText("color");
        NamedTextColor c = key == null ? null : NamedTextColor.NAMES.value(key);
        return c == null ? fallback : c;
    }

    // ── Editar ───────────────────────────────────────────────────────────────

    private static void openTeam(Player player, Team team) {
        if (!TeamManager.getAllTeams().contains(team)) { openList(player); return; }

        List<DialogBody> body = new ArrayList<>();
        body.add(text(Component.text("Jugadores (" + team.getPlayers().size() + "):", NamedTextColor.GRAY)));
        if (team.getPlayers().isEmpty()) body.add(hint("Sin jugadores todavía."));
        for (UUID uuid : team.getPlayers()) {
            Player online = Bukkit.getPlayer(uuid);
            body.add(text(face(uuid, nameOf(uuid), team.getColor())
                    .append(Component.text(online != null ? "" : "  (desconectado)", NamedTextColor.DARK_GRAY))));
        }

        DialogBase base = DialogBase.builder(title("Equipos", team.getName()))
                .body(body)
                .inputs(List.of(nameInput(team.getName()), colorInput(team.getColor())))
                .build();
        show(player, base, List.of(
                button(ok("Guardar"), "Nombre y color", view -> {
                    String name = cleanName(view);
                    if (name != null && !name.equals(team.getName())) {
                        if (TeamManager.getTeamByName(name) != null && TeamManager.getTeamByName(name) != team) {
                            player.sendMessage(Component.text("✖ Ya existe un equipo llamado " + name, NamedTextColor.RED));
                        } else {
                            TeamManager.changeTeamName(team.getName(), name);
                        }
                    }
                    NamedTextColor color = colorOf(view, team.getColor());
                    if (color != team.getColor()) TeamManager.changeTeamColor(team.getName(), color);
                    BingoScoreboard.reloadAllScoreboards();
                    openTeam(player, team);
                }),
                button(nav("+ Añadir jugadores"), null, () -> openAdd(player, team)),
                button(nav("− Quitar jugadores"), null, () -> openRemove(player, team)),
                button(danger("Borrar equipo"), null, () -> confirmDelete(player, team)),
                button(back(), "Sin guardar", () -> openList(player))),
                close());
    }

    private static void openAdd(Player player, Team team) {
        List<Player> candidates = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (!team.HasPlayer(p.getUniqueId())) candidates.add(p);
        // Primero los que no tienen equipo
        candidates.sort(Comparator.comparing((Player p) -> TeamManager.getplayerTeam(p) != null).thenComparing(Player::getName));

        List<ActionButton> buttons = new ArrayList<>();
        for (Player p : candidates) {
            Team current = TeamManager.getplayerTeam(p);
            buttons.add(button(face(p.getUniqueId(), p.getName(), null), current == null ? "Sin equipo" : "Ahora en " + current.getName(), () -> {
                if (!p.isOnline()) { openAdd(player, team); return; }
                TeamManager.addPlayerToTeam(p, team.getName());
                refreshPlayer(p);
                openAdd(player, team);
            }));
        }
        // Por nick, para quien no está conectado (incluso si nunca ha entrado al servidor)
        buttons.add(0, button(ok("Añadir por nick"), "Escribe el nick arriba", view -> {
            String nick = view.getText("nick");
            addByNick(player, team, nick == null ? "" : nick.trim());
        }));
        DialogBase base = DialogBase.builder(title(team.getName(), "Añadir jugadores"))
                .body(List.of(hint(candidates.isEmpty() ? "No hay más jugadores conectados. Puedes añadir a cualquiera por su nick."
                        : "Clic en un jugador conectado para meterlo en el equipo (si estaba en otro, se cambia), o escribe un nick.")))
                .inputs(List.of(DialogInput.text("nick", Component.text("Nick")).maxLength(16).width(TEXT_WIDTH).build()))
                .build();
        show(player, base, buttons, button(back(), null, () -> openTeam(player, team)));
    }

    private static final java.util.regex.Pattern NICK = java.util.regex.Pattern.compile("[A-Za-z0-9_]{3,16}");

    /** Conectado → directo; ya conocido por el servidor → su UUID; si no, se busca en Mojang en segundo plano. */
    private static void addByNick(Player admin, Team team, String nick) {
        if (!NICK.matcher(nick).matches()) {
            admin.sendMessage(Component.text("✖ Nick no válido: " + nick, NamedTextColor.RED));
            openAdd(admin, team);
            return;
        }
        Player online = Bukkit.getPlayerExact(nick);
        if (online != null) {
            TeamManager.addPlayerToTeam(online, team.getName());
            refreshPlayer(online);
            openAdd(admin, team);
            return;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(nick);
        if (cached != null) {
            TeamManager.addPlayerToTeam(cached.getUniqueId(), team.getName());
            admin.sendMessage(Component.text("✔ " + nick + " añadido a " + team.getName(), NamedTextColor.GREEN));
            openAdd(admin, team);
            return;
        }
        admin.sendMessage(Component.text("⏳ Buscando la cuenta de " + nick + "...", NamedTextColor.GRAY));
        var profile = Bukkit.createProfile(nick);
        Bukkit.getScheduler().runTaskAsynchronously(BingoPatataPlugin.getInstance(), () -> {
            boolean found = profile.complete(false);
            BingoGui.sync(() -> {
                if (!found || profile.getId() == null) {
                    admin.sendMessage(Component.text("✖ No existe ninguna cuenta con el nick " + nick, NamedTextColor.RED));
                } else if (!TeamManager.getAllTeams().contains(team)) {
                    admin.sendMessage(Component.text("✖ El equipo ya no existe", NamedTextColor.RED));
                } else {
                    TeamManager.addPlayerToTeam(profile.getId(), team.getName());
                    lookedUpNames.put(profile.getId(), profile.getName());
                    admin.sendMessage(Component.text("✔ " + profile.getName() + " añadido a " + team.getName(), NamedTextColor.GREEN));
                }
                if (!admin.isOnline()) return;
                if (TeamManager.getAllTeams().contains(team)) openAdd(admin, team);
                else openList(admin);
            });
        });
    }

    private static void openRemove(Player player, Team team) {
        List<ActionButton> buttons = new ArrayList<>();
        for (UUID uuid : new ArrayList<>(team.getPlayers())) {
            buttons.add(button(face(uuid, nameOf(uuid), team.getColor()), "Clic: quitar del equipo", () -> {
                Player online = Bukkit.getPlayer(uuid);
                if (online != null) {
                    TeamManager.removePlayerFromAllTeams(online);
                    refreshPlayer(online);
                } else {
                    team.RemovePlayer(uuid);
                    TeamManager.saveTeams();
                }
                openRemove(player, team);
            }));
        }
        DialogBase base = DialogBase.builder(title(team.getName(), "Quitar jugadores"))
                .body(List.of(hint(buttons.isEmpty() ? "El equipo no tiene jugadores." : "Clic en un jugador para sacarlo del equipo.")))
                .build();
        show(player, base, buttons, button(back(), null, () -> openTeam(player, team)));
    }

    private static void confirmDelete(Player player, Team team) {
        DialogBase base = DialogBase.builder(title(team.getName(), "Borrar"))
                .body(List.of(text(Component.text("¿Borrar el equipo ", NamedTextColor.WHITE).append(team.getColoredName())
                        .append(Component.text("? Sus " + team.getPlayers().size() + " jugadores se quedan sin equipo.", NamedTextColor.WHITE)))))
                .build();
        confirm(player, base,
                button(danger("Borrar"), null, () -> {
                    List<UUID> members = new ArrayList<>(team.getPlayers());
                    TeamManager.deleteTeam(team.getName());
                    for (UUID uuid : members) {
                        Player online = Bukkit.getPlayer(uuid);
                        if (online != null) { BingoDisplayManager.updatePlayerDisplay(online); refreshPlayer(online); }
                    }
                    openList(player);
                }),
                button(back(), null, () -> openTeam(player, team)));
    }

    // ── Reparto aleatorio ────────────────────────────────────────────────────

    private static void openRandom(Player player) {
        List<Team> teams = TeamManager.getAllTeams();
        DialogBase base = DialogBase.builder(title("Equipos", "Reparto aleatorio"))
                .body(List.of(hint(teams.isEmpty() ? "Primero crea algún equipo."
                        : "Reparte a los jugadores conectados entre los " + teams.size() + " equipos, dejando los equipos lo más igualados posible.")))
                .inputs(List.of(DialogInput.bool("all", Component.text("Rehacer también los que ya tienen equipo")).initial(false).build()))
                .build();
        show(player, base, List.of(
                button(ok("Repartir"), null, view -> {
                    if (!teams.isEmpty()) distribute(Boolean.TRUE.equals(view.getBoolean("all")));
                    openList(player);
                }),
                button(back(), null, () -> openList(player))),
                close());
    }

    private static void distribute(boolean everyone) {
        List<Team> teams = TeamManager.getAllTeams();
        List<Player> pool = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (everyone || TeamManager.getplayerTeam(p) == null) pool.add(p);
        }
        if (everyone) for (Player p : pool) TeamManager.removePlayerFromAllTeams(p);
        Collections.shuffle(pool);
        for (Player p : pool) {
            Team smallest = Collections.min(teams, Comparator.comparingInt(t -> t.getPlayers().size()));
            TeamManager.addPlayerToTeam(p, smallest.getName());
            refreshPlayer(p);
        }
    }
}
