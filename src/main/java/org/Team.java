package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Team {

    private int id;
    private String name;
    private NamedTextColor color;
    private List<UUID> players;

    public Team(int id, String name, NamedTextColor color) {
        this.id = id;
        this.name = name;
        this.color = color;
        this.players = new ArrayList<>();
    }

    public int getID() {return id;}
    public String getName() { return name;}
    public NamedTextColor getColor() { return color;}
    public List<UUID> getPlayers() { return players;}

    public void AddPlayer(UUID uuid){
        if(!players.contains(uuid)){
            players.add(uuid);
        }
    }

    public void RemovePlayer(UUID uuid){
        players.remove(uuid);
    }

    public boolean HasPlayer(UUID uuid){
        return players.contains(uuid);
    }

    public Component getColoredName(){
        return Component.text(name, color);
    }

    public String getColorTag() {
        return NamedTextColor.NAMES.key(color);
    }

    public void changeTeamName(String newTeamName){
        this.name = newTeamName;
    }

    public void changeTeamColor(NamedTextColor color){
        this.color = color;
    }
}
