package org;

import org.bukkit.plugin.java.JavaPlugin;

public final class BingoPatataPlugin extends JavaPlugin {

    private static BingoPatataPlugin instance;

    @Override
    public void onEnable() {
        // Plugin startup logic
        instance = this;
        getLogger().info("BingoPatataPlugin has been enabled!");

        // Cargar configuración
        saveDefaultConfig();
        BingoConfig.loadConfig(getConfig());
        BingoItemsConfig.loadOrGenerate(this);
        BingoCard.initialize();
        BingoFontGenerator.generate(this);
        BingoSprites.load(this);
        MessageManager.loadMessages();

        // Cargar equipos guardados
        TeamManager.loadTeams();

        getServer().getPluginManager().registerEvents(new BingoListener(), this);
        getServer().getPluginManager().registerEvents(new BingoPortalManager(), this);
        getServer().getPluginManager().registerEvents(new BingoRespawnManager(), this);
        getServer().getPluginManager().registerEvents(new BingoDisplayManager(), this);

        BingoCommands commands = new BingoCommands();
        this.getCommand("bingoPatata").setExecutor(commands);
        this.getCommand("bingoPatata").setTabCompleter(commands);
        CartaCommand carta = new CartaCommand();
        this.getCommand("carta").setExecutor(carta);
        this.getCommand("carta").setTabCompleter(carta);

        BingoWorldManager.initialize(this);
        getServer().getScheduler().runTaskTimer(this, BingoProcess::scanInventories, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, BingoGameSave::save, 600L, 600L);
        if (BingoGameSave.exists()) getLogger().warning("Hay una partida a medias guardada: /bingopatata restoregame para seguirla");
        BingoLogger.initialize();
    }

    @Override
    public void onDisable() {
        // Plugin shutdown logic
        BingoGameSave.save(); // antes de nada: si había partida, poder retomarla
        BingoWorldManager.unloadAllWorlds();
    }

    public static BingoPatataPlugin getInstance() {
        return instance;
    }

}
