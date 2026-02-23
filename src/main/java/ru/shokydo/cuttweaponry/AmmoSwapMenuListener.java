package ru.shokydo.cuttweaponry;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.InventoryHolder;

public class AmmoSwapMenuListener implements Listener {
    private final CuttWeaponry plugin;

    public AmmoSwapMenuListener(CuttWeaponry plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        InventoryHolder holder = e.getInventory().getHolder();
        if (holder instanceof AmmoSwapMenu) {
            AmmoSwapMenu menu = (AmmoSwapMenu) holder;
            menu.handleClick(e);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        InventoryHolder holder = e.getInventory().getHolder();
        if (holder instanceof AmmoSwapMenu) {
            Player player = (Player) e.getPlayer();
            
            // Clear cursor and restore weapon after menu close
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                player.setItemOnCursor(null);
                this.plugin.debug("AmmoSwapMenu close: cleared cursor for " + player.getName());
            }, 1L);
        }
    }
}
