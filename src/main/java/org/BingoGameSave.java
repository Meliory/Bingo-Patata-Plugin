package org;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Partida en curso guardada en game.yml para poder seguirla tras un cierre del servidor
 * (/bingo restoregame). Se guarda cada 30 s y al apagar; se borra cuando la partida termina.
 * La tarjeta (card.yml) y los equipos (teams.yml) ya se guardan por su cuenta.
 */
public final class BingoGameSave {

    private BingoGameSave() {}

    private static File file() {
        return new File(BingoPatataPlugin.getInstance().getDataFolder(), "game.yml");
    }

    public static boolean exists() {
        return file().exists();
    }

    public static void save() {
        if (!BingoTimer.isRunning()) return;
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("timer.total", BingoTimer.getTotalTime());
        yml.set("timer.left", BingoTimer.getTimeLeft());
        yml.set("timer.elapsed", BingoTimer.getElapsedSeconds());
        yml.set("timer.paused", BingoTimer.isPaused());
        for (Team team : TeamManager.getAllTeams()) {
            List<String> keys = new ArrayList<>();
            for (BingoItem item : BingoData.getTeamItems(team)) keys.add(item.toKey());
            yml.set("items." + team.getID(), keys);
        }
        try {
            yml.save(file());
        } catch (IOException e) {
            BingoPatataPlugin.getInstance().getLogger().severe("[BingoGameSave] Error al guardar game.yml: " + e.getMessage());
        }
    }

    /** La partida ha terminado (o empieza otra): ya no hay nada que retomar. */
    public static void clear() {
        if (file().exists() && !file().delete()) {
            BingoPatataPlugin.getInstance().getLogger().warning("[BingoGameSave] No se pudo borrar game.yml");
        }
    }

    /** Retoma la partida guardada tal cual: sin limpiar inventarios ni teletransportar. */
    public static String restore() {
        if (BingoTimer.isRunning() || BingoStartSequence.isRunning()) return "Ya hay una partida en marcha";
        if (!exists()) return "No hay ninguna partida guardada";
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file());

        BingoData.resetAll();
        ConfigurationSection items = yml.getConfigurationSection("items");
        if (items != null) {
            for (String id : items.getKeys(false)) {
                Team team;
                try { team = TeamManager.getTeamById(Integer.parseInt(id)); }
                catch (NumberFormatException e) { team = null; }
                if (team == null) {
                    BingoPatataPlugin.getInstance().getLogger().warning("[BingoGameSave] El equipo " + id + " ya no existe: se ignoran sus ítems");
                    continue;
                }
                for (String key : items.getStringList(id)) {
                    try { BingoData.addTeamItem(team, BingoItem.fromKey(key)); }
                    catch (Exception e) { BingoPatataPlugin.getInstance().getLogger().warning("[BingoGameSave] Ítem desconocido: " + key); }
                }
            }
        }

        if (!BingoWorldManager.areActiveWorldsLoaded()) BingoWorldManager.loadAllActiveTeamWorlds();
        BingoWorldManager.setupWorldConditions();

        BingoScoreboard.resetRevealIndex();
        for (Team team : TeamManager.getAllTeams()) {
            for (UUID uuid : team.getPlayers()) {
                Player p = Bukkit.getPlayer(uuid);
                if (p != null) BingoScoreboard.showBingoCard(p);
            }
        }
        BingoTimer.restore(yml.getInt("timer.total"), yml.getInt("timer.left"),
                yml.getInt("timer.elapsed"), yml.getBoolean("timer.paused"));
        BingoScoreboard.updateAllTeamScoreboards();
        return null;
    }
}
