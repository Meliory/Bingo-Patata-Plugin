package org;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class BingoListener implements Listener {

    @EventHandler
    public void onItemPickup(EntityPickupItemEvent event) {
        try {
            if (event.getEntity() instanceof Player player) {
                ItemStack stack = event.getItem().getItemStack();
                BingoItem bingoItem = BingoItem.fromItemStack(stack);
                if (BingoCard.isItemOnBingo(bingoItem)) {
                    BingoProcess.processItemPlayer(player, bingoItem);
                }
            }
        } catch (Exception e) {
            Bukkit.getLogger().severe("[BingoListener] Error crítico en onItemPickup: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @EventHandler
    public void onItemCrafted(CraftItemEvent event) {
        try {
            if (event.getWhoClicked() instanceof Player player) {
                ItemStack stack = event.getRecipe().getResult();
                BingoItem bingoItem = BingoItem.fromItemStack(stack);
                if (BingoCard.isItemOnBingo(bingoItem)) {
                    BingoProcess.processItemPlayer(player, bingoItem);
                }
            }
        } catch (Exception e) {
            Bukkit.getLogger().severe("[BingoListener] Error crítico en onItemCrafted: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @EventHandler
    public void inInventoryClick(InventoryClickEvent event) {
        try {
            if (!(event.getWhoClicked() instanceof Player player)) return;
            if (event.getCurrentItem() == null) return;
            if (event.getInventory().getHolder() instanceof BingoGui.Menu) return; // menús del editor

            InventoryAction action = event.getAction();
            if (!isPlayerInventory(event.getClickedInventory(), player)) {
                ItemStack stack = event.getCurrentItem();
                if (action == InventoryAction.PICKUP_ALL ||
                        action == InventoryAction.PICKUP_HALF ||
                        action == InventoryAction.PICKUP_ONE ||
                        action == InventoryAction.PICKUP_SOME ||
                        action == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                    BingoItem bingoItem = BingoItem.fromItemStack(stack);
                    if (BingoCard.isItemOnBingo(bingoItem)) {
                        BingoProcess.processItemPlayer(player, bingoItem);
                    }
                }
            }
        } catch (Exception e) {
            Bukkit.getLogger().severe("[BingoListener] Error crítico en inInventoryClick: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ---- Menús del editor (BingoGui.Menu) ----

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof BingoGui.Menu menu)) return;
        event.setCancelled(true); // nada se mueve: los menús solo responden a clics
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int rawSlot = event.getRawSlot();
        if (rawSlot >= 0 && rawSlot < event.getInventory().getSize()) {
            menu.onClick(player, rawSlot, event.getClick());
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof BingoGui.Menu) event.setCancelled(true);
    }

    private boolean isPlayerInventory(Inventory inventory, Player player) {
        if (inventory == null) return false;
        return inventory.equals(player.getInventory())
                || inventory.getType() == InventoryType.CRAFTING
                || inventory.getType() == InventoryType.CREATIVE;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        try {
            Player player = event.getPlayer();
            if (TeamManager.getplayerTeam(player) != null) {
                BingoScoreboard.showBingoCard(player);
            }
            Team team = TeamManager.getplayerTeam(player);
            if (team != null) {
                BingoWorldManager.onPlayerJoinTeamWorld(player, team.getID());
            }
        } catch (Exception e) {
            Bukkit.getLogger().severe("[BingoListener] Error crítico en onPlayerJoin para jugador "
                    + event.getPlayer().getName() + ": " + e.getMessage());
            e.printStackTrace();
        }
    }
}
