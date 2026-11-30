package org;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TeamManager {

    private static final List<Team> teams = new ArrayList<>();
    // Siguiente ID libre. Los IDs no se reutilizan: cada uno corresponde a los mundos de un equipo.
    private static int nextId = 0;

    public static Team createTeam(String name, NamedTextColor color){
        Team team = addTeam(name, color, nextId);
        if (team != null) saveTeams();
        return team;
    }

    private static Team addTeam(String name, NamedTextColor color, int id){
        if(getTeamByName(name) != null || getTeamById(id) != null){
            return null;
        }
        Team team = new Team(id, name, color);
        teams.add(team);
        nextId = Math.max(nextId, id + 1);
        return team;
    }

    public static Team getTeamByName(String name){
        for(Team team : teams){
            if(team.getName().equalsIgnoreCase(name)){
                return team;
            }
        }
        return null;
    }

    public static Team getTeamById(int id){
        for(Team team : teams){
            if(team.getID() == id){
                return team;
            }
        }
        return null;
    }

    public static Team getplayerTeam(Player player){
        return getPlayerTeam(player.getUniqueId());
    }

    public static Team getPlayerTeam(UUID uuid){
        for(Team team : teams){
            if(team.HasPlayer(uuid)){
                return team;
            }
        }
        return null;
    }

    public static boolean addPlayerToTeam(Player player, String teamName){
        Team team = getTeamByName(teamName);
        if(team == null){
            return false;
        }

        removePlayerFromAllTeams(player);
        team.AddPlayer(player.getUniqueId());

        BingoDisplayManager.updatePlayerDisplay(player);
        saveTeams();

        return true;
    }

    /** Igual que addPlayerToTeam, pero vale para jugadores desconectados (por UUID). */
    public static boolean addPlayerToTeam(UUID uuid, String teamName){
        Team team = getTeamByName(teamName);
        if(team == null){
            return false;
        }
        for(Team t : teams){
            t.RemovePlayer(uuid);
        }
        team.AddPlayer(uuid);

        Player online = Bukkit.getPlayer(uuid);
        if(online != null){
            BingoDisplayManager.updatePlayerDisplay(online);
        }
        saveTeams();
        return true;
    }

    public static void removePlayerFromAllTeams(Player player){
        for(Team team : teams){
            team.RemovePlayer(player.getUniqueId());
        }

        BingoDisplayManager.updatePlayerDisplay(player);
        saveTeams();
    }

    public static List<Team> getAllTeams(){
        return teams;
    }

    public static boolean deleteTeam(String teamName){
        Team team = getTeamByName(teamName);
        if(team != null){
            teams.remove(team);
            BingoScoreboard.forgetTeam(team);
            BingoDisplayManager.updateAllPlayersDisplay();
            saveTeams();
            return true;
        }
        return false;
    }

    public static boolean deleteAllTeams(){
        for (Team team : teams) BingoScoreboard.forgetTeam(team);
        teams.clear();
        nextId = 0; // sin equipos se vuelve a empezar: los nuevos reutilizan los mundos team0, team1...
        BingoDisplayManager.updateAllPlayersDisplay();
        saveTeams();
        return true;
    }

    public static List<String> getTeamPlayersNames(Team team){
        List<String> players = new ArrayList<>();
        for(UUID uuid : team.getPlayers()){
            Player player = Bukkit.getPlayer(uuid);
            if(player != null){
                players.add(player.getName());
            }
        }
        return players;
    }

    public static void changeTeamName(String oldTeamName, String newTeamName){
        Team team = getTeamByName(oldTeamName);
        if(team != null){
            team.changeTeamName(newTeamName);
            BingoData.renameTeam(oldTeamName, newTeamName);

            for(UUID uuid : team.getPlayers()) {
                Player player = Bukkit.getPlayer(uuid);
                if(player != null && player.isOnline()) {
                    BingoDisplayManager.updatePlayerDisplay(player);
                }
            }

            saveTeams();
        }
    }

    public static void changeTeamColor(String teamName, NamedTextColor color){
        Team team = getTeamByName(teamName);
        if(team != null){
            team.changeTeamColor(color);

            for(UUID uuid : team.getPlayers()) {
                Player player = Bukkit.getPlayer(uuid);
                if(player != null && player.isOnline()) {
                    BingoDisplayManager.updatePlayerDisplay(player);
                }
            }

            saveTeams();
        }
    }

    // ==================== PERSISTENCIA ====================

    private static File getTeamsFile() {
        return new File(BingoPatataPlugin.getInstance().getDataFolder(), "teams.yml");
    }

    public static void loadTeams() {
        File file = getTeamsFile();
        if (!file.exists()) {
            BingoPatataPlugin.getInstance().getLogger().info("[TeamManager] teams.yml no existe, se creará al guardar equipos");
            return;
        }

        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        teams.clear();
        nextId = config.getInt("next_id", 0);

        if (!config.contains("teams")) {
            return;
        }

        for (String teamName : config.getConfigurationSection("teams").getKeys(false)) {
            String path = "teams." + teamName;
            String colorStr = config.getString(path + ".color", "white");
            NamedTextColor color = parseColorFromString(colorStr);

            // Sin id guardado (teams.yml antiguo): el siguiente libre, que en orden de archivo es 0, 1, 2...
            int id = config.getInt(path + ".id", nextId);
            Team team = addTeam(teamName, color, id);
            if (team == null) team = addTeam(teamName, color, nextId);

            List<String> playerUUIDs = config.getStringList(path + ".players");
            if (team != null && playerUUIDs != null) {
                for (String uuidStr : playerUUIDs) {
                    try {
                        UUID uuid = UUID.fromString(uuidStr);
                        team.AddPlayer(uuid);
                    } catch (IllegalArgumentException e) {
                        BingoPatataPlugin.getInstance().getLogger().warning("[TeamManager] UUID inválido en teams.yml: " + uuidStr);
                    }
                }
            }
        }

        saveTeams(); // guarda los ids asignados
        BingoPatataPlugin.getInstance().getLogger().info("[TeamManager] Cargados " + teams.size() + " equipos desde teams.yml");
    }

    public static void saveTeams() {
        File file = getTeamsFile();
        FileConfiguration config = new YamlConfiguration();
        config.set("next_id", nextId);

        for (Team team : teams) {
            String path = "teams." + team.getName();
            config.set(path + ".id", team.getID());
            config.set(path + ".color", NamedTextColor.NAMES.key(team.getColor()));

            List<String> playerUUIDs = new ArrayList<>();
            for (UUID uuid : team.getPlayers()) {
                playerUUIDs.add(uuid.toString());
            }
            config.set(path + ".players", playerUUIDs);
        }

        try {
            config.save(file);
        } catch (IOException e) {
            BingoPatataPlugin.getInstance().getLogger().severe("[TeamManager] Error al guardar teams.yml: " + e.getMessage());
        }
    }

    private static NamedTextColor parseColorFromString(String colorStr) {
        NamedTextColor color = NamedTextColor.NAMES.value(colorStr.toLowerCase());
        return color != null ? color : NamedTextColor.WHITE;
    }
}
